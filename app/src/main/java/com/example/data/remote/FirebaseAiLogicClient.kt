package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.core.net.toUri
import com.example.audio.WavAudioUtils
import com.example.files.ImageStorageManager
import com.example.model.BuiltInGeminiCatalog
import com.example.model.ChatGroundingPayload
import com.example.model.ImageAspectRatio
import com.example.model.PersianResponseSpeedMode
import com.example.model.WebGroundingSource
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GroundingMetadata
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiLogicClient"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val PRIMARY_SEARCH_STREAM_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GENERATION_TIMEOUT_MS = 65_000L
private const val TTS_SYNTHESIS_TIMEOUT_MS = 22_000L
private const val MAX_INLINE_AUDIO_BYTES = 18 * 1024 * 1024
private const val MAX_INLINE_DOCUMENT_BYTES = 18 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

data class ChatHistoryTurn(
  val role: String, // "USER" or "ASSISTANT"
  val text: String,
  val imageUri: String? = null,
  val attachmentMimeType: String? = null,
  val attachmentDisplayName: String? = null,
)

data class BuiltInGeminiStreamEvent(
  val accumulatedText: String,
  val modelUsed: String,
  val grounding: ChatGroundingPayload? = null,
  val usedFallbackModel: Boolean = false,
)

class FirebaseAiLogicClient(private val context: Context) {

