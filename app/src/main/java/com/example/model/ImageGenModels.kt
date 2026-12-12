package com.example.model

enum class ImageStylePreset(
  val id: String,
  val labelFa: String,
  val subtitleFa: String,
  val promptModifierEn: String,
) {
  REALISTIC(
    id = "realistic",
    labelFa = "واقع‌گرایانه",
    subtitleFa = "عکاسی طبیعی و جزئیات واقعی",
    promptModifierEn =
      "photorealistic, ultra detailed, natural lighting, 8k DSLR photography, sharp focus, realistic textures",
  ),
  CINEMATIC(
    id = "cinematic",
    labelFa = "سینمایی",
    subtitleFa = "نورپردازی دراماتیک و کادر فیلم",
    promptModifierEn =
      "cinematic film still, dramatic atmospheric lighting, anamorphic lens, rich color grading, shallow depth of field, 8k",
  ),
  ARTISTIC(
    id = "artistic",
    labelFa = "هنری",
    subtitleFa = "نقاشی و تصویرسازی چشم‌نواز",
    promptModifierEn =
      "fine art illustration, expressive brushwork, museum quality artistic composition, rich harmonious palette",
  ),
  THREE_D(
    id = "three_d",
    labelFa = "سه‌بعدی",
    subtitleFa = "رندر مدرن 3D و حجم‌دار",
    promptModifierEn =
      "3D Octane render, volumetric studio lighting, smooth materials, high-detail digital sculpture, crisp render",
  ),
  FANTASY(
    id = "fantasy",
    labelFa = "فانتزی",
    subtitleFa = "فضای رویایی، جادویی و حماسی",
    promptModifierEn =
      "epic fantasy concept art, ethereal glowing atmosphere, intricate magical details, vibrant depth",
  ),
  LOGO_POSTER(
    id = "logo_poster",
    labelFa = "لوگو و پوستر",
    subtitleFa = "طراحی گرافیکی تمیز و مدرن",
    promptModifierEn =
      "clean modern graphic design, balanced minimalist composition, sharp vector shapes, high-contrast studio poster or logo aesthetic",
  );

  companion object {
    fun fromId(id: String): ImageStylePreset = entries.firstOrNull { it.id == id } ?: REALISTIC
  }
}

enum class ImageAspectRatio(
  val ratioLabel: String,
  val labelFa: String,
  val aspectFloat: Float,
  val dallE3Size: String,
  val gptImageSize: String,
) {
  SQUARE_1_1(
    ratioLabel = "1:1",
    labelFa = "مربع ۱:۱",
    aspectFloat = 1f,
    dallE3Size = "1024x1024",
    gptImageSize = "1024x1024",
  ),
  LANDSCAPE_16_9(
    ratioLabel = "16:9",
    labelFa = "عریض ۱۶:۹",
    aspectFloat = 16f / 9f,
    dallE3Size = "1792x1024",
    gptImageSize = "1536x1024",
  ),
  PORTRAIT_9_16(
    ratioLabel = "9:16",
    labelFa = "استوری ۹:۱۶",
    aspectFloat = 9f / 16f,
    dallE3Size = "1024x1792",
    gptImageSize = "1024x1536",
  ),
  STANDARD_4_3(
    ratioLabel = "4:3",
    labelFa = "افقی ۴:۳",
    aspectFloat = 4f / 3f,
    dallE3Size = "1024x1024",
    gptImageSize = "1536x1024",
  ),
  PORTRAIT_3_4(
    ratioLabel = "3:4",
    labelFa = "عمودی ۳:۴",
    aspectFloat = 3f / 4f,
    dallE3Size = "1024x1024",
    gptImageSize = "1024x1536",
  );

  companion object {
    fun fromLabel(label: String): ImageAspectRatio =
      entries.firstOrNull { it.ratioLabel == label } ?: SQUARE_1_1
  }
}

data class ImageModelOption(
  val modelId: String,
  val displayName: String,
  val isFreeTier: Boolean,
  val costNoticeFa: String,
)

data class ImageProviderSupportInfo(
  val supportsImageGeneration: Boolean,
  val headlineFa: String,
  val disclosureFa: String,
  val suggestedModels: List<ImageModelOption>,
)

object ImagePromptBuilder {

