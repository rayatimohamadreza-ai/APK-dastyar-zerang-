package com.example.model

enum class VoiceGender(val labelFa: String) {
  FEMALE("زنانه"),
  MALE("مردانه"),
}

data class VoiceProfile(
  val id: String,
  val speakerNameFa: String,
  val labelFa: String,
  val personaTagFa: String,
  val descriptionFa: String,
  val gender: VoiceGender,
  val pitchMultiplier: Float,
  val rateMultiplier: Float,
  val genderSlotIndex: Int,
  val voiceMatchKeywords: List<String>,
  val sourcePlatformFa: String,
  val sampleTextFa: String,
  val geminiVoiceName: String,
  val bundledSampleFileKey: String,
)

object PersianVoiceProfiles {
  val all: List<VoiceProfile> =
    listOf(
      VoiceProfile(
        id = "female_calm_natural",
        speakerNameFa = "بهاره",
        labelFa = "بهاره • صدای زنانه آرام و طبیعی",
        personaTagFa = "ملایم و گفت‌وگویی",
        descriptionFa = "لحن متعادل، آرام و بسیار مناسب گفت‌وگوهای طولانی و روزمره",
        gender = VoiceGender.FEMALE,
        pitchMultiplier = 1.06f,
        rateMultiplier = 0.94f,
        genderSlotIndex = 0,
        voiceMatchKeywords = listOf("female", "-f-", "fad", "fah", "bahar", "sara", "piper-fa"),
        sourcePlatformFa = "سازگار با موتور TTS فارسی گوشی / صدای داخلی برنامه",
        sampleTextFa = "سلام، من بهاره هستم از دستیار زرنگ؛ با لحن آرام و طبیعی در کنار شما هستم.",
        geminiVoiceName = "Aoede",
        bundledSampleFileKey = "voice_female_calm_natural",
      ),
      VoiceProfile(
        id = "female_young_pleasant",
        speakerNameFa = "نیلوفر",
        labelFa = "نیلوفر • صدای زنانه جوان و صمیمی",
        personaTagFa = "روشن و دلنشین",
        descriptionFa = "تن روشن و صمیمی برای پاسخ‌های روزانه و همراهی دوستانه",
        gender = VoiceGender.FEMALE,
        pitchMultiplier = 1.15f,
        rateMultiplier = 1.02f,
        genderSlotIndex = 1,
        voiceMatchKeywords = listOf("female", "-f-", "fae", "faf", "niloofar", "farsi-f"),
        sourcePlatformFa = "سازگار با Google TTS / صدای داخلی برنامه",
        sampleTextFa = "سلام! من نیلوفر هستم و برای پاسخ‌گویی سریع و کارهای روزانه آماده‌ام.",
        geminiVoiceName = "Zephyr",
        bundledSampleFileKey = "voice_female_young_pleasant",
      ),
      VoiceProfile(
        id = "female_storyteller",
        speakerNameFa = "مهسا",
        labelFa = "مهسا • صدای زنانه راوی و کتاب‌خوان",
        personaTagFa = "شمرده و روایی",
        descriptionFa = "ریتم آرام و ادای دقیق کلمات برای خواندن متن‌های طولانی و خلاصه‌ها",
        gender = VoiceGender.FEMALE,
        pitchMultiplier = 1.01f,
        rateMultiplier = 0.89f,
        genderSlotIndex = 2,
        voiceMatchKeywords = listOf("female", "-f-", "mahsa", "fac", "narrator"),
        sourcePlatformFa = "تنظیم‌شده برای موتورهای فارسی fa-IR / صدای داخلی برنامه",
        sampleTextFa = "سلام، من مهسا هستم. متن‌ها، مقاله‌ها و یادداشت‌های شما را شمرده برایتان می‌خوانم.",
        geminiVoiceName = "Leda",
        bundledSampleFileKey = "voice_female_storyteller",
      ),
      VoiceProfile(
        id = "female_energetic",
        speakerNameFa = "سارا",
        labelFa = "سارا • صدای زنانه پرانرژی و سریع",
        personaTagFa = "چابک و پرنشاط",
        descriptionFa = "پرتحرک، چابک و ایده‌آل برای دستورات فوری گوشی و مکالمه زنده",
        gender = VoiceGender.FEMALE,
        pitchMultiplier = 1.24f,
        rateMultiplier = 1.12f,
        genderSlotIndex = 3,
        voiceMatchKeywords = listOf("female", "-f-", "sara", "fab", "fast"),
        sourcePlatformFa = "سازگار با موتورهای رایگان TTS اندروید و صدای داخلی",
        sampleTextFa = "سلام! من سارا هستم و با انرژی بالا آماده اجرای فرمان‌های فوری شما هستم.",
        geminiVoiceName = "Kore",
        bundledSampleFileKey = "voice_female_energetic",
      ),
      VoiceProfile(
        id = "male_warm_friendly",
        speakerNameFa = "آرش",
        labelFa = "آرش • صدای مردانه گرم و صمیمی",
        personaTagFa = "گرم و دوستانه",
        descriptionFa = "بم ملایم و لحن صمیمی برای گفت‌وگوهای توضیحی و مشاوره",
        gender = VoiceGender.MALE,
        pitchMultiplier = 0.86f,
        rateMultiplier = 0.95f,
        genderSlotIndex = 0,
        voiceMatchKeywords = listOf("male", "-m-", "amir", "arash", "fam", "fan"),
        sourcePlatformFa = "الهام‌گرفته از مدل رایگان Amir (Piper fa-IR) + صدای داخلی",
        sampleTextFa = "سلام، من آرش هستم؛ با صدای گرم و صمیمی در دستیار زرنگ همراه شما هستم.",
        geminiVoiceName = "Puck",
        bundledSampleFileKey = "voice_male_warm_friendly",
      ),
      VoiceProfile(
        id = "male_formal_clear",
        speakerNameFa = "کیان",
        labelFa = "کیان • صدای مردانه رسمی و واضح",
        personaTagFa = "خبری و دقیق",
        descriptionFa = "رسا، جدی و استاندارد برای گزارش‌ها، اخبار و متن‌های اداری",
        gender = VoiceGender.MALE,
        pitchMultiplier = 0.78f,
        rateMultiplier = 1.00f,
        genderSlotIndex = 1,
        voiceMatchKeywords = listOf("male", "-m-", "gyro", "kian", "farid"),
        sourcePlatformFa = "الهام‌گرفته از مدل رایگان Gyro (Piper fa-IR) + صدای داخلی",
        sampleTextFa = "سلام. من کیان هستم و پاسخ‌های دقیق و رسمی دستیار زرنگ را برایتان می‌خوانم.",
        geminiVoiceName = "Orus",
        bundledSampleFileKey = "voice_male_formal_clear",
      ),
      VoiceProfile(
        id = "male_deep_narrator",
        speakerNameFa = "داریوش",
        labelFa = "داریوش • صدای مردانه بم و راوی",
        personaTagFa = "عمیق و مستند",
        descriptionFa = "صدای بم عمیق با ریتم آرام برای مطالعه عمیق و روایت داستان",
        gender = VoiceGender.MALE,
        pitchMultiplier = 0.70f,
        rateMultiplier = 0.90f,
        genderSlotIndex = 2,
        voiceMatchKeywords = listOf("male", "-m-", "ganji", "dariush", "reza"),
        sourcePlatformFa = "الهام‌گرفته از مدل رایگان Ganji (Piper fa-IR) + صدای داخلی",
        sampleTextFa = "درود، من داریوش هستم؛ با لحن بم و آرام در کنار شما برای مرور مطالب هستم.",
        geminiVoiceName = "Charon",
        bundledSampleFileKey = "voice_male_deep_narrator",
      ),
      VoiceProfile(
        id = "male_assistant_crisp",
        speakerNameFa = "پویا",
        labelFa = "پویا • صدای مردانه رسا و دستیار",
        personaTagFa = "سریع و شفاف",
        descriptionFa = "صدای متعادل و چابک برای مکالمه زنده و کنترل فرمان‌های گوشی",
        gender = VoiceGender.MALE,
        pitchMultiplier = 0.93f,
        rateMultiplier = 1.08f,
        genderSlotIndex = 3,
        voiceMatchKeywords = listOf("male", "-m-", "pouya", "reza_ibrahim", "farsi-m"),
        sourcePlatformFa = "سازگار با موتور TTS فارسی گوشی + صدای داخلی",
        sampleTextFa = "سلام! من پویا هستم و آماده‌ام فرمان‌های صوتی شما را سریع اجرا کنم.",
        geminiVoiceName = "Fenrir",
        bundledSampleFileKey = "voice_male_assistant_crisp",
      ),
    )

