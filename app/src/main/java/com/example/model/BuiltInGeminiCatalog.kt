package com.example.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class BuiltInGeminiModelSpec(
  val modelId: String,
  val displayName: String,
  val subtitleFa: String,
  val requiresBlazeBilling: Boolean,
  val supportsAudioAndVision: Boolean = true,
)

enum class PersianResponseSpeedMode(
  val id: String,
  val labelFa: String,
  val shortHintFa: String,
) {
  FAST(
    id = "fast",
    labelFa = "فوق‌سریع",
    shortHintFa = "پاسخ فوری، کوتاه و مستقیم با کمترین تأخیر",
  ),
  BALANCED(
    id = "balanced",
    labelFa = "دقیق و سریع",
    shortHintFa = "تعادل ایده‌آل میان سرعت بالا و دقت فارسی",
  ),
  DEEP(
    id = "deep",
    labelFa = "تحلیل کامل",
    shortHintFa = "بررسی عمیق‌تر و جامع‌تر موضوعات پیچیده",
  );

  companion object {
    fun fromId(id: String?): PersianResponseSpeedMode =
      entries.firstOrNull { it.id == id?.trim() } ?: BALANCED
  }
}

@Serializable
data class WebGroundingSource(
  val title: String,
  val uri: String,
  val domain: String = "",
)

@Serializable
data class ChatGroundingPayload(
  val searchQueries: List<String> = emptyList(),
  val sources: List<WebGroundingSource> = emptyList(),
  val searchEntryPointHtml: String? = null,
  val usedWebSearch: Boolean = false,
) {
  companion object {
    private val json = Json {
      ignoreUnknownKeys = true
      encodeDefaults = false
    }

    fun encode(payload: ChatGroundingPayload?): String? {
      if (payload == null) return null
      if (
        !payload.usedWebSearch &&
          payload.sources.isEmpty() &&
          payload.searchQueries.isEmpty() &&
          payload.searchEntryPointHtml.isNullOrBlank()
      ) {
        return null
      }
      return json.encodeToString(payload)
    }

    fun decode(raw: String?): ChatGroundingPayload? {
      if (raw.isNullOrBlank()) return null
      return runCatching { json.decodeFromString<ChatGroundingPayload>(raw) }.getOrNull()
    }
  }
}

object BuiltInGeminiCatalog {
  const val DEFAULT_TEXT_MODEL = "gemini-4-hydrogen"
  const val FLASH_TEXT_MODEL = "gemini-3.8-flash"
  const val LITE_TEXT_MODEL = "gemini-3.5-flash-lite"
  const val REASONING_TEXT_MODEL = "gemini-4-argon"

  const val DEFAULT_IMAGE_MODEL = "gemini-nano-banana-2.1"
  const val PRO_IMAGE_MODEL = "gemini-3-pro-image"
  const val LITE_IMAGE_MODEL = "gemini-3.1-flash-lite-image"
  const val DEFAULT_TTS_MODEL = "gemini-3.1-flash-tts-preview"

  val textModels: List<BuiltInGeminiModelSpec> =
    listOf(
      BuiltInGeminiModelSpec(
        modelId = DEFAULT_TEXT_MODEL,
        displayName = "Gemini 4 Hydrogen (پیش‌فرض)",
        subtitleFa =
          "جدیدترین مدل پرچم‌دار • سریع و دقیق با جستجوی آنلاین گوگل، فارسی روان، تصویر، PDF و صوت",
        requiresBlazeBilling = false,
      ),
      BuiltInGeminiModelSpec(
        modelId = LITE_TEXT_MODEL,
        displayName = "Gemini 3.5 Flash-Lite (فوق‌سریع)",
        subtitleFa =
          "کمترین زمان انتظار • مناسب جستجوی فوری وب، پاسخ‌های سریع روزمره و مصرف کم اینترنت",
        requiresBlazeBilling = false,
      ),
      BuiltInGeminiModelSpec(
        modelId = FLASH_TEXT_MODEL,
        displayName = "Gemini 3.8 Flash",
        subtitleFa =
          "سریع و همه‌کاره • پشتیبانی کامل از جستجوی گوگل، متن، تصویر و فایل‌های طولانی",
        requiresBlazeBilling = false,
      ),
      BuiltInGeminiModelSpec(
        modelId = REASONING_TEXT_MODEL,
        displayName = "Gemini 4 Argon (تحلیل عمیق)",
        subtitleFa =
          "قدرتمندترین مدل برای استدلال عمیق، کدنویسی پیشرفته و پژوهش آنلاین (نیازمند پلن Blaze در Firebase)",
        requiresBlazeBilling = true,
      ),
    )

  val imageModels: List<ImageModelOption> =
    listOf(
      ImageModelOption(
        modelId = DEFAULT_IMAGE_MODEL,
        displayName = "Nano Banana 2.1 (پیش‌فرض)",
        isFreeTier = false,
        costNoticeFa =
          "ساخت تصویر با Firebase AI Logic (نیازمند فعال بودن پلن Blaze در پروژه Firebase)",
      ),
      ImageModelOption(
        modelId = PRO_IMAGE_MODEL,
        displayName = "Gemini 3 Pro Image",
        isFreeTier = false,
        costNoticeFa = "کیفیت استودیویی و جزئیات بالا (نیازمند پلن Blaze در Firebase)",
      ),
      ImageModelOption(
        modelId = LITE_IMAGE_MODEL,
        displayName = "Gemini 3.1 Flash-Lite Image",
        isFreeTier = false,
        costNoticeFa = "ساخت بسیار سریع تصویر (نیازمند پلن Blaze در Firebase)",
      ),
    )