  fun buildFinalPrompt(
    userPrompt: String,
    enhancedEnglishPrompt: String,
    style: ImageStylePreset,
    aspectRatio: ImageAspectRatio,
  ): String {
    val base = enhancedEnglishPrompt.trim().ifBlank { userPrompt.trim() }
    if (base.isBlank()) return ""
    val hasStyleCue =
      style.promptModifierEn.split(",").firstOrNull()?.trim()?.let { firstCue ->
        base.contains(firstCue, ignoreCase = true)
      } == true
    return buildString {
      append(base)
      if (!hasStyleCue) {
        append(", ")
        append(style.promptModifierEn)
      }
      append(", aspect ratio ")
      append(aspectRatio.ratioLabel)
    }
  }

  fun buildOfflinePromptTemplate(
    userPrompt: String,
    style: ImageStylePreset,
    aspectRatio: ImageAspectRatio,
  ): String {
    val clean = userPrompt.trim()
    if (clean.isBlank()) return ""
    return "$clean, ${style.promptModifierEn}, composition framed for ${aspectRatio.ratioLabel}"
  }

  fun builtInGeminiImageSupport(): ImageProviderSupportInfo =
    ImageProviderSupportInfo(
      supportsImageGeneration = true,
      headlineFa = "Gemini داخلی با Firebase AI Logic (Nano Banana 2.1)",
      disclosureFa =
        "ساخت تصویر مستقیماً با مدل‌های رسمی Nano Banana 2.1 بدون نیاز به وارد کردن کلید API انجام می‌شود. توجه: در قوانین Firebase، تولید تصویر نیازمند فعال بودن پلن Blaze در پروژه Firebase است.",
      suggestedModels = BuiltInGeminiCatalog.imageModels,
    )

  fun keylessPublicImageSupport(): ImageProviderSupportInfo =
    ImageProviderSupportInfo(
      supportsImageGeneration = true,
      headlineFa = "تصویرساز رایگان عمومی بدون کلید (Pollinations: FLUX / Turbo)",
      disclosureFa =
        "رایگان و بدون نیاز به کلید API یا ثبت‌نام. سرور عمومی ممکن است محدودیت تعداد درخواست موقت (Rate Limit) داشته باشد؛ لطفاً متن‌های محرمانه ارسال نکنید.",
      suggestedModels = KeylessPublicCatalog.imageModels,
    )

