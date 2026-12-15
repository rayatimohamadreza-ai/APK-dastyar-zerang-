package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.core.net.toUri
import com.example.model.AiModelInfo
import com.example.model.AiProviderType
import com.example.model.ConnectionTestResult
import com.example.model.ImageAspectRatio
import com.example.model.KeylessPublicCatalog
import com.example.model.ModelCategory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

data class PromptMessagePayload(
  val role: String, // "USER" or "ASSISTANT"
  val content: String,
  val imageBase64: String? = null,
  val audioBase64: String? = null,
  val audioMimeType: String = "audio/wav",
)

data class AiCompletionResult(
  val content: String,
  val modelUsed: String,
)

data class AiGeneratedImageResult(
  val imageBytes: ByteArray,
  val modelUsed: String,
  val revisedPrompt: String? = null,
)

class AiProviderClient(private val context: Context) {

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(25, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build()

  suspend fun fetchModels(
    provider: AiProviderType,
    apiKey: String,
    baseUrl: String,
  ): Pair<ConnectionTestResult, List<AiModelInfo>> =
    withContext(Dispatchers.IO) {
      val cleanUrl =
        validateEndpointUrl(baseUrl)
          ?: return@withContext ConnectionTestResult(
            success = false,
            messageFa = "آدرس سرویس باید با https:// آغاز شود (مگر سرور محلی شبکه).",
          ) to emptyList()

      if (apiKey.isBlank()) {
        return@withContext ConnectionTestResult(
          success = false,
          messageFa = "کلید API خالی است.",
        ) to emptyList()
      }

      try {
        val request =
          when (provider) {
            AiProviderType.GEMINI ->
              Request.Builder()
                .url("$cleanUrl/models")
                .addHeader("x-goog-api-key", apiKey.trim())
                .get()
                .build()
            AiProviderType.ANTHROPIC ->
              Request.Builder()
                .url("$cleanUrl/models")
                .addHeader("x-api-key", apiKey.trim())
                .addHeader("anthropic-version", ANTHROPIC_VERSION)
                .get()
                .build()
            else ->
              Request.Builder()
                .url("$cleanUrl/models")
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .apply {
                  if (provider == AiProviderType.OPENROUTER) {
                    addHeader("HTTP-Referer", "https://zirak.local")
                    addHeader("X-Title", "Zirak Assistant")
                  }
                }
                .get()
                .build()
          }

        val (code, body) = executeCancellable(request)
        if (code !in 200..299) {
          return@withContext ConnectionTestResult(
            success = false,
            messageFa = mapHttpError(code, body, provider),
          ) to emptyList()
        }

        val models = parseModelsResponse(provider, body)
        val msg =
          if (models.isNotEmpty()) {
            "اتصال برقرار شد (${models.size} مدل دریافت شد)."
          } else {
            "اتصال برقرار شد اما فهرست مدلی برگردانده نشد."
          }
        ConnectionTestResult(
          success = true,
          messageFa = msg,
          fetchedModelCount = models.size,
        ) to models
      } catch (e: Exception) {
        ConnectionTestResult(
          success = false,
          messageFa = mapNetworkException(e, provider),
        ) to emptyList()
      }
    }

  suspend fun generateCompletion(
    provider: AiProviderType,
    apiKey: String,
    baseUrl: String,
    modelId: String,
    systemPrompt: String,
    messages: List<PromptMessagePayload>,
  ): AiCompletionResult =
    withContext(Dispatchers.IO) {
      val cleanUrl =
        validateEndpointUrl(baseUrl)
          ?: throw IllegalStateException("آدرس سرویس باید HTTPS معتبر باشد.")

      val request =
        when (provider) {
          AiProviderType.GEMINI ->
            buildGeminiRequest(cleanUrl, apiKey.trim(), modelId, systemPrompt, messages)
          AiProviderType.ANTHROPIC ->
            buildAnthropicRequest(cleanUrl, apiKey.trim(), modelId, systemPrompt, messages)
          else ->
            buildOpenAiCompatibleRequest(
              provider,
              cleanUrl,
              apiKey.trim(),
              modelId,
              systemPrompt,
              messages,
            )
        }

      val (code, body) = executeCancellable(request)
      if (code !in 200..299) {
        throw IllegalStateException(mapHttpError(code, body, provider))
      }

      val replyText = parseCompletionResponse(provider, body)
      if (replyText.isBlank()) {
        throw IllegalStateException("مدل پاسخ متنی معتبری برنگرداند.")
      }
      AiCompletionResult(content = replyText.trim(), modelUsed = modelId)
    }

  suspend fun generateImage(
    provider: AiProviderType,
    apiKey: String,
    baseUrl: String,
    modelId: String,
    prompt: String,
    aspectRatio: ImageAspectRatio,
  ): AiGeneratedImageResult =
    withContext(Dispatchers.IO) {
      if (
        provider == AiProviderType.GROQ ||
          provider == AiProviderType.DEEPSEEK ||
          provider == AiProviderType.ANTHROPIC
      ) {
        throw IllegalStateException(
          "سرویس‌دهنده ${provider.displayName} API بومی تولید تصویر ندارد. لطفاً از OpenRouter، Google Gemini یا OpenAI استفاده کنید."
        )
      }

      val cleanUrl =
        validateEndpointUrl(baseUrl)
          ?: throw IllegalStateException("آدرس سرویس باید HTTPS معتبر باشد.")
      if (apiKey.isBlank()) {
        throw IllegalStateException("کلید API خالی است.")
      }
      val cleanModel = modelId.trim()
      if (cleanModel.isBlank()) {
        throw IllegalStateException("مدل تصویرساز مشخص نشده است.")
      }

      val request =
        when (provider) {
          AiProviderType.GEMINI ->
            buildGeminiImageRequest(cleanUrl, apiKey.trim(), cleanModel, prompt, aspectRatio)
          AiProviderType.OPENROUTER ->
            buildOpenRouterImageRequest(cleanUrl, apiKey.trim(), cleanModel, prompt, aspectRatio)
          AiProviderType.OPENAI, AiProviderType.CUSTOM_OPENAI ->
            buildOpenAiImageRequest(cleanUrl, apiKey.trim(), cleanModel, prompt, aspectRatio)
        }

      val (code, body) = executeCancellable(request)
      if (code !in 200..299) {
        throw IllegalStateException(mapHttpError(code, body, provider))
      }

      parseGeneratedImageResponse(provider, cleanModel, body)
    }

  suspend fun generateKeylessCompletion(
    modelId: String,
    systemPrompt: String,
    messages: List<PromptMessagePayload>,
  ): AiCompletionResult =
    withContext(Dispatchers.IO) {
      val candidates = KeylessPublicCatalog.buildFailoverCandidates(modelId)
      val baseUrl = KeylessPublicCatalog.BASE_URL
      var sawRateLimit = false
      var lastHttpCode = 0

      for (candidateModel in candidates) {
        val payload = buildJsonObject {
          put("model", candidateModel)
          put(
            "messages",
            buildJsonArray {
              if (systemPrompt.isNotBlank()) {
                add(
                  buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                  }
                )
              }
              messages.forEach { msg ->
                val role = if (msg.role == "USER") "user" else "assistant"
                if (msg.imageBase64 != null && msg.role == "USER") {
                  add(
                    buildJsonObject {
                      put("role", role)
                      put(
                        "content",
                        buildJsonArray {
                          add(
                            buildJsonObject {
                              put("type", "text")
                              put("text", msg.content.ifBlank { "این تصویر را بررسی و به فارسی توضیح بده." })
                            }
                          )
                          add(
                            buildJsonObject {
                              put("type", "image_url")
                              put(
                                "image_url",
                                buildJsonObject {
                                  put("url", "data:image/jpeg;base64,${msg.imageBase64}")
                                },
                              )
                            }
                          )
                        },
                      )
                    }
                  )
                } else {
                  add(
                    buildJsonObject {
                      put("role", role)
                      put("content", msg.content)
                    }
                  )
                }
              }
            },
          )
        }

        val postRequest =
          Request.Builder()
            .url("$baseUrl/v1/chat/completions")
            .addHeader("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        try {
          val (code, body) = executeCancellable(postRequest)
          lastHttpCode = code
          if (code in 200..299 && !looksLikeHtml(body)) {
            val parsed = parseCompletionResponse(AiProviderType.CUSTOM_OPENAI, body)
            if (parsed.isNotBlank()) {
              return@withContext AiCompletionResult(
                content = parsed.trim(),
                modelUsed = candidateModel,
              )
            }
          } else if (code == 429) {
            sawRateLimit = true
          }
        } catch (_: Exception) {
          // Try next keyless candidate or GET /text fallback
        }
      }

      val lastUser = messages.lastOrNull { it.role == "USER" }
      if (lastUser?.imageBase64 != null) {
        throw IllegalStateException(
          if (sawRateLimit) {
            "محدودیت نرخ موقت سرویس رایگان عمومی پر شده است. لطفاً کمی صبر کنید یا از «Gemini داخلی» استفاده نمایید."
          } else {
            "ارسال تصویر در این لحظه روی سرویس رایگان عمومی با خطا مواجه شد. می‌توانید برای تحلیل تصویر یا PDF از «Gemini داخلی» استفاده کنید."
          }
        )
      }

      val combinedText =
        buildString {
          if (systemPrompt.isNotBlank()) {
            appendLine(systemPrompt.take(450))
            appendLine()
          }
          messages.takeLast(6).forEach { turn ->
            val label = if (turn.role == "USER") "User" else "Assistant"
            appendLine("$label: ${turn.content}")
          }
        }.trim().take(2800)

      val encoded = URLEncoder.encode(combinedText, "UTF-8").replace("+", "%20")
      for (candidateModel in candidates) {
        val getRequest =
          Request.Builder()
            .url("$baseUrl/text/$encoded?model=$candidateModel")
            .get()
            .build()
        try {
          val (getCode, getBody) = executeCancellable(getRequest)
          lastHttpCode = getCode
          if (getCode == 429) {
            sawRateLimit = true
            continue
          }
          if (getCode in 200..299 && !looksLikeHtml(getBody)) {
            val reply = getBody.trim()
            if (reply.isNotBlank()) {
              return@withContext AiCompletionResult(content = reply, modelUsed = candidateModel)
            }
          }
        } catch (_: Exception) {
          // Try next candidate
        }
      }

      if (sawRateLimit) {
        throw IllegalStateException(
          "محدودیت نرخ موقت سرویس رایگان عمومی پر شده است. کمی بعد دوباره تلاش کنید یا از «Gemini داخلی» استفاده نمایید."
        )
      }
      throw IllegalStateException(
        "سرویس رایگان عمومی (بدون کلید) موقتاً در دسترس نیست (کد $lastHttpCode). می‌توانید از «Gemini داخلی» استفاده کنید."
      )
    }