  fun normalizeTextModel(modelId: String?): String {
    val clean = modelId?.trim().orEmpty()
    return if (textModels.any { it.modelId == clean }) clean else DEFAULT_TEXT_MODEL
  }

  fun normalizeImageModel(modelId: String?): String {
    val clean = modelId?.trim().orEmpty()
    return if (imageModels.any { it.modelId == clean }) clean else DEFAULT_IMAGE_MODEL
  }

  fun findTextModel(modelId: String?): BuiltInGeminiModelSpec =
    textModels.firstOrNull { it.modelId == modelId } ?: textModels.first()
}

enum class AiEngineMode(val id: String, val labelFa: String) {
  BUILT_IN_GEMINI("built_in_gemini", "Gemini داخلی (بدون کلید)"),
  KEYLESS_PUBLIC("keyless_public", "مدل‌های رایگان بدون کلید"),
  CUSTOM_PROFILE("custom_profile", "کلید API شخصی (BYOK)");

  companion object {
    fun fromId(id: String?): AiEngineMode =
      entries.firstOrNull { it.id == id } ?: BUILT_IN_GEMINI
  }
}

data class KeylessPublicChatSpec(
  val modelId: String,
  val displayName: String,
  val familyLabelFa: String,
  val subtitleFa: String,
)

object KeylessPublicCatalog {
  const val BASE_URL = "https://gen.pollinations.ai"
  const val DEFAULT_CHAT_MODEL = "openai"
  const val DEEPSEEK_CHAT_MODEL = "deepseek"
  const val DEFAULT_IMAGE_MODEL = "flux"

  val chatModels: List<KeylessPublicChatSpec> =
    listOf(
      KeylessPublicChatSpec(
        modelId = DEFAULT_CHAT_MODEL,
        displayName = "ChatGPT Free (OpenAI)",
        familyLabelFa = "خانواده GPT • بدون کلید",
        subtitleFa =
          "پاسخ‌گویی رایگان به فارسی و مکالمه عمومی بدون نیاز به کلید API (دارای محدودیت نرخ)",
      ),
      KeylessPublicChatSpec(
        modelId = DEEPSEEK_CHAT_MODEL,
        displayName = "DeepSeek Free",
        familyLabelFa = "خانواده DeepSeek • بدون کلید",
        subtitleFa =
          "مناسب استدلال، کدنویسی و تحلیل دقیق متن بدون کلید API (دارای محدودیت نرخ)",
      ),
      KeylessPublicChatSpec(
        modelId = "mistral",
        displayName = "Mistral Free",
        familyLabelFa = "خانواده Mistral • بدون کلید",
        subtitleFa =
          "سریع و سبک برای ترجمه، خلاصه‌سازی و گفت‌وگوی فارسی بدون کلید API",
      ),
      KeylessPublicChatSpec(
        modelId = "qwen-coder",
        displayName = "Qwen Coder Free",
        familyLabelFa = "خانواده Qwen • بدون کلید",
        subtitleFa = "تخصصی برای نوشتن کد و رفع اشکال رایگان بدون کلید API",
      ),
    )

  val imageModels: List<ImageModelOption> =
    listOf(
      ImageModelOption(
        modelId = DEFAULT_IMAGE_MODEL,
        displayName = "FLUX Free (رایگان عمومی)",
        isFreeTier = true,
        costNoticeFa =
          "ساخت تصویر رایگان بدون نیاز به کلید API (سرور عمومی با محدودیت نرخ)",
      ),
      ImageModelOption(
        modelId = "turbo",
        displayName = "SDXL Turbo Free",
        isFreeTier = true,
        costNoticeFa = "تولید سریع و رایگان تصویر بدون کلید API (محدودیت نرخ عمومی)",
      ),
      ImageModelOption(
        modelId = "zimage",
        displayName = "Z-Image Free",
        isFreeTier = true,
        costNoticeFa = "مدل رایگان عمومی تصویرسازی بدون کلید API",
      ),
    )

  fun normalizeChatModel(modelId: String?): String {
    val clean = modelId?.trim().orEmpty()
    return if (chatModels.any { it.modelId == clean }) clean else DEFAULT_CHAT_MODEL
  }

  fun normalizeImageModel(modelId: String?): String {
    val clean = modelId?.trim().orEmpty()
    return if (imageModels.any { it.modelId == clean }) clean else DEFAULT_IMAGE_MODEL
  }

  fun findChatModel(modelId: String?): KeylessPublicChatSpec =
    chatModels.firstOrNull { it.modelId == modelId } ?: chatModels.first()

  fun buildFailoverCandidates(preferredModelId: String?): List<String> {
    val primary = normalizeChatModel(preferredModelId)
    val ordered = listOf(primary) + chatModels.map { it.modelId }
    return ordered.distinct()
  }

  fun dimensionsForAspectRatio(aspectRatio: ImageAspectRatio): Pair<Int, Int> =
    when (aspectRatio) {
      ImageAspectRatio.SQUARE_1_1 -> 1024 to 1024
      ImageAspectRatio.LANDSCAPE_16_9 -> 1280 to 720
      ImageAspectRatio.PORTRAIT_9_16 -> 720 to 1280
      ImageAspectRatio.STANDARD_4_3 -> 1152 to 864
      ImageAspectRatio.PORTRAIT_3_4 -> 864 to 1152
    }

  fun buildPollinationsImageUrl(
    encodedPrompt: String,
    modelId: String,
    aspectRatio: ImageAspectRatio,
  ): String {
    val safeModel = normalizeImageModel(modelId)
    val (width, height) = dimensionsForAspectRatio(aspectRatio)
    return "$BASE_URL/image/$encodedPrompt?model=$safeModel&width=$width&height=$height&nologo=true"
  }
}
