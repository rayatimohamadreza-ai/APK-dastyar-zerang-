package com.example.model

enum class AiProviderType(
  val id: String,
  val displayName: String,
  val defaultBaseUrl: String,
  val hasOfficialFreeTier: Boolean,
  val tierSummaryFa: String,
  val iranAccessNoteFa: String,
) {
  OPENROUTER(
    id = "openrouter",
    displayName = "OpenRouter",
    defaultBaseUrl = "https://openrouter.ai/api/v1",
    hasOfficialFreeTier = true,
    tierSummaryFa = "مدل‌های رایگان واقعی (:free) + مدل‌های پولی",
    iranAccessNoteFa = "نیاز به بررسی اتصال؛ برخی مسیرها ممکن است به DNS یا فیلترشکن نیاز داشته باشند.",
  ),
  GEMINI(
    id = "gemini",
    displayName = "Google Gemini API",
    defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
    hasOfficialFreeTier = true,
    tierSummaryFa = "دارای پلن رایگان محدود (Rate Limit) در AI Studio",
    iranAccessNoteFa = "سرویس گوگل در اینترنت ایران معمولاً نیازمند VPN است.",
  ),
  GROQ(
    id = "groq",
    displayName = "Groq",
    defaultBaseUrl = "https://api.groq.com/openai/v1",
    hasOfficialFreeTier = true,
    tierSummaryFa = "پلن رایگان توسعه‌دهنده با محدودیت درخواست روزانه",
    iranAccessNoteFa = "بسته به اپراتور اینترنت ایران ممکن است به فیلترشکن نیاز باشد.",
  ),
  DEEPSEEK(
    id = "deepseek",
    displayName = "DeepSeek",
    defaultBaseUrl = "https://api.deepseek.com/v1",
    hasOfficialFreeTier = false,
    tierSummaryFa = "سرویس پولی (نیازمند شارژ حساب)",
    iranAccessNoteFa = "در بسیاری از شبکه‌ها بدون VPN نیز قابل دسترس است.",
  ),
  OPENAI(
    id = "openai",
    displayName = "OpenAI / ChatGPT",
    defaultBaseUrl = "https://api.openai.com/v1",
    hasOfficialFreeTier = false,
    tierSummaryFa = "سرویس پولی (نیازمند اعتبار API)",
    iranAccessNoteFa = "در اینترنت ایران معمولاً نیازمند VPN است.",
  ),
  ANTHROPIC(
    id = "anthropic",
    displayName = "Anthropic Claude",
    defaultBaseUrl = "https://api.anthropic.com/v1",
    hasOfficialFreeTier = false,
    tierSummaryFa = "سرویس پولی (نیازمند اعتبار API)",
    iranAccessNoteFa = "در اینترنت ایران نیازمند VPN است.",
  ),
  CUSTOM_OPENAI(
    id = "custom_openai",
    displayName = "سرویس سازگار OpenAI",
    defaultBaseUrl = "https://api.example.com/v1",
    hasOfficialFreeTier = false,
    tierSummaryFa = "وابسته به سرویس‌دهنده انتخابی شما",
    iranAccessNoteFa = "امکان اتصال مستقیم به سرور شخصی یا واسط HTTPS شما.",
  );

  companion object {
    fun fromId(id: String): AiProviderType = entries.firstOrNull { it.id == id } ?: OPENROUTER
  }
}

enum class ModelCategory(val id: String, val labelFa: String) {
  CHAT("chat", "گفت‌وگو"),
  REASONING("reasoning", "استدلال"),
  CODING("coding", "برنامه‌نویسی"),
  VISION("vision", "تصویر");

  companion object {
    fun fromId(id: String): ModelCategory = entries.firstOrNull { it.id == id } ?: CHAT
  }
}

data class AiModelInfo(
  val modelId: String,
  val displayName: String,
  val category: ModelCategory,
  val isFree: Boolean,
  val quotaNote: String,
  val supportsVision: Boolean,
  val contextLength: Int = 0,
)

data class ApiProfileUi(
  val id: Long,
  val name: String,
  val providerType: AiProviderType,
  val maskedKey: String,
  val baseUrl: String,
  val selectedModelId: String,
  val isDefault: Boolean,
  val autoFallbackEnabled: Boolean,
)

data class ConnectionTestResult(
  val success: Boolean,
  val messageFa: String,
  val fetchedModelCount: Int = 0,
)