  val femaleVoices: List<VoiceProfile>
    get() = all.filter { it.gender == VoiceGender.FEMALE }

  val maleVoices: List<VoiceProfile>
    get() = all.filter { it.gender == VoiceGender.MALE }

  fun byGender(gender: VoiceGender?): List<VoiceProfile> =
    if (gender == null) all else all.filter { it.gender == gender }

  fun findById(id: String?): VoiceProfile = all.firstOrNull { it.id == id } ?: all.first()
}

data class InstalledTtsEngine(
  val packageName: String,
  val label: String,
)

enum class TtsPlaybackStatus {
  IDLE,
  LOADING,
  SPEAKING,
  PAUSED,
}

enum class VoicePlaybackSource(val labelFa: String) {
  NONE(""),
  SYSTEM_TTS("موتور TTS فارسی گوشی"),
  CLOUD_GEMINI("صدای ابری فارسی داخلی (Gemini)"),
  BUNDLED_OFFLINE("صدای داخلی آفلاین برنامه"),
}

data class TtsDiagnostics(
  val isInitialized: Boolean = false,
  val isPersianSupported: Boolean = false,
  val activeEngineLabel: String = "",
  val activeEnginePackage: String = "",
  val installedEngines: List<InstalledTtsEngine> = emptyList(),
  val persianVoicesCount: Int = 0,
  val hasDistinctGenderVoices: Boolean = false,
  val activePlaybackSource: VoicePlaybackSource = VoicePlaybackSource.NONE,
  val isAnyPersianAudioReady: Boolean = true,
  val statusNoteFa: String = "در حال بررسی موتور گفتار گوشی...",
)