  // Lazy baseline model with explicit ThinkingLevel.LOW so Firebase.ai is evaluated on first inference
  private val defaultBaselineModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(
      modelName = BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL,
      generationConfig =
        generationConfig { thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW } },
    )
  }

  private fun resolveThinkingLevel(
    modelId: String,
    speedMode: PersianResponseSpeedMode,
  ): ThinkingLevel {
    return when (modelId) {
      BuiltInGeminiCatalog.LITE_TEXT_MODEL ->
        when (speedMode) {
          PersianResponseSpeedMode.FAST,
          PersianResponseSpeedMode.BALANCED -> ThinkingLevel.MINIMAL
          PersianResponseSpeedMode.DEEP -> ThinkingLevel.LOW
        }
      else ->
        // gemini-4-hydrogen, gemini-3.8-flash, and gemini-4-argon reject MINIMAL with HTTP 400
        when (speedMode) {
          PersianResponseSpeedMode.FAST,
          PersianResponseSpeedMode.BALANCED -> ThinkingLevel.LOW
          PersianResponseSpeedMode.DEEP -> ThinkingLevel.MEDIUM
        }
    }
  }

  private fun createChatModel(
    modelId: String,
    systemPrompt: String,
    speedMode: PersianResponseSpeedMode = PersianResponseSpeedMode.BALANCED,
    enableWebSearch: Boolean = false,
  ): GenerativeModel {
    val safeModel = BuiltInGeminiCatalog.normalizeTextModel(modelId)
    val level = resolveThinkingLevel(safeModel, speedMode)
    if (
      safeModel == BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL &&
        systemPrompt.isBlank() &&
        level == ThinkingLevel.LOW &&
        !enableWebSearch
    ) {
      return defaultBaselineModel
    }
    return Firebase.ai.generativeModel(
      modelName = safeModel,
      generationConfig = generationConfig { thinkingConfig = thinkingConfig { thinkingLevel = level } },
      tools = if (enableWebSearch) listOf(Tool.googleSearch()) else null,
      systemInstruction =
        if (systemPrompt.isNotBlank()) content { text(systemPrompt) } else null,
    )
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private fun isSearchToolRejection(e: Exception): Boolean {
    val msg = e.message.orEmpty().lowercase()
    return ("400" in msg || "invalid" in msg || "unsupported" in msg) &&
      ("tool" in msg || "search" in msg || "grounding" in msg || "mime" in msg)
  }

  fun generateChatStream(
    modelId: String,
    systemPrompt: String,
    history: List<ChatHistoryTurn>,
  ): Flow<String> =
    generateGroundedChatStream(
        modelId = modelId,
        systemPrompt = systemPrompt,
        history = history,
        enableWebSearch = false,
        speedMode = PersianResponseSpeedMode.BALANCED,
      )
      .map { it.accumulatedText }

  fun generateGroundedChatStream(
    modelId: String,
    systemPrompt: String,
    history: List<ChatHistoryTurn>,
    enableWebSearch: Boolean,
    speedMode: PersianResponseSpeedMode,
  ): Flow<BuiltInGeminiStreamEvent> =
    flow {
      val requestedSafeModel = BuiltInGeminiCatalog.normalizeTextModel(modelId)
      val primaryModelId =
        if (speedMode == PersianResponseSpeedMode.FAST) {
          BuiltInGeminiCatalog.LITE_TEXT_MODEL
        } else {
          requestedSafeModel
        }
      val contents = buildContents(history)
      if (contents.isEmpty()) {
        throw IllegalArgumentException("متن یا تصویر ورودی برای ارسال به Gemini خالی است.")
      }

      val primaryTimeout =
        if (enableWebSearch) PRIMARY_SEARCH_STREAM_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

      suspend fun streamWithModel(
        targetModelId: String,
        useSearchTool: Boolean,
        timeoutMs: Long,
        isFallback: Boolean,
      ): BuiltInGeminiStreamEvent? {
        val model =
          createChatModel(
            modelId = targetModelId,
            systemPrompt = systemPrompt,
            speedMode = speedMode,
            enableWebSearch = useSearchTool,
          )
        val accumulated = StringBuilder()
        val accumulator = GroundingAccumulator()
        var lastEmittedTextLength = 0
        var lastEmittedSourceCount = 0
        var lastEmittedQueryCount = 0
        var lastEmittedEntryPoint = false

        try {
          withTimeout(timeoutMs) {
            model.generateContentStream(contents).collect { chunk ->
              val delta = chunk.text
              if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
              }
              chunk.candidates.firstOrNull()?.groundingMetadata?.let { gm ->
                accumulator.merge(gm)
              }

              val currentGrounding = accumulator.snapshot(usedWebSearchDefault = useSearchTool)
              val hasNewText = accumulated.length > lastEmittedTextLength
              val hasNewGrounding =
                currentGrounding != null &&
                  (currentGrounding.sources.size > lastEmittedSourceCount ||
                    currentGrounding.searchQueries.size > lastEmittedQueryCount ||
                    (!currentGrounding.searchEntryPointHtml.isNullOrBlank() && !lastEmittedEntryPoint))

              if (accumulated.isNotEmpty() && (hasNewText || hasNewGrounding)) {
                lastEmittedTextLength = accumulated.length
                lastEmittedSourceCount = currentGrounding?.sources?.size ?: 0
                lastEmittedQueryCount = currentGrounding?.searchQueries?.size ?: 0
                lastEmittedEntryPoint = !currentGrounding?.searchEntryPointHtml.isNullOrBlank()
                emit(
                  BuiltInGeminiStreamEvent(
                    accumulatedText = accumulated.toString(),
                    modelUsed = targetModelId,
                    grounding = currentGrounding,
                    usedFallbackModel = isFallback,
                  )
                )
              }
            }
          }
          if (accumulated.isBlank()) {
            return null
          }
          return BuiltInGeminiStreamEvent(
            accumulatedText = accumulated.toString(),
            modelUsed = targetModelId,
            grounding = accumulator.snapshot(usedWebSearchDefault = useSearchTool),
            usedFallbackModel = isFallback,
          )
        } catch (tce: TimeoutCancellationException) {
          if (accumulated.isNotBlank()) {
            Log.w(
              TAG,
              "Stream ended on timeout after partial output for $targetModelId; keeping accumulated text.",
            )
            return BuiltInGeminiStreamEvent(
              accumulatedText = accumulated.toString(),
              modelUsed = targetModelId,
              grounding = accumulator.snapshot(usedWebSearchDefault = useSearchTool),
              usedFallbackModel = isFallback,
            )
          }
          throw tce
        }
      }

      var primaryCompleted: BuiltInGeminiStreamEvent? = null
      var shouldFailoverToLite = false

      try {
        primaryCompleted =
          streamWithModel(
            targetModelId = primaryModelId,
            useSearchTool = enableWebSearch,
            timeoutMs = primaryTimeout,
            isFallback = false,
          )
        if (primaryCompleted == null) {
          shouldFailoverToLite = true
        }
      } catch (tce: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        Log.w(TAG, "Primary stream timed out for $primaryModelId; evaluating failover.", tce)
        shouldFailoverToLite = true
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: Exception) {
        if (enableWebSearch && isSearchToolRejection(e)) {
          Log.w(TAG, "Search tool rejected for payload on $primaryModelId; retrying without search tool.", e)
          primaryCompleted =
            streamWithModel(
              targetModelId = primaryModelId,
              useSearchTool = false,
              timeoutMs = primaryTimeout,
              isFallback = false,
            )
          if (primaryCompleted == null) {
            shouldFailoverToLite = true
          }
        } else if (isTransientAiFailure(e)) {
          Log.w(TAG, "Primary model hit transient error ($primaryModelId); failing over.", e)
          shouldFailoverToLite = true
        } else {
          Log.e(TAG, "Firebase AI non-transient streaming error ($primaryModelId)", e)
          throw IllegalStateException(formatFirebaseError(e), e)
        }
      }

      if (shouldFailoverToLite) {
        currentCoroutineContext().ensureActive()
        val fallbackModelId = BuiltInGeminiCatalog.LITE_TEXT_MODEL
        if (primaryModelId == fallbackModelId) {
          // Retry once cleanly via unary on lite model if SSE produced empty/timeout
          val unaryReply =
            recoverViaUnary(
              modelId = fallbackModelId,
              systemPrompt = systemPrompt,
              contents = contents,
              speedMode = speedMode,
              enableWebSearch = enableWebSearch,
              timeoutMs = FALLBACK_TIMEOUT_MS,
              isFallback = false,
            )
          emit(unaryReply)
        } else {
          val fallbackStreamed =
            try {
              streamWithModel(
                targetModelId = fallbackModelId,
                useSearchTool = enableWebSearch,
                timeoutMs = FALLBACK_TIMEOUT_MS,
                isFallback = true,
              )
            } catch (tce: TimeoutCancellationException) {
              Log.e(TAG, "Fallback stream timed out for $fallbackModelId", tce)
              throw IllegalStateException(
                "دریافت پاسخ از Gemini بیش از حد طول کشید. لطفاً اتصال اینترنت را بررسی کرده و دوباره تلاش کنید.",
                tce,
              )
            } catch (ce: CancellationException) {
              throw ce
            } catch (e: Exception) {
              Log.e(TAG, "Fallback stream failed for $fallbackModelId", e)
              throw IllegalStateException(formatFirebaseError(e), e)
            }

          if (fallbackStreamed == null) {
            val unaryReply =
              recoverViaUnary(
                modelId = fallbackModelId,
                systemPrompt = systemPrompt,
                contents = contents,
                speedMode = speedMode,
                enableWebSearch = enableWebSearch,
                timeoutMs = FALLBACK_TIMEOUT_MS,
                isFallback = true,
              )
            emit(unaryReply)
          }
        }
      }
    }.flowOn(Dispatchers.IO)

  private suspend fun recoverViaUnary(
    modelId: String,
    systemPrompt: String,
    contents: List<Content>,
    speedMode: PersianResponseSpeedMode,
    enableWebSearch: Boolean,
    timeoutMs: Long,
    isFallback: Boolean,
  ): BuiltInGeminiStreamEvent {
    return try {
      val model = createChatModel(modelId, systemPrompt, speedMode, enableWebSearch)
      val response = withTimeout(timeoutMs) { model.generateContent(contents) }
      val reply = response.text?.trim().orEmpty()
      if (reply.isBlank()) {
        throw IllegalStateException("مدل Gemini پاسخ متنی معتبری برنگرداند.")
      }
      val acc = GroundingAccumulator()
      response.candidates.firstOrNull()?.groundingMetadata?.let { acc.merge(it) }
      BuiltInGeminiStreamEvent(
        accumulatedText = reply,
        modelUsed = modelId,
        grounding = acc.snapshot(usedWebSearchDefault = enableWebSearch),
        usedFallbackModel = isFallback,
      )
    } catch (tce: TimeoutCancellationException) {
      Log.e(TAG, "Unary generation timed out for $modelId", tce)
      throw IllegalStateException(
        "دریافت پاسخ از Gemini بیش از حد طول کشید. لطفاً اتصال اینترنت را بررسی کرده و دوباره تلاش کنید.",
        tce,
      )
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: Exception) {
      Log.e(TAG, "Unary generation failed for $modelId", e)
      throw IllegalStateException(formatFirebaseError(e), e)
    }
  }

  suspend fun generateText(
    modelId: String,
    systemPrompt: String,
    history: List<ChatHistoryTurn>,
    enableWebSearch: Boolean = false,
    speedMode: PersianResponseSpeedMode = PersianResponseSpeedMode.BALANCED,
  ): AiCompletionResult =
    withContext(Dispatchers.IO) {
      val safeModel = BuiltInGeminiCatalog.normalizeTextModel(modelId)
      val model = createChatModel(safeModel, systemPrompt, speedMode, enableWebSearch)
      val contents = buildContents(history)
      if (contents.isEmpty()) {
        throw IllegalArgumentException("ورودی متن خالی است.")
      }

      try {
        val response = withTimeout(PRIMARY_TIMEOUT_MS) { model.generateContent(contents) }
        val reply = response.text?.trim().orEmpty()
        if (reply.isBlank()) {
          throw IllegalStateException("مدل Gemini پاسخ متنی معتبری برنگرداند.")
        }
        AiCompletionResult(content = reply, modelUsed = safeModel)
      } catch (tce: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        if (safeModel != BuiltInGeminiCatalog.LITE_TEXT_MODEL) {
          Log.w(TAG, "Text generation timed out for $safeModel; falling back to lite model.", tce)
          val fallback =
            recoverViaUnary(
              modelId = BuiltInGeminiCatalog.LITE_TEXT_MODEL,
              systemPrompt = systemPrompt,
              contents = contents,
              speedMode = PersianResponseSpeedMode.FAST,
              enableWebSearch = enableWebSearch,
              timeoutMs = FALLBACK_TIMEOUT_MS,
              isFallback = true,
            )
          return@withContext AiCompletionResult(
            content = fallback.accumulatedText,
            modelUsed = fallback.modelUsed,
          )
        }
        Log.e(TAG, "Text generation timed out for $safeModel", tce)
        throw IllegalStateException(
          "دریافت پاسخ از Gemini بیش از حد طول کشید. لطفاً دوباره تلاش کنید.",
          tce,
        )
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: Exception) {
        if (isTransientAiFailure(e) && safeModel != BuiltInGeminiCatalog.LITE_TEXT_MODEL) {
          currentCoroutineContext().ensureActive()
          Log.w(TAG, "Transient error for $safeModel; failing over to lite model.", e)
          val fallback =
            recoverViaUnary(
              modelId = BuiltInGeminiCatalog.LITE_TEXT_MODEL,
              systemPrompt = systemPrompt,
              contents = contents,
              speedMode = PersianResponseSpeedMode.FAST,
              enableWebSearch = enableWebSearch,
              timeoutMs = FALLBACK_TIMEOUT_MS,
              isFallback = true,
            )
          return@withContext AiCompletionResult(
            content = fallback.accumulatedText,
            modelUsed = fallback.modelUsed,
          )
        }
        Log.e(TAG, "Firebase AI text generation failed ($safeModel)", e)
        throw IllegalStateException(formatFirebaseError(e), e)
      }
    }

  suspend fun generateAudioReply(
    modelId: String,
    systemPrompt: String,
    history: List<ChatHistoryTurn>,
    wavBytes: ByteArray,
    instructionPrompt: String,
  ): AiCompletionResult =
    withContext(Dispatchers.IO) {
      if (wavBytes.size <= 44) {
        throw IllegalStateException("فایل صوتی ضبط‌شده خالی یا نامعتبر است.")
      }
      if (wavBytes.size > MAX_INLINE_AUDIO_BYTES) {
        throw IllegalStateException("حجم پیام صوتی بیش از حد مجاز (۱۸ مگابایت) است.")
      }

      val safeModel = BuiltInGeminiCatalog.normalizeTextModel(modelId)
      val model = createChatModel(safeModel, systemPrompt, PersianResponseSpeedMode.BALANCED, false)
      val previousTurns = buildContents(history)
      val audioTurn =
        content("user") {
          inlineData(wavBytes, "audio/wav")
          text(instructionPrompt)
        }
      val fullInput = previousTurns + audioTurn

      try {
        val response = withTimeout(PRIMARY_TIMEOUT_MS) { model.generateContent(fullInput) }
        val reply = response.text?.trim().orEmpty()
        if (reply.isBlank()) {
          throw IllegalStateException("مدل Gemini پاسخی برای پیام صوتی برنگرداند.")
        }
        AiCompletionResult(content = reply, modelUsed = safeModel)
      } catch (tce: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        if (safeModel != BuiltInGeminiCatalog.LITE_TEXT_MODEL) {
          Log.w(TAG, "Audio generation timed out for $safeModel; falling back to lite model.", tce)
          val fallback =
            recoverViaUnary(
              modelId = BuiltInGeminiCatalog.LITE_TEXT_MODEL,
              systemPrompt = systemPrompt,
              contents = fullInput,
              speedMode = PersianResponseSpeedMode.FAST,
              enableWebSearch = false,
              timeoutMs = FALLBACK_TIMEOUT_MS,
              isFallback = true,
            )
          return@withContext AiCompletionResult(
            content = fallback.accumulatedText,
            modelUsed = fallback.modelUsed,
          )
        }
        Log.e(TAG, "Audio generation timed out for $safeModel", tce)
        throw IllegalStateException(
          "پردازش پیام صوتی در Gemini بیش از حد طول کشید. لطفاً دوباره تلاش کنید.",
          tce,
        )
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: Exception) {
        if (isTransientAiFailure(e) && safeModel != BuiltInGeminiCatalog.LITE_TEXT_MODEL) {
          currentCoroutineContext().ensureActive()
          Log.w(TAG, "Audio generation hit transient error for $safeModel; failing over.", e)
          val fallback =
            recoverViaUnary(
              modelId = BuiltInGeminiCatalog.LITE_TEXT_MODEL,
              systemPrompt = systemPrompt,
              contents = fullInput,
              speedMode = PersianResponseSpeedMode.FAST,
              enableWebSearch = false,
              timeoutMs = FALLBACK_TIMEOUT_MS,
              isFallback = true,
            )
          return@withContext AiCompletionResult(
            content = fallback.accumulatedText,
            modelUsed = fallback.modelUsed,
          )
        }
        Log.e(TAG, "Firebase AI audio generation failed ($safeModel)", e)
        throw IllegalStateException(formatFirebaseError(e), e)
      }
    }

  suspend fun generateImageBytes(
    modelId: String,
    prompt: String,
    aspectRatio: ImageAspectRatio,
  ): AiGeneratedImageResult =
    withContext(Dispatchers.IO) {
      val cleanPrompt = prompt.trim()
      if (cleanPrompt.isBlank()) {
        throw IllegalArgumentException("توصیف تصویر خالی است.")
      }

      val safeModel = BuiltInGeminiCatalog.normalizeImageModel(modelId)
      val mappedRatio = mapAspectRatio(aspectRatio)
      val config =
        generationConfig {
          responseModalities = listOf(ResponseModality.IMAGE)
          if (mappedRatio != null) {
            imageConfig =
              ImageConfig.builder()
                .setAspectRatio(mappedRatio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
          }
        }

      val imageModel = Firebase.ai.generativeModel(modelName = safeModel, generationConfig = config)

      try {
        val response =
          withTimeout(IMAGE_GENERATION_TIMEOUT_MS) { imageModel.generateContent(cleanPrompt) }
        val imagePart =
          response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
            ?: throw IllegalStateException(
              "مدل $safeModel تصویری در خروجی برنگرداند. ممکن است پرامپت مسدود شده یا پلن Blaze در پروژه Firebase فعال نباشد."
            )

        val pngBytes =
          ByteArrayOutputStream().use { out ->
            imagePart.image.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
          }

        AiGeneratedImageResult(
          imageBytes = pngBytes,
          modelUsed = safeModel,
          revisedPrompt = response.text?.trim()?.takeIf { it.isNotBlank() },
        )
      } catch (ce: CancellationException) {
        if (ce is TimeoutCancellationException) {
          Log.e(TAG, "Image generation timed out for $safeModel", ce)
          throw IllegalStateException(
            "ساخت تصویر بیش از ۶۰ ثانیه طول کشید. لطفاً اتصال اینترنت را بررسی کرده و دوباره تلاش کنید.",
            ce,
          )
        }
        throw ce
      } catch (qe: QuotaExceededException) {
        Log.e(TAG, "Image generation quota/billing error ($safeModel)", qe)
        throw IllegalStateException(
          "سهمیه ساخت تصویر تکمیل شده یا نیازمند ارتقای پروژه Firebase به پلن Blaze است: ${qe.localizedMessage.orEmpty()}",
          qe,
        )
      } catch (e: Exception) {
        Log.e(TAG, "Firebase AI image generation failed ($safeModel)", e)
        throw IllegalStateException(formatFirebaseError(e), e)
      }
    }

  @OptIn(PublicPreviewAPI::class)
  suspend fun synthesizePersianSpeech(
    text: String,
    geminiVoiceName: String,
  ): ByteArray =
    withContext(Dispatchers.IO) {
      val cleanText = text.trim().take(480)
      if (cleanText.isBlank()) {
        throw IllegalArgumentException("متنی برای تولید گفتار وجود ندارد.")
      }
      val config =
        generationConfig {
          responseModalities = listOf(ResponseModality.AUDIO)
          speechConfig = SpeechConfig(voice = Voice(geminiVoiceName))
        }
      val ttsModel =
        Firebase.ai.generativeModel(
          modelName = BuiltInGeminiCatalog.DEFAULT_TTS_MODEL,
          generationConfig = config,
        )
      val response =
        withTimeout(TTS_SYNTHESIS_TIMEOUT_MS) {
          ttsModel.generateContent(
            "متن زیر را دقیقاً با لهجه طبیعی فارسی روخوانی کن بدون اضافه کردن هیچ جمله اضافه‌ای:\n$cleanText"
          )
        }
      val audioPart =
        response.candidates
          .firstOrNull()
          ?.content
          ?.parts
          ?.filterIsInstance<InlineDataPart>()
          ?.firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }
          ?: throw IllegalStateException("پاسخ صوتی از سرور دریافت نشد.")

      val rawBytes = audioPart.inlineData
      if (rawBytes.isEmpty()) {
        throw IllegalStateException("داده صوتی دریافت‌شده خالی است.")
      }

      val mime = audioPart.mimeType.lowercase()
      if ("pcm" in mime || "l16" in mime) {
        val sampleRate =
          Regex("rate=(\\d+)").find(mime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24_000
        val header =
          WavAudioUtils.createWavHeader(
            pcmDataSize = rawBytes.size,
            sampleRate = sampleRate,
            channels = 1,
            bitsPerSample = 16,
          )
        header + rawBytes
      } else {
        rawBytes
      }
    }

  private fun buildContents(history: List<ChatHistoryTurn>): List<Content> {
    val result = mutableListOf<Content>()
    for (turn in history) {
      var bitmap: Bitmap? = null
      var pdfBytes: ByteArray? = null
      var extractedTextDoc: String? = null

      if (turn.role == "USER" && !turn.imageUri.isNullOrBlank()) {
        when {
          ImageStorageManager.isPdfAttachment(turn.attachmentMimeType, turn.attachmentDisplayName) -> {
            pdfBytes = readBytesFromUri(turn.imageUri, MAX_INLINE_DOCUMENT_BYTES)
          }
          ImageStorageManager.isTextDocumentAttachment(
            turn.attachmentMimeType,
            turn.attachmentDisplayName,
          ) -> {
            val bytes = readBytesFromUri(turn.imageUri, ImageStorageManager.MAX_TEXT_EXTRACT_BYTES)
            if (bytes != null && bytes.isNotEmpty()) {
              val snippet =
                bytes.toString(Charsets.UTF_8).trim().take(ImageStorageManager.MAX_TEXT_PROMPT_CHARS)
              if (snippet.isNotEmpty()) {
                val docLabel = turn.attachmentDisplayName?.ifBlank { "سند متنی" } ?: "سند متنی"
                extractedTextDoc = "محتوای فایل پیوست ($docLabel):\n$snippet"
              }
            }
          }
          else -> {
            bitmap = decodeScaledBitmapFromUri(turn.imageUri)
          }
        }
      }

      val text = turn.text.trim()
      if (text.isBlank() && bitmap == null && pdfBytes == null && extractedTextDoc == null) continue

      val sdkRole = if (turn.role == "USER") "user" else "model"
      if (result.isEmpty() && sdkRole != "user") {
        continue
      }
      result.add(
        content(sdkRole) {
          if (bitmap != null) {
            image(bitmap)
          }
          if (pdfBytes != null) {
            inlineData(pdfBytes, "application/pdf")
          }
          if (extractedTextDoc != null) {
            text(extractedTextDoc)
          }
          when {
            text.isNotBlank() -> text(text)
            pdfBytes != null -> text("این سند PDF را با دقت بررسی و به فارسی تحلیل یا خلاصه کن.")
            bitmap != null -> text("این تصویر را به فارسی تحلیل و توضیح بده.")
            extractedTextDoc != null -> text("این فایل متنی را بررسی و به فارسی توضیح بده.")
          }
        }
      )
    }
    return result
  }

  private fun readBytesFromUri(uriString: String, maxBytes: Int): ByteArray? {
    return try {
      val uri = uriString.toUri()
      if (uri.scheme == "file" && uri.path != null) {
        val f = File(uri.path!!)
        if (!f.exists() || f.length() > maxBytes) return null
        f.readBytes()
      } else {
        context.contentResolver.openInputStream(uri)?.use { input ->
          val bytes = input.readBytes()
          if (bytes.size > maxBytes) return null
          bytes
        }
      }
    } catch (e: Exception) {
      Log.e(TAG, "Failed to read attachment URI: $uriString", e)
      null
    }
  }

  private fun decodeScaledBitmapFromUri(uriString: String): Bitmap? {
    return try {
      val bytes = readBytesFromUri(uriString, MAX_INLINE_DOCUMENT_BYTES) ?: return null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
      var sampleSize = 1
      val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
      while (maxDim / sampleSize > 1024) {
        sampleSize *= 2
      }
      val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } catch (e: Exception) {
      Log.e(TAG, "Failed to decode attached image URI: $uriString", e)
      null
    }
  }

  private fun mapAspectRatio(ratio: ImageAspectRatio): AspectRatio? {
    return when (ratio) {
      ImageAspectRatio.SQUARE_1_1 -> null
      ImageAspectRatio.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
      ImageAspectRatio.PORTRAIT_9_16 -> AspectRatio.PORTRAIT_9x16
      ImageAspectRatio.STANDARD_4_3 -> AspectRatio.LANDSCAPE_4x3
      ImageAspectRatio.PORTRAIT_3_4 -> AspectRatio.PORTRAIT_3x4
    }
  }

  private fun formatFirebaseError(e: Exception): String {
    val raw = e.localizedMessage?.trim().orEmpty()
    return when {
      raw.contains("403") || raw.contains("AppCheck", ignoreCase = true) ->
        "خطای احراز هویت Firebase App Check (403): $raw"
      raw.contains("quota", ignoreCase = true) || raw.contains("429") ->
        "سهمیه درخواست آنلاین موقتاً پر شده است. لحظه‌ای دیگر دوباره امتحان کنید."
      raw.contains("billing", ignoreCase = true) || raw.contains("Blaze", ignoreCase = true) ->
        "این قابلیت یا مدل نیازمند فعال‌سازی پلن Blaze در Firebase است: $raw"
      raw.contains("Unable to resolve host", ignoreCase = true) ||
        raw.contains("Failed to connect", ignoreCase = true) ||
        raw.contains("network", ignoreCase = true) ->
        "اتصال اینترنت برقرار نیست یا دسترسی به سرور گوگل مسدود است. شبکه یا VPN خود را بررسی کنید."
      raw.isNotBlank() -> raw
      else -> "خطا در ارتباط با Firebase AI Logic."
    }
  }

  private class GroundingAccumulator {
    private val queries = LinkedHashSet<String>()
    private val sourcesByUri = LinkedHashMap<String, WebGroundingSource>()
    private var entryPointHtml: String? = null
    private var sawMetadata = false

    fun merge(metadata: GroundingMetadata) {
      sawMetadata = true
      metadata.webSearchQueries.forEach { q ->
        val clean = q.trim()
        if (clean.isNotEmpty()) queries.add(clean)
      }
      metadata.groundingChunks.forEach { chunk ->
        val web = chunk.web ?: return@forEach
        val uri = web.uri?.trim().orEmpty()
        if (uri.isEmpty()) return@forEach
        val domain = web.domain?.trim().orEmpty()
        val title =
          web.title?.trim().orEmpty().ifBlank { domain.ifBlank { "منبع وب" } }
        sourcesByUri.putIfAbsent(
          uri,
          WebGroundingSource(title = title, uri = uri, domain = domain),
        )
      }
      val rendered = metadata.searchEntryPoint?.renderedContent?.trim()
      if (!rendered.isNullOrEmpty()) {
        entryPointHtml = rendered
      }
    }

    fun snapshot(usedWebSearchDefault: Boolean): ChatGroundingPayload? {
      if (!sawMetadata && sourcesByUri.isEmpty() && queries.isEmpty() && entryPointHtml == null) {
        return null
      }
      return ChatGroundingPayload(
        searchQueries = queries.toList(),
        sources = sourcesByUri.values.toList(),
        searchEntryPointHtml = entryPointHtml,
        usedWebSearch = usedWebSearchDefault || sawMetadata || sourcesByUri.isNotEmpty(),
      )
    }
  }
}