  fun inspectProviderSupport(
    provider: AiProviderType,
    cachedModels: List<AiModelInfo>,
  ): ImageProviderSupportInfo {
    return when (provider) {
      AiProviderType.OPENROUTER -> {
        val dynamicImageModels =
          cachedModels
            .filter { model ->
              val lower = model.modelId.lowercase()
              model.category == ModelCategory.VISION ||
                "image" in lower ||
                "flux" in lower ||
                "imagen" in lower ||
                "seedream" in lower ||
                "gpt-5-image" in lower
            }
            .filter {
              val lower = it.modelId.lowercase()
              "image" in lower || "flux" in lower || "imagen" in lower || "seedream" in lower
            }
            .map {
              ImageModelOption(
                modelId = it.modelId,
                displayName = it.displayName,
                isFreeTier = it.isFree,
                costNoticeFa = if (it.isFree) "رایگان با محدودیت نرخ" else "پولی (کسر از اعتبار OpenRouter)",
              )
            }

        val presets =
          listOf(
            ImageModelOption(
              modelId = "google/gemini-2.5-flash-image-preview",
              displayName = "Gemini 2.5 Flash Image (OpenRouter)",
              isFreeTier = false,
              costNoticeFa = "پولی (مصرف اعتبار OpenRouter در هر تصویر)",
            ),
            ImageModelOption(
              modelId = "black-forest-labs/flux.2-pro",
              displayName = "FLUX.2 Pro (OpenRouter)",
              isFreeTier = false,
              costNoticeFa = "پولی (بر اساس تعرفه مدل در OpenRouter)",
            ),
            ImageModelOption(
              modelId = "google/gemini-2.0-flash-exp:free",
              displayName = "Gemini 2.0 Flash Exp (:free)",
              isFreeTier = true,
              costNoticeFa = "رایگان (:free) — ممکن است خروجی تصویر در برخی زمان‌ها محدود شود",
            ),
          )

        val merged = (dynamicImageModels + presets).distinctBy { it.modelId }
        ImageProviderSupportInfo(
          supportsImageGeneration = true,
          headlineFa = "OpenRouter از مدل‌های تصویرساز پشتیبانی می‌کند",
          disclosureFa =
            "مدل‌های دارای برچسب :free رایگان ولی با محدودیت نرخ هستند؛ سایر مدل‌های تصویرساز OpenRouter بسته به تعرفه از اعتبار حساب شما کسر می‌کنند.",
          suggestedModels = merged,
        )
      }

      AiProviderType.GEMINI -> {
        val dynamic =
          cachedModels
            .filter {
              val lower = it.modelId.lowercase()
              "imagen" in lower || "image" in lower
            }
            .map {
              ImageModelOption(
                modelId = it.modelId,
                displayName = it.displayName,
                isFreeTier = true,
                costNoticeFa = "پلن رایگان AI Studio محدود است؛ در صورت خطای 403/429 به بیلینگ نیاز دارد",
              )
            }
        val presets =
          listOf(
            ImageModelOption(
              modelId = BuiltInGeminiCatalog.DEFAULT_IMAGE_MODEL,
              displayName = "Gemini Nano Banana 2.1",
              isFreeTier = false,
              costNoticeFa = "مدل سریع تصویرسازی (نیازمند Billing در Google AI Studio)",
            ),
            ImageModelOption(
              modelId = BuiltInGeminiCatalog.PRO_IMAGE_MODEL,
              displayName = "Gemini 3 Pro Image",
              isFreeTier = false,
              costNoticeFa = "کیفیت استودیویی (نیازمند Billing در Google AI Studio)",
            ),
            ImageModelOption(
              modelId = "imagen-3.0-generate-002",
              displayName = "Imagen 3.0",
              isFreeTier = false,
              costNoticeFa = "پولی (نیازمند حساب دارای Billing در Gemini API)",
            ),
          )
        val merged = (dynamic + presets).distinctBy { it.modelId }
        ImageProviderSupportInfo(
          supportsImageGeneration = true,
          headlineFa = "پشتیبانی از تولید تصویر با Gemini / Imagen",
          disclosureFa =
            "توجه شفاف: Google AI Studio در پلن رایگان برای ساخت تصویر محدودیت شدید یا الزام Billing دارد؛ اگر خطای سهمیه یا دسترسی دریافت کردید، وضعیت Billing یا OpenRouter را بررسی کنید.",
          suggestedModels = merged,
        )
      }

      AiProviderType.OPENAI ->
        ImageProviderSupportInfo(
          supportsImageGeneration = true,
          headlineFa = "پشتیبانی مستقیم OpenAI Images API",
          disclosureFa = "همه مدل‌های تصویرساز OpenAI پولی هستند و به ازای هر تصویر از شارژ حساب شما کسر می‌شود.",
          suggestedModels =
            listOf(
              ImageModelOption(
                modelId = "gpt-image-1",
                displayName = "GPT Image 1",
                isFreeTier = false,
                costNoticeFa = "پولی (تعرفه استاندارد OpenAI)",
              ),
              ImageModelOption(
                modelId = "dall-e-3",
                displayName = "DALL·E 3",
                isFreeTier = false,
                costNoticeFa = "پولی (تعرفه استاندارد OpenAI)",
              ),
            ),
        )

      AiProviderType.CUSTOM_OPENAI ->
        ImageProviderSupportInfo(
          supportsImageGeneration = true,
          headlineFa = "سرویس سفارشی سازگار با /images/generations",
          disclosureFa =
            "رایگان یا پولی بودن به سرور انتخابی شما بستگی دارد. نام دقیق مدل تصویرساز سرور خود را وارد کنید.",
          suggestedModels =
            listOf(
              ImageModelOption(
                modelId = "flux-schnell",
                displayName = "Flux / Custom Image Model",
                isFreeTier = false,
                costNoticeFa = "وابسته به سرویس‌دهنده سفارشی شما",
              )
            ),
        )

      AiProviderType.GROQ, AiProviderType.DEEPSEEK, AiProviderType.ANTHROPIC ->
        ImageProviderSupportInfo(
          supportsImageGeneration = false,
          headlineFa = "${provider.displayName} سرویس تولید تصویر ندارد",
          disclosureFa =
            "${provider.displayName} فقط برای گفت‌وگو، کدنویسی و تحلیل متن است و خروجی ساخت تصویر ارائه نمی‌دهد. برای ساخت تصویر، پروفایل OpenRouter، Google Gemini یا OpenAI را انتخاب کنید.",
          suggestedModels = emptyList(),
        )
    }
  }
}