enum class TtsDiagnosticCategory(val labelFa: String) {
  LOCALE_INIT("زبان فارسی"),
  FOREGROUND_SERVICE("سرویس پیش‌زمینه"),
  AUDIO_FOCUS("فوکوس صدا"),
  SPEAKER_SWITCH("جابه‌جایی گوینده"),
  PLAYBACK("پخش صوت"),
}

data class TtsDiagnosticEvent(
  val id: Long,
  val timestampFormatted: String,
  val category: TtsDiagnosticCategory,
  val titleFa: String,
  val detailFa: String,
  val isSuccess: Boolean = true,
)

data class TtsRuntimeTelemetry(
  val ttsInitStatusCode: Int? = null,
  val faIrAvailabilityCode: Int = -1,
  val faGenericAvailabilityCode: Int = -1,
  val resolvedLocaleTag: String = "",
  val activeSystemVoiceName: String = "",
  val hasAudioFocus: Boolean = false,
  val pausedByAudioFocus: Boolean = false,
  val lastAudioFocusResultLabel: String = "هنوز درخواستی ثبت نشده",
  val lastAudioFocusChangeLabel: String = "بدون رویداد اخیر",
  val audioFocusGrantCount: Int = 0,
  val audioFocusAbandonCount: Int = 0,
  val audioFocusTransientLossCount: Int = 0,
  val audioFocusLossCount: Int = 0,
  val audioFocusGainRecoveryCount: Int = 0,
  val speakerSwitchCount: Int = 0,
  val speakerSwitchFocusPreservedCount: Int = 0,
  val currentSpeakerId: String = "",
  val currentSpeakerNameFa: String = "",
  val previousSpeakerNameFa: String = "",
)

