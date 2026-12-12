package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.core.net.toUri
import com.example.audio.WavAudioUtils
import com.example.files.ImageStorageManager
import com.example.model.BuiltInGeminiCatalog
import com.example.model.ImageAspectRatio
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiLogicClient"
private const val INFERENCE_TIMEOUT_MS = 45_000L
private const val STREAM_TIMEOUT_MS = 30_000L
private const val UNARY_FALLBACK_TIMEOUT_MS = 22_000L
private const val LITE_FALLBACK_TIMEOUT_MS = 20_000L
private const val TTS_SYNTHESIS_TIMEOUT_MS = 18_000L
private const val MAX_INLINE_AUDIO_BYTES = 18 * 1024 * 1024
private const val MAX_INLINE_DOCUMENT_BYTES = 18 * 1024 * 1024

data class ChatHistoryTurn(
  val role: String, // "USER" or "ASSISTANT"
  val text: String,
  val imageUri: String? = null,
  val attachmentMimeType: String? = null,
  val attachmentDisplayName: String? = null,
)

class FirebaseAiLogicClient(private val context: Context) {

  // Lazy baseline model so Firebase.ai is never evaluated eagerly during construction
  private val defaultBaselineModel: GenerativeModel by lazy {
    Firebase.ai.generativeModel(modelName = BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL)
  }

  private fun createChatModel(modelId: String, systemPrompt: String): GenerativeModel {
    val safeModel = BuiltInGeminiCatalog.normalizeTextModel(modelId)
    if (safeModel == BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL && systemPrompt.isBlank()) {
      return defaultBaselineModel
    }
    return Firebase.ai.generativeModel(
      modelName = safeModel,
      systemInstruction =
        if (systemPrompt.isNotBlank()) content { text(systemPrompt) } else null,
    )
  }

  fun generateChatStream(
    modelId: String,
    systemPrompt: String,
    history: List<ChatHistoryTurn>,
  ): Flow<String> =
    flow {
      val safeModel = BuiltInGeminiCatalog.normalizeTextModel(modelId)
      val model = createChatModel(safeModel, systemPrompt)
      val contents = buildContents(history)
      if (contents.isEmpty()) {
        throw IllegalArgumentException("متن یا تصویر ورودی برای ارسال به Gemini خالی است.")
      }

      val accumulated = StringBuilder()
      var timedOutWithoutChunks = false
      try {
        withTimeout(STREAM_TIMEOUT_MS) {
          model.generateContentStream(contents).collect { chunk ->
            val partText = chunk.text.orEmpty()
            if (partText.isNotEmpty()) {
              accumulated.append(partText)
              emit(accumulated.toString())
            }
          }
        }
        if (accumulated.isBlank()) {
          // Empty SSE response: fall back to unary request cleanly
          timedOutWithoutChunks = true
        }
      } catch (ce: CancellationException) {
        if (ce is TimeoutCancellationException) {
          if (accumulated.isNotBlank()) {
            Log.w(TAG, "Stream ended on timeout after partial output for $safeModel; returning accumulated text.")
            return@flow
          }
          Log.w(TAG, "Stream timed out before first chunk for $safeModel; trying unary/lite fallback.")
          timedOutWithoutChunks = true
        } else {
          throw ce
        }
      } catch (qe: QuotaExceededException) {
        Log.e(TAG, "Quota exceeded on Firebase AI Logic ($safeModel)", qe)
        throw IllegalStateException(
          "سهمیه استفاده از مدل $safeModel موقتاً تکمیل شده یا نیازمند پلن Blaze در Firebase است: ${qe.localizedMessage.orEmpty()}",
          qe,
        )
      } catch (e: Exception) {
        Log.e(TAG, "Firebase AI streaming failed ($safeModel)", e)
        throw IllegalStateException(formatFirebaseError(e), e)
      }

      if (timedOutWithoutChunks) {
        val recovered = recoverChatViaUnaryOrLite(safeModel, systemPrompt, contents)
        if (recovered.isBlank()) {
          throw IllegalStateException("مدل Gemini پاسخ متنی معتبری برنگرداند.")
        }
        emit(recovered)
      }
    }.flowOn(Dispatchers.IO)