  suspend fun generateKeylessImage(
    modelId: String,
    prompt: String,
    aspectRatio: ImageAspectRatio,
  ): AiGeneratedImageResult =
    withContext(Dispatchers.IO) {
      val cleanPrompt = prompt.trim()
      if (cleanPrompt.isBlank()) {
        throw IllegalArgumentException("توصیف تصویر خالی است.")
      }
      val safeModel = KeylessPublicCatalog.normalizeImageModel(modelId)
      val encoded = URLEncoder.encode(cleanPrompt, "UTF-8").replace("+", "%20")
      val url = KeylessPublicCatalog.buildPollinationsImageUrl(encoded, safeModel, aspectRatio)
      val bytes = downloadImageBytes(url)
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalStateException(
          "سرویس تصویرسازی رایگان عمومی به‌جای تصویر خروجی معتبر برنگرداند (احتمالاً محدودیت نرخ موقت فعال است)."
        )
      }
      AiGeneratedImageResult(imageBytes = bytes, modelUsed = safeModel)
    }

  private fun looksLikeHtml(raw: String): Boolean {
    val trimmed = raw.trimStart()
    return trimmed.startsWith("<!DOCTYPE", ignoreCase = true) ||
      trimmed.startsWith("<html", ignoreCase = true)
  }

  suspend fun encodeImageUriToBase64(uriString: String): String? =
    withContext(Dispatchers.IO) {
      try {
        val uri = uriString.toUri()
        val bytes =
          if (uri.scheme == "file" && uri.path != null) {
            val file = File(uri.path!!)
            if (!file.exists()) return@withContext null
            file.readBytes()
          } else {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
          }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (maxDim / sampleSize > 1024) sampleSize *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap =
          BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return@withContext null
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        bitmap.recycle()
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
      } catch (_: Exception) {
        null
      }
    }

  private fun buildOpenAiCompatibleRequest(
    provider: AiProviderType,
    baseUrl: String,
    apiKey: String,
    modelId: String,
    systemPrompt: String,
    messages: List<PromptMessagePayload>,
  ): Request {
    val payload = buildJsonObject {
      put("model", modelId)
      put(
        "messages",
        buildJsonArray {
          if (systemPrompt.isNotBlank()) {
            add(
              buildJsonObject {
                put("role", "system")
                put("content", systemPrompt)
              }
            )
          }
          messages.forEach { msg ->
            val role = if (msg.role == "USER") "user" else "assistant"
            if (msg.imageBase64 != null && msg.role == "USER") {
              add(
                buildJsonObject {
                  put("role", role)
                  put(
                    "content",
                    buildJsonArray {
                      add(
                        buildJsonObject {
                          put("type", "text")
                          put("text", msg.content.ifBlank { "این تصویر را بررسی و به فارسی توضیح بده." })
                        }
                      )
                      add(
                        buildJsonObject {
                          put("type", "image_url")
                          put(
                            "image_url",
                            buildJsonObject {
                              put("url", "data:image/jpeg;base64,${msg.imageBase64}")
                            },
                          )
                        }
                      )
                    },
                  )
                }
              )
            } else {
              add(
                buildJsonObject {
                  put("role", role)
                  put("content", msg.content)
                }
              )
            }
          }
        },
      )
    }

    return Request.Builder()
      .url("$baseUrl/chat/completions")
      .addHeader("Authorization", "Bearer $apiKey")
      .apply {
        if (provider == AiProviderType.OPENROUTER) {
          addHeader("HTTP-Referer", "https://zirak.local")
          addHeader("X-Title", "Zirak Assistant")
        }
      }
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()
  }

  private fun buildGeminiRequest(
    baseUrl: String,
    apiKey: String,
    modelId: String,
    systemPrompt: String,
    messages: List<PromptMessagePayload>,
  ): Request {
    val normalizedModel = if (modelId.startsWith("models/")) modelId.removePrefix("models/") else modelId
    val payload = buildJsonObject {
      if (systemPrompt.isNotBlank()) {
        put(
          "systemInstruction",
          buildJsonObject {
            put("parts", buildJsonArray { add(buildJsonObject { put("text", systemPrompt) }) })
          },
        )
      }
      put(
        "contents",
        buildJsonArray {
          messages.forEach { msg ->
            add(
              buildJsonObject {
                put("role", if (msg.role == "USER") "user" else "model")
                put(
                  "parts",
                  buildJsonArray {
                    if (msg.content.isNotBlank() || (msg.imageBase64 == null && msg.audioBase64 == null)) {
                      add(
                        buildJsonObject {
                          put("text", msg.content.ifBlank { "این تصویر را تحلیل کن." })
                        }
                      )
                    } else if (msg.audioBase64 != null && msg.content.isBlank()) {
                      add(
                        buildJsonObject {
                          put(
                            "text",
                            "لطفاً به این پیام صوتی کاربر با دقت گوش بده و به زبان فارسی روان و دقیق پاسخ بده.",
                          )
                        }
                      )
                    }
                    if (msg.imageBase64 != null && msg.role == "USER") {
                      add(
                        buildJsonObject {
                          put(
                            "inlineData",
                            buildJsonObject {
                              put("mimeType", "image/jpeg")
                              put("data", msg.imageBase64)
                            },
                          )
                        }
                      )
                    }
                    if (msg.audioBase64 != null && msg.role == "USER") {
                      add(
                        buildJsonObject {
                          put(
                            "inlineData",
                            buildJsonObject {
                              put("mimeType", msg.audioMimeType)
                              put("data", msg.audioBase64)
                            },
                          )
                        }
                      )
                    }
                  },
                )
              }
            )
          }
        },
      )
    }

    return Request.Builder()
      .url("$baseUrl/models/$normalizedModel:generateContent")
      .addHeader("x-goog-api-key", apiKey)
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()
  }

  private fun buildAnthropicRequest(
    baseUrl: String,
    apiKey: String,
    modelId: String,
    systemPrompt: String,
    messages: List<PromptMessagePayload>,
  ): Request {
    val payload = buildJsonObject {
      put("model", modelId)
      put("max_tokens", 2048)
      if (systemPrompt.isNotBlank()) {
        put("system", systemPrompt)
      }
      put(
        "messages",
        buildJsonArray {
          messages.forEach { msg ->
            val role = if (msg.role == "USER") "user" else "assistant"
            if (msg.imageBase64 != null && msg.role == "USER") {
              add(
                buildJsonObject {
                  put("role", role)
                  put(
                    "content",
                    buildJsonArray {
                      add(
                        buildJsonObject {
                          put("type", "image")
                          put(
                            "source",
                            buildJsonObject {
                              put("type", "base64")
                              put("media_type", "image/jpeg")
                              put("data", msg.imageBase64)
                            },
                          )
                        }
                      )
                      add(
                        buildJsonObject {
                          put("type", "text")
                          put("text", msg.content.ifBlank { "این تصویر را بررسی و به فارسی توضیح بده." })
                        }
                      )
                    },
                  )
                }
              )
            } else {
              add(
                buildJsonObject {
                  put("role", role)
                  put("content", msg.content)
                }
              )
            }
          }
        },
      )
    }

    return Request.Builder()
      .url("$baseUrl/messages")
      .addHeader("x-api-key", apiKey)
      .addHeader("anthropic-version", ANTHROPIC_VERSION)
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()
  }

  private fun parseModelsResponse(provider: AiProviderType, body: String): List<AiModelInfo> {
    val root = json.parseToJsonElement(body).jsonObject
    return when (provider) {
      AiProviderType.GEMINI -> {
        val arr = root["models"]?.jsonArray ?: JsonArray(emptyList())
        arr.mapNotNull { elem ->
          val obj = elem.jsonObject
          val fullName = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
          val methods =
            obj["supportedGenerationMethods"]?.jsonArray?.mapNotNull {
              it.jsonPrimitive.contentOrNull
            } ?: emptyList()
          if (!methods.contains("generateContent")) return@mapNotNull null
          val id = fullName.removePrefix("models/")
          val display = obj["displayName"]?.jsonPrimitive?.contentOrNull ?: id
          val ctx = obj["inputTokenLimit"]?.jsonPrimitive?.intOrNull ?: 0
          val supportsVision = !id.contains("embedding") && !id.contains("aqa")
          AiModelInfo(
            modelId = id,
            displayName = display,
            category = classifyModel(id, supportsVision),
            isFree = true,
            quotaNote = "پلن رایگان محدود (Rate Limit) در Google AI Studio",
            supportsVision = supportsVision,
            contextLength = ctx,
          )
        }
      }
      else -> {
        val arr = root["data"]?.jsonArray ?: JsonArray(emptyList())
        arr.mapNotNull { elem ->
          val obj = elem.jsonObject
          val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
          val display =
            obj["display_name"]?.jsonPrimitive?.contentOrNull
              ?: obj["name"]?.jsonPrimitive?.contentOrNull
              ?: id
          val ctx =
            obj["context_length"]?.jsonPrimitive?.intOrNull
              ?: obj["context_window"]?.jsonPrimitive?.intOrNull
              ?: 0

          val isFree =
            when (provider) {
              AiProviderType.OPENROUTER -> {
                val pricing = obj["pricing"] as? JsonObject
                val pPrompt = pricing?.get("prompt")?.jsonPrimitive?.contentOrNull
                val pComp = pricing?.get("completion")?.jsonPrimitive?.contentOrNull
                id.endsWith(":free") || (pPrompt == "0" && pComp == "0")
              }
              AiProviderType.GROQ -> !id.contains("whisper")
              else -> false
            }

          val quotaNote =
            when {
              provider == AiProviderType.OPENROUTER && isFree -> "رایگان (با محدودیت نرخ روزانه OpenRouter)"
              provider == AiProviderType.GROQ -> "رایگان محدود توسعه‌دهنده (Rate Limit)"
              provider == AiProviderType.CUSTOM_OPENAI -> "وابسته به سرویس انتخابی"
              else -> "پولی (بر اساس اعتبار حساب)"
            }

          val modality =
            (obj["architecture"] as? JsonObject)?.get("modality")?.jsonPrimitive?.contentOrNull.orEmpty()
          val supportsVision =
            modality.contains("image", ignoreCase = true) ||
              id.contains("vision", ignoreCase = true) ||
              id.contains("4o", ignoreCase = true) ||
              id.contains("4.1", ignoreCase = true) ||
              id.contains("gemini", ignoreCase = true) ||
              id.contains("claude-3", ignoreCase = true) ||
              id.contains("claude-sonnet-4", ignoreCase = true) ||
              id.contains("claude-opus-4", ignoreCase = true) ||
              id.contains("pixtral", ignoreCase = true) ||
              id.contains("vl", ignoreCase = true)

          AiModelInfo(
            modelId = id,
            displayName = display,
            category = classifyModel(id, supportsVision),
            isFree = isFree,
            quotaNote = quotaNote,
            supportsVision = supportsVision,
            contextLength = ctx,
          )
        }
      }
    }
  }

  private fun parseCompletionResponse(provider: AiProviderType, body: String): String {
    val root = json.parseToJsonElement(body).jsonObject
    return when (provider) {
      AiProviderType.GEMINI -> {
        val candidates = root["candidates"]?.jsonArray ?: return ""
        val first = candidates.firstOrNull()?.jsonObject ?: return ""
        val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray ?: return ""
        parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("\n")
      }
      AiProviderType.ANTHROPIC -> {
        val contentArr = root["content"]?.jsonArray ?: return ""
        contentArr
          .mapNotNull {
            val obj = it.jsonObject
            if (obj["type"]?.jsonPrimitive?.contentOrNull == "text") {
              obj["text"]?.jsonPrimitive?.contentOrNull
            } else {
              null
            }
          }
          .joinToString("\n")
      }
      else -> {
        val choices = root["choices"]?.jsonArray ?: return ""
        val first = choices.firstOrNull()?.jsonObject ?: return ""
        val message = first["message"]?.jsonObject ?: return ""
        when (val contentEl = message["content"]) {
          is JsonPrimitive -> contentEl.contentOrNull.orEmpty()
          is JsonArray ->
            contentEl
              .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
              .joinToString("\n")
          else -> ""
        }
      }
    }
  }

  private suspend fun executeCancellable(request: Request): Pair<Int, String> =
    suspendCancellableCoroutine { cont ->
      val call = httpClient.newCall(request)
      cont.invokeOnCancellation { call.cancel() }
      call.enqueue(
        object : Callback {
          override fun onFailure(call: Call, e: IOException) {
            if (cont.isActive) cont.resumeWithException(e)
          }

          override fun onResponse(call: Call, response: Response) {
            response.use { res ->
              val bodyStr = res.body?.string().orEmpty()
              if (cont.isActive) cont.resume(res.code to bodyStr)
            }
          }
        }
      )
    }

  private fun buildOpenAiImageRequest(
    baseUrl: String,
    apiKey: String,
    modelId: String,
    prompt: String,
    aspectRatio: ImageAspectRatio,
  ): Request {
    val lower = modelId.lowercase()
    val size =
      when {
        "dall-e-2" in lower -> "1024x1024"
        "dall-e-3" in lower -> aspectRatio.dallE3Size
        else -> aspectRatio.gptImageSize
      }
    val payload = buildJsonObject {
      put("model", modelId)
      put("prompt", prompt)
      put("n", 1)
      put("size", size)
      if ("dall-e" in lower) {
        put("response_format", "b64_json")
      }
    }
    return Request.Builder()
      .url("$baseUrl/images/generations")
      .addHeader("Authorization", "Bearer $apiKey")
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()
  }

  private fun buildGeminiImageRequest(
    baseUrl: String,
    apiKey: String,
    modelId: String,
    prompt: String,
    aspectRatio: ImageAspectRatio,
  ): Request {
    val normalizedModel =
      if (modelId.startsWith("models/")) modelId.removePrefix("models/") else modelId
    return if ("imagen" in normalizedModel.lowercase()) {
      val payload = buildJsonObject {
        put("instances", buildJsonArray { add(buildJsonObject { put("prompt", prompt) }) })
        put(
          "parameters",
          buildJsonObject {
            put("sampleCount", 1)
            put("aspectRatio", aspectRatio.ratioLabel)
          },
        )
      }
      Request.Builder()
        .url("$baseUrl/models/$normalizedModel:predict")
        .addHeader("x-goog-api-key", apiKey)
        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        .build()
    } else {
      val payload = buildJsonObject {
        put(
          "contents",
          buildJsonArray {
            add(
              buildJsonObject {
                put("role", "user")
                put(
                  "parts",
                  buildJsonArray {
                    add(
                      buildJsonObject {
                        put(
                          "text",
                          "Generate a high quality image (${aspectRatio.ratioLabel} aspect ratio): $prompt",
                        )
                      }
                    )
                  },
                )
              }
            )
          },
        )
        put(
          "generationConfig",
          buildJsonObject {
            put("responseModalities", buildJsonArray { add(JsonPrimitive("IMAGE")); add(JsonPrimitive("TEXT")) })
          },
        )
      }
      Request.Builder()
        .url("$baseUrl/models/$normalizedModel:generateContent")
        .addHeader("x-goog-api-key", apiKey)
        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        .build()
    }
  }

  private fun buildOpenRouterImageRequest(
    baseUrl: String,
    apiKey: String,
    modelId: String,
    prompt: String,
    aspectRatio: ImageAspectRatio,
  ): Request {
    val payload = buildJsonObject {
      put("model", modelId)
      put(
        "messages",
        buildJsonArray {
          add(
            buildJsonObject {
              put("role", "user")
              put("content", prompt)
            }
          )
        },
      )
      put("modalities", buildJsonArray { add(JsonPrimitive("image")); add(JsonPrimitive("text")) })
      put("image_config", buildJsonObject { put("aspect_ratio", aspectRatio.ratioLabel) })
    }
    return Request.Builder()
      .url("$baseUrl/chat/completions")
      .addHeader("Authorization", "Bearer $apiKey")
      .addHeader("HTTP-Referer", "https://zirak.local")
      .addHeader("X-Title", "Zirak Assistant")
      .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
      .build()
  }

  private suspend fun parseGeneratedImageResponse(
    provider: AiProviderType,
    modelId: String,
    body: String,
  ): AiGeneratedImageResult {
    val root = json.parseToJsonElement(body).jsonObject
    return when (provider) {
      AiProviderType.GEMINI -> {
        if ("imagen" in modelId.lowercase()) {
          val pred =
            root["predictions"]?.jsonArray?.firstOrNull()?.jsonObject
              ?: throw IllegalStateException("سرویس Imagen تصویری برنگرداند.")
          val b64 =
            pred["bytesBase64Encoded"]?.jsonPrimitive?.contentOrNull
              ?: throw IllegalStateException("داده تصویر Imagen دریافت نشد.")
          AiGeneratedImageResult(
            imageBytes = decodeBase64OrDataUri(b64),
            modelUsed = modelId,
          )
        } else {
          val parts =
            root["candidates"]
              ?.jsonArray
              ?.firstOrNull()
              ?.jsonObject
              ?.get("content")
              ?.jsonObject
              ?.get("parts")
              ?.jsonArray
              ?: throw IllegalStateException("پاسخ Gemini فاقد بخش خروجی است.")

          var imageB64: String? = null
          val textNotes = mutableListOf<String>()
          parts.forEach { elem ->
            val obj = elem.jsonObject
            val inline = obj["inlineData"]?.jsonObject ?: obj["inline_data"]?.jsonObject
            val data = inline?.get("data")?.jsonPrimitive?.contentOrNull
            if (!data.isNullOrBlank() && imageB64 == null) {
              imageB64 = data
            }
            obj["text"]?.jsonPrimitive?.contentOrNull?.let { textNotes.add(it) }
          }

          val finalB64 =
            imageB64
              ?: throw IllegalStateException(
                textNotes.firstOrNull()?.take(180)?.let { "مدل تصویر نساخت و پاسخ متنی داد: $it" }
                  ?: "مدل انتخابی Gemini تصویر تولید نکرد. مدل تصویرساز دیگری انتخاب کنید."
              )

          AiGeneratedImageResult(
            imageBytes = decodeBase64OrDataUri(finalB64),
            modelUsed = modelId,
            revisedPrompt = textNotes.firstOrNull(),
          )
        }
      }

      AiProviderType.OPENROUTER -> {
        val message =
          root["choices"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("message")
            ?.jsonObject
            ?: throw IllegalStateException("پاسخ OpenRouter نامعتبر است.")

        val imagesArr = message["images"]?.jsonArray
        val firstImageUrl =
          imagesArr
            ?.firstOrNull()
            ?.jsonObject
            ?.get("image_url")
            ?.jsonObject
            ?.get("url")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: (message["content"] as? JsonArray)?.firstNotNullOfOrNull { item ->
              val obj = item.jsonObject
              if (obj["type"]?.jsonPrimitive?.contentOrNull == "image_url") {
                obj["image_url"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
              } else {
                null
              }
            }

        if (firstImageUrl.isNullOrBlank()) {
          val textFallback =
            (message["content"] as? JsonPrimitive)?.contentOrNull?.take(180)
          throw IllegalStateException(
            if (!textFallback.isNullOrBlank()) {
              "این مدل OpenRouter به‌جای تصویر متن برگرداند: $textFallback"
            } else {
              "مدل انتخابی در OpenRouter تصویری برنگرداند."
            }
          )
        }

        val bytes =
          if (firstImageUrl.startsWith("data:", ignoreCase = true)) {
            decodeBase64OrDataUri(firstImageUrl)
          } else {
            downloadImageBytes(firstImageUrl)
          }

        AiGeneratedImageResult(imageBytes = bytes, modelUsed = modelId)
      }

      else -> {
        val first =
          root["data"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw IllegalStateException("سرویس تصویر خروجی معتبری برنگرداند.")
        val revised = first["revised_prompt"]?.jsonPrimitive?.contentOrNull
        val b64 = first["b64_json"]?.jsonPrimitive?.contentOrNull
        val url = first["url"]?.jsonPrimitive?.contentOrNull
        val bytes =
          when {
            !b64.isNullOrBlank() -> decodeBase64OrDataUri(b64)
            !url.isNullOrBlank() -> downloadImageBytes(url)
            else -> throw IllegalStateException("فیلد تصویر در پاسخ سرور یافت نشد.")
          }
        AiGeneratedImageResult(imageBytes = bytes, modelUsed = modelId, revisedPrompt = revised)
      }
    }
  }

  private fun decodeBase64OrDataUri(raw: String): ByteArray {
    val clean = raw.substringAfter("base64,", missingDelimiterValue = raw).trim()
    return Base64.decode(clean, Base64.DEFAULT)
  }

  private suspend fun downloadImageBytes(imageUrl: String): ByteArray =
    suspendCancellableCoroutine { cont ->
      val cleanUrl =
        validateEndpointUrl(imageUrl)
          ?: throw IllegalStateException("لینک تصویر بازگشتی از سرور HTTPS معتبر ندارد.")
      val req = Request.Builder().url(cleanUrl).get().build()
      val call = httpClient.newCall(req)
      cont.invokeOnCancellation { call.cancel() }
      call.enqueue(
        object : Callback {
          override fun onFailure(call: Call, e: IOException) {
            if (cont.isActive) cont.resumeWithException(e)
          }

          override fun onResponse(call: Call, response: Response) {
            response.use { res ->
              if (!res.isSuccessful) {
                if (cont.isActive) {
                  cont.resumeWithException(
                    IllegalStateException("خطا در دانلود تصویر تولیدشده (کد ${res.code}).")
                  )
                }
                return
              }
              val bytes = res.body?.bytes() ?: ByteArray(0)
              if (bytes.isEmpty()) {
                if (cont.isActive) {
                  cont.resumeWithException(IllegalStateException("فایل تصویر دانلودشده خالی است."))
                }
              } else if (cont.isActive) {
                cont.resume(bytes)
              }
            }
          }
        }
      )
    }

  private fun mapHttpError(code: Int, body: String, provider: AiProviderType): String {
    val brief =
      try {
        val obj = json.parseToJsonElement(body).jsonObject
        obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
          ?: obj["message"]?.jsonPrimitive?.contentOrNull
      } catch (_: Exception) {
        null
      }

    return when (code) {
      401, 403 ->
        "کلید API برای ${provider.displayName} نامعتبر یا فاقد دسترسی است (کد $code)."
      402 ->
        "اعتبار حساب ${provider.displayName} کافی نیست یا مدل انتخاب‌شده پولی است."
      404 -> "مدل یا مسیر درخواستی در ${provider.displayName} یافت نشد (کد 404)."
      429 -> "محدودیت تعداد درخواست یا سهمیه (Rate Limit) در ${provider.displayName} پر شده است."
      in 500..599 -> "خطای موقت سرور ${provider.displayName} (کد $code)."
      else -> "خطای پاسخ از ${provider.displayName} (کد $code)${if (brief != null) ": $brief" else ""}"
    }
  }

  private fun mapNetworkException(e: Exception, provider: AiProviderType): String {
    return when (e) {
      is UnknownHostException ->
        "عدم دسترسی به سرور ${provider.displayName}. اتصال اینترنت یا نیاز به فیلترشکن را بررسی کنید."
      is SocketTimeoutException ->
        "پاسخ از ${provider.displayName} زمان‌بر شد (Timeout). در اینترنت ایران ممکن است این سرویس به VPN نیاز داشته باشد."
      else ->
        "خطا در ارتباط با ${provider.displayName}: ${e.localizedMessage ?: "خطای شبکه"}"
    }
  }

  companion object {
    private const val ANTHROPIC_VERSION = "2023-06-01"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun validateEndpointUrl(rawUrl: String): String? {
      val trimmed = rawUrl.trim().trimEnd('/')
      if (trimmed.startsWith("https://")) return trimmed
      // Allow plain HTTP only for local LAN addresses (e.g. local Ollama/LM Studio)
      if (
        trimmed.startsWith("http://localhost") ||
          trimmed.startsWith("http://127.0.0.1") ||
          trimmed.startsWith("http://192.168.") ||
          trimmed.startsWith("http://10.")
      ) {
        return trimmed
      }
      return null
    }

    fun classifyModel(modelId: String, supportsVision: Boolean): ModelCategory {
      val lower = modelId.lowercase()
      return when {
        "coder" in lower || "codestral" in lower || "code" in lower || "devstral" in lower ->
          ModelCategory.CODING
        "r1" in lower ||
          "reasoner" in lower ||
          lower.startsWith("o1") ||
          lower.startsWith("o3") ||
          lower.startsWith("o4") ||
          "thinking" in lower ||
          "qwq" in lower -> ModelCategory.REASONING
        supportsVision &&
          ("vision" in lower || "vl" in lower || "pixtral" in lower || "llava" in lower) ->
          ModelCategory.VISION
        else -> ModelCategory.CHAT
      }
    }
  }
}