enum class TtsSelfTestPhase(val labelFa: String) {
  IDLE("آماده اجرا"),
  CHECKING_LOCALE("بررسی زبان فارسی و اتصال سرویس..."),
  SPEAKING_FIRST_SPEAKER("پخش گوینده اول (بهاره) در سرویس پیش‌زمینه..."),
  SWITCHING_SECOND_SPEAKER("تغییر مستقیم به گوینده دوم (آرش) با حفظ فوکوس..."),
  TESTING_FOCUS_DUCK_RECOVERY("آزمون وقفه فوکوس صدا و ازسرگیری خودکار..."),
  COMPLETED("تست کامل شد"),
}

data class TtsSelfTestReport(
  val phase: TtsSelfTestPhase = TtsSelfTestPhase.IDLE,
  val isRunning: Boolean = false,
  val persianLocalePassed: Boolean? = null,
  val serviceBoundPassed: Boolean? = null,
  val foregroundPromotedPassed: Boolean? = null,
  val speakerSwitchFocusPassed: Boolean? = null,
  val transientFocusRecoveryPassed: Boolean? = null,
  val summaryFa: String = "آماده اجرای تست خودکار سرویس TTS فارسی، پیش‌زمینه و فوکوس صدا",
)

data class OpenSourceVoiceEngineInfo(
  val name: String,
  val creator: String,
  val license: String,
  val sourcePlatform: String,
  val repoUrl: String,
  val estimatedSize: String,
  val descriptionFa: String,
)

object VerifiedPersianVoiceRepos {
  val engines: List<OpenSourceVoiceEngineInfo> =
    listOf(
      OpenSourceVoiceEngineInfo(
        name = "Rhasspy Piper Persian (amir / gyro / ganji / reza_ibrahim)",
        creator = "Rhasspy Contributors",
        license = "MIT License",
        sourcePlatform = "Hugging Face",
        repoUrl = "https://huggingface.co/rhasspy/piper-voices/tree/main/fa/fa_IR",
        estimatedSize = "حدود ۶۰ مگابایت برای هر مدل صدا (رایگان • خارج از APK)",
        descriptionFa =
          "مجموعه رایگان مدل‌های صدای انسانی فارسی (fa_IR) روی پلتفرم Hugging Face با کیفیت عصبی طبیعی بدون افزایش حجم APK.",
      ),
      OpenSourceVoiceEngineInfo(
        name = "k2-fsa Sherpa-ONNX (vits-piper-fa_IR)",
        creator = "k2-fsa",
        license = "Apache License 2.0",
        sourcePlatform = "GitHub",
        repoUrl = "https://github.com/k2-fsa/sherpa-onnx",
        estimatedSize = "ماژول موتور + مدل انتخابی (رایگان و آفلاین)",
        descriptionFa =
          "موتور کاملاً رایگان و آفلاین تبدیل متن به گفتار اندروید با پشتیبانی مستقیم از مدل‌های Piper فارسی در گوشی‌های شیائومی.",
      ),
      OpenSourceVoiceEngineInfo(
        name = "eSpeak-NG Persian (fa)",
        creator = "eSpeak-NG Contributors",
        license = "GPL-3.0 License",
        sourcePlatform = "GitHub",
        repoUrl = "https://github.com/espeak-ng/espeak-ng",
        estimatedSize = "کمتر از ۱۰ مگابایت (فوق‌سبک)",
        descriptionFa =
          "موتور متن‌باز بسیار سبک و کاملاً آفلاین برای گوشی‌هایی که سرویس گوگل ندارند یا به صدای سریع کم‌مصرف نیاز دارند.",
      ),
      OpenSourceVoiceEngineInfo(
        name = "Speech Recognition & Synthesis by Google (fa-IR)",
        creator = "Google LLC",
        license = "رایگان در Google Play",
        sourcePlatform = "Google Play",
        repoUrl = "https://play.google.com/store/apps/details?id=com.google.android.tts",
        estimatedSize = "رایگان • دانلود بسته فارسی درون تنظیمات TTS",
        descriptionFa =
          "موتور رسمی و رایگان گوگل با پشتیبانی مستقیم از زبان فارسی در گوشی‌های Redmi Note 8 و MIUI 12.",
      ),
    )
}