  private suspend fun recoverChatViaUnaryOrLite(
    primaryModelId: String,
    systemPrompt: String,
    contents: List<Content>,
  ): String {
    try {
      val primaryModel = createChatModel(primaryModelId, systemPrompt)
      val response =
        withTimeout(UNARY_FALLBACK_TIMEOUT_MS) {
          primaryModel.generateContent(contents)
        }
      val reply = response.text?.trim().orEmpty()
      if (reply.isNotBlank()) return reply
    } catch (ce: CancellationException) {
      if (ce !is TimeoutCancellationException) throw ce
      Log.w(TAG, "Unary fallback also timed out for $primaryModelId")
    } catch (qe: QuotaExceededException) {
      throw IllegalStateException(
        "سهمیه استفاده از مدل $primaryModelId موقتاً تکمیل شده است: ${qe.localizedMessage.orEmpty()}",
        qe,
      )
    } catch (e: Exception) {
      if (primaryModelId == BuiltInGeminiCatalog.LITE_TEXT_MODEL) {
        throw IllegalStateException(formatFirebaseError(e), e)
      }
      Log.w(TAG, "Unary fallback failed for $primaryModelId; trying lite model", e)
    }

    if (primaryModelId != BuiltInGeminiCatalog.LITE_TEXT_MODEL) {
      try {
        val liteModel = createChatModel(BuiltInGeminiCatalog.LITE_TEXT_MODEL, systemPrompt)
        val response =
          withTimeout(LITE_FALLBACK_TIMEOUT_MS) {
            liteModel.generateContent(contents)
          }
        val reply = response.text?.trim().orEmpty()
        if (reply.isNotBlank()) return reply
      } catch (ce: CancellationException) {
        if (ce is TimeoutCancellationException) {
          Log.e(TAG, "Streaming generation and fallbacks timed out for $primaryModelId", ce)
          throw IllegalStateException(
            "دریافت پاسخ از Gemini بیش از حد طول کشید. لطفاً اتصال اینترنت یا VPN را بررسی کرده و دوباره تلاش کنید.",
            ce,
          )
        }
        throw ce
      } catch (e: Exception) {
        Log.e(TAG, "Lite fallback failed after $primaryModelId timeout", e)
        throw IllegalStateException(formatFirebaseError(e), e)
      }
    }

    Log.e(TAG, "Streaming generation timed out for $primaryModelId")
    throw IllegalStateException(
      "دریافت پاسخ از Gemini به پایان زمان مجاز رسید. لطفاً اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
    )
  }

