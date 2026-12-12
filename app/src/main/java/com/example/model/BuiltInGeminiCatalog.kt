package com.example.model

data class BuiltInGeminiModelSpec(
  val modelId: String,
  val displayName: String,
  val subtitleFa: String,
  val requiresBlazeBilling: Boolean,
  val supportsAudioAndVision: Boolean = true,
)

object BuiltInGeminiCatalog {
  const val DEFAULT_TEXT_MODEL = "gemini-3.8-flash"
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
        displayName = "Gemini 3.8 Flash",
        subtitleFa = "پیش‌فرض • سریع، دقیق، پشتیبانی کامل از متن، تصویر و صدای ضبط‌شده (بدون نیاز به کلید)",
        requiresBlazeBilling = false,
      ),
      BuiltInGeminiModelSpec(
        modelId = LITE_TEXT_MODEL,
        displayName = "Gemini 3.5 Flash-Lite",
        subtitleFa = "بسیار سریع و سبک • مناسب پاسخ‌های روزمره و مصرف کم اینترنت",
        requiresBlazeBilling = false,
      ),
      BuiltInGeminiModelSpec(
        modelId = REASONING_TEXT_MODEL,
        displayName = "Gemini 4 Argon",
        subtitleFa = "قدرتمندترین مدل برای استدلال عمیق، ریاضی و کدنویسی (نیازمند پلن Blaze در Firebase)",
        requiresBlazeBilling = true,
      ),
    )

  val imageModels: List<ImageModelOption> =
    listOf(
      ImageModelOption(
        modelId = DEFAULT_IMAGE_MODEL,
        displayName = "Nano Banana 2.1 (پیش‌فرض)",
        isFreeTier = false,
        costNoticeFa = "ساخت تصویر با Firebase AI Logic (نیازمند فعال بودن پلن Blaze در پروژه Firebase)",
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
        subtitleFa = "پاسخ‌گویی رایگان به فارسی و مکالمه عمومی بدون نیاز به کلید API (دارای محدودیت نرخ)",
      ),
      KeylessPublicChatSpec(
        modelId = DEEPSEEK_CHAT_MODEL,
        displayName = "DeepSeek Free",
        familyLabelFa = "خانواده DeepSeek • بدون کلید",
        subtitleFa = "مناسب استدلال، کدنویسی و تحلیل دقیق متن بدون کلید API (دارای محدودیت نرخ)",
      ),
      KeylessPublicChatSpec(
        modelId = "mistral",
        displayName = "Mistral Free",
        familyLabelFa = "خانواده Mistral • بدون کلید",
        subtitleFa = "سریع و سبک برای ترجمه، خلاصه‌سازی و گفت‌وگوی فارسی بدون کلید API",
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
        costNoticeFa = "ساخت تصویر رایگان بدون نیاز به کلید API (سرور عمومی با محدودیت نرخ)",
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

