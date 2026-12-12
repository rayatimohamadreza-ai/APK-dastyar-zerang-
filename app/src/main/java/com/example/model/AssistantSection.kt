package com.example.model

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute

@Serializable data class TextChatRoute(val conversationId: Long? = null, val initialPrompt: String? = null)

@Serializable data object HistoryRoute

@Serializable data object ApiSettingsRoute

@Serializable data object VoiceChatRoute

@Serializable data object VoiceVisualizerRoute

@Serializable data object VoiceSettingsRoute

@Serializable data object TtsDiagnosticsRoute

@Serializable data object LiveTalkRoute

@Serializable data object PhoneCommandsRoute

@Serializable data object ImageGeneratorRoute

@Serializable data object PromptTemplatesRoute

@Serializable
data class FeatureStageRoute(val sectionId: String, val voiceReadyHighlight: Boolean = false)

@Serializable data object SettingsRoute

enum class AssistantSectionId {
  TEXT_CHAT,
  VOICE_CHAT,
  LIVE_TALK,
  IMAGE_GENERATOR,
  PHONE_COMMANDS,
  HISTORY,
  SETTINGS;

  companion object {
    fun fromName(name: String): AssistantSectionId =
      entries.firstOrNull { it.name == name } ?: TEXT_CHAT
  }
}

data class AssistantSection(
  val id: AssistantSectionId,
  @StringRes val titleRes: Int,
  @StringRes val descRes: Int,
  val stageNumber: Int,
  val isReady: Boolean,
  val neonColor: Color,
  val icon: ImageVector,
  val testTag: String,
  val plannedCapabilities: List<String>,
)

object ZirakSectionsCatalog {
  val allSections: List<AssistantSection> =
    listOf(
      AssistantSection(
        id = AssistantSectionId.TEXT_CHAT,
        titleRes = R.string.section_text_chat_title,
        descRes = R.string.section_text_chat_desc,
        stageNumber = 2,
        isReady = true,
        neonColor = NeonBlue,
        icon = Icons.Rounded.ChatBubble,
        testTag = "section_card_text_chat",
        plannedCapabilities =
          listOf(
            "مدیریت چندمدلی (OpenRouter، DeepSeek، Gemini، OpenAI، Claude، Groq)",
            "ذخیره امن کلیدهای API با Android Keystore بدون ارسال به سرور ثالث",
            "تشخیص خودکار مدل‌های رایگان و دسته‌بندی بر اساس استدلال، کد و تصویر",
            "حافظه هوشمند اختیاری و ذخیره مکالمات در پایگاه داده محلی Room",
          ),
      ),
      AssistantSection(
        id = AssistantSectionId.VOICE_CHAT,
        titleRes = R.string.section_voice_chat_title,
        descRes = R.string.section_voice_chat_desc,
        stageNumber = 3,
        isReady = true,
        neonColor = NeonCyan,
        icon = Icons.Rounded.Mic,
        testTag = "section_card_voice_chat",
        plannedCapabilities =
          listOf(
            "تشخیص گفتار فارسی و نمایش متن پیش از ارسال به هوش مصنوعی",
            "پشتیبانی از موتور TTS فارسی و تنظیم سرعت و بلندی صدا",
            "پنج پروفایل صدای زنانه و مردانه با امکان پخش نمونه",
            "امکان دانلود اختیاری مدل‌های صوتی سبک با مجوز معتبر",
          ),
      ),
      AssistantSection(
        id = AssistantSectionId.LIVE_TALK,
        titleRes = R.string.section_live_talk_title,
        descRes = R.string.section_live_talk_desc,
        stageNumber = 4,
        isReady = true,
        neonColor = NeonPurple,
        icon = Icons.Rounded.GraphicEq,
        testTag = "section_card_live_talk",
        plannedCapabilities =
          listOf(
            "چرخه خودکار گوش‌دادن، تشخیص سکوت، پاسخ‌دهی و بازگشت به شنیدن",
            "قطع فوری پاسخ دستیار هنگام صحبت کردن کاربر",
            "فرمان بیدارباش «مشتی چه خبر؟» و عبارت جایگزین «دستیار»",
            "اعلان شفاف میکروفون و سازگاری با مدیریت باتری MIUI 12",
          ),
      ),
      AssistantSection(
        id = AssistantSectionId.IMAGE_GENERATOR,
        titleRes = R.string.section_image_gen_title,
        descRes = R.string.section_image_gen_desc,
        stageNumber = 6,
        isReady = true,
        neonColor = NeonGreen,
        icon = Icons.Rounded.AutoAwesome,
        testTag = "section_card_image_gen",
        plannedCapabilities =
          listOf(
            "تبدیل توضیح فارسی به پرامپت دقیق تصویرسازی",
            "سبک‌های واقع‌گرایانه، سینمایی، هنری، سه‌بعدی، فانتزی، لوگو و پوستر",
            "انتخاب نسبت تصویر، ذخیره در گالری و اشتراک‌گذاری",
            "نمایش شفاف مدل‌های رایگان در برابر مدل‌های پولی پیش از اجرا",
          ),
      ),
      AssistantSection(
        id = AssistantSectionId.PHONE_COMMANDS,
        titleRes = R.string.section_phone_cmd_title,
        descRes = R.string.section_phone_cmd_desc,
        stageNumber = 5,
        isReady = true,
        neonColor = NeonCyan,
        icon = Icons.Rounded.PhoneAndroid,
        testTag = "section_card_phone_commands",
        plannedCapabilities =
          listOf(
            "آماده‌سازی پیامک با انتخاب مخاطب و تأیید اجباری کاربر",
            "تنظیم آلارم هوشمند و باز کردن برنامه ساعت",
            "کنترل موسیقی (پخش، توقف، آهنگ بعدی) و اجرای برنامه‌ها با نام مستعار",
            "خواندن و خلاصه‌سازی اعلان‌ها با مجوز رسمی Notification Access",
          ),
      ),
      AssistantSection(
        id = AssistantSectionId.HISTORY,
        titleRes = R.string.section_history_title,
        descRes = R.string.section_history_desc,
        stageNumber = 2,
        isReady = true,
        neonColor = NeonPurple,
        icon = Icons.Rounded.History,
        testTag = "section_card_history",
        plannedCapabilities =
          listOf(
            "نگهداری محلی تمام گفت‌وگوها روی گوشی با Room بدون نیاز به حساب کاربری",
            "مشاهده، ادامه، جست‌وجو، کپی و اشتراک‌گذاری مکالمات قبلی",
            "مدیریت، ویرایش یا پاک‌کردن اطلاعات حافظه هوشمند دستیار",
            "آرشیو تصاویر ساخته‌شده در بخش تصویرساز",
          ),
      ),
      AssistantSection(
        id = AssistantSectionId.SETTINGS,
        titleRes = R.string.section_settings_title,
        descRes = R.string.section_settings_desc,
        stageNumber = 1,
        isReady = true,
        neonColor = NeonGreen,
        icon = Icons.Rounded.Settings,
        testTag = "section_card_settings",
        plannedCapabilities =
          listOf(
            "انتخاب تم و رنگ نئونی دلخواه با ذخیره محلی",
            "بهینه‌سازی انیمیشن‌ها برای Redmi Note 8",
            "راهنمای فارسی MIUI 12 و وضعیت دسترسی بدون VPN",
            "بخش معرفی و اطلاعات توسعه‌دهنده",
          ),
      ),
    )

  fun findById(id: AssistantSectionId): AssistantSection =
    allSections.firstOrNull { it.id == id } ?: allSections.first()
}