  suspend fun generateText(
    modelId: String,
    systemPrompt: String,
    history: List<ChatHistoryTurn>,
  ): AiCompletionResult =
    withContext(Dispatchers.IO) {
      val safeModel = BuiltInGeminiCatalog.normalizeTextModel(modelId)
      val model = createChatModel(safeModel, systemPrompt)
      val contents = buildContents(history)
      if (contents.isEmpty()) {
        throw IllegalArgumentException("ورودی متن خالی است.")
      }

      try {
        val response =
          withTimeout(INFERENCE_TIMEOUT_MS) {
            model.generateContent(contents)
          }
        val reply = response.text?.trim().orEmpty()
        if (reply.isBlank()) {
          throw IllegalStateException("مدل Gemini پاسخ متنی معتبری برنگرداند.")
        }
        AiCompletionResult(content = reply, modelUsed = safeModel)
      } catch (ce: CancellationException) {
        if (ce is TimeoutCancellationException) {
          if (safeModel != BuiltInGeminiCatalog.LITE_TEXT_MODEL) {
            Log.w(TAG, "Text generation timed out for $safeModel; retrying with ${BuiltInGeminiCatalog.LITE_TEXT_MODEL}")
            val fallbackReply = recoverChatViaUnaryOrLite(BuiltInGeminiCatalog.LITE_TEXT_MODEL, systemPrompt, contents)
            return@withContext AiCompletionResult(
              content = fallbackReply,
              modelUsed = BuiltInGeminiCatalog.LITE_TEXT_MODEL,
            )
          }
          Log.e(TAG, "Text generation timed out for $safeModel", ce)
          throw IllegalStateException(
            "دریافت پاسخ از Gemini بیش از حد طول کشید. لطفاً دوباره تلاش کنید.",
            ce,
          )
        }
        throw ce
      } catch (qe: QuotaExceededException) {
        Log.e(TAG, "Quota exceeded for $safeModel", qe)
        throw IllegalStateException(
          "سهمیه مدل $safeModel تکمیل شده است: ${qe.localizedMessage.orEmpty()}",
          qe,
        )
      } catch (e: Exception) {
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
      val model = createChatModel(safeModel, systemPrompt)
      val previousTurns = buildContents(history)
      val audioTurn =
        content("user") {
          inlineData(wavBytes, "audio/wav")
          text(instructionPrompt)
        }
      val fullInput = previousTurns + audioTurn

      try {
        val response =
          withTimeout(INFERENCE_TIMEOUT_MS) {
            model.generateContent(fullInput)
          }
        val reply = response.text?.trim().orEmpty()
        if (reply.isBlank()) {
          throw IllegalStateException("مدل Gemini پاسخی برای پیام صوتی برنگرداند.")
        }
        AiCompletionResult(content = reply, modelUsed = safeModel)
      } catch (ce: CancellationException) {
        if (ce is TimeoutCancellationException) {
          if (safeModel != BuiltInGeminiCatalog.LITE_TEXT_MODEL) {
            Log.w(TAG, "Audio generation timed out for $safeModel; retrying with ${BuiltInGeminiCatalog.LITE_TEXT_MODEL}")
            val fallbackReply = recoverChatViaUnaryOrLite(BuiltInGeminiCatalog.LITE_TEXT_MODEL, systemPrompt, fullInput)
            return@withContext AiCompletionResult(
              content = fallbackReply,
              modelUsed = BuiltInGeminiCatalog.LITE_TEXT_MODEL,
            )
          }
          Log.e(TAG, "Audio generation timed out for $safeModel", ce)
          throw IllegalStateException(
            "پردازش پیام صوتی در Gemini بیش از حد طول کشید. لطفاً دوباره تلاش کنید.",
            ce,
          )
        }
        throw ce
      } catch (qe: QuotaExceededException) {
        Log.e(TAG, "Quota exceeded on audio generation ($safeModel)", qe)
        throw IllegalStateException(
          "سهمیه مدل $safeModel موقتاً به پایان رسیده است: ${qe.localizedMessage.orEmpty()}",
          qe,
        )
      } catch (e: Exception) {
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
          withTimeout(INFERENCE_TIMEOUT_MS) {
            imageModel.generateContent(cleanPrompt)
          }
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
          // Omit explicit languageCode so Gemini 3.1 Flash TTS auto-detects Persian ("fa") cleanly.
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
              val snippet = bytes.toString(Charsets.UTF_8).trim().take(ImageStorageManager.MAX_TEXT_PROMPT_CHARS)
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
        // Multi-turn Gemini requests must begin with a user turn.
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
      ImageAspectRatio.SQUARE_1_1 -> null // Default 1:1 1K baseline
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
      raw.contains("billing", ignoreCase = true) || raw.contains("Blaze", ignoreCase = true) ->
        "این قابلیت یا مدل نیازمند فعال‌سازی پلن Blaze در Firebase است: $raw"
      raw.isNotBlank() -> raw
      else -> "خطا در ارتباط با Firebase AI Logic."
    }
  }
}
