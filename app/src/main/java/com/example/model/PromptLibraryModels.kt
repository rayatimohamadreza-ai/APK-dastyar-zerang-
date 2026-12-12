package com.example.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class PromptCategory(val id: String, val labelFa: String) {
  ALL("all", "همه"),
  WRITING("writing", "نگارش و اداری"),
  CODING("coding", "برنامه‌نویسی"),
  TRANSLATION("translation", "ترجمه و ویرایش"),
  SUMMARY("summary", "خلاصه‌سازی"),
  LEARNING("learning", "آموزش و تحلیل"),
  IMAGE("image", "پرامپت تصویر"),
  CUSTOM("custom", "قالب‌های من");

  companion object {
    fun fromId(id: String?): PromptCategory = entries.firstOrNull { it.id == id } ?: ALL
  }
}

@Serializable
data class PromptTemplateItem(
  val id: String,
  val titleFa: String,
  val subtitleFa: String,
  val categoryId: String,
  val templateText: String,
  val isCustom: Boolean = false,
)

object PersianPromptLibraryCatalog {
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val placeholderRegex = Regex("\\{([^{}\\n]{1,40})\\}")

  val builtInTemplates: List<PromptTemplateItem> =
    listOf(
      PromptTemplateItem(
        id = "writing_official_letter",
        titleFa = "نامه اداری رسمی فارسی",
        subtitleFa = "تنظیم نامه محترمانه با ساختار استاندارد اداری",
        categoryId = PromptCategory.WRITING.id,
        templateText =
          "لطفاً یک نامه اداری رسمی و محترمانه به فارسی برای {مخاطب} با موضوع «{موضوع}» بنویس. نکات کلیدی که باید حتماً در متن بیاید:\n{نکات_کلیدی}",
      ),
      PromptTemplateItem(
        id = "writing_pro_email",
        titleFa = "ایمیل کاری و پیگیری حرفه‌ای",
        subtitleFa = "نگارش ایمیل کوتاه، شفاف و نتیجه‌محور",
        categoryId = PromptCategory.WRITING.id,
        templateText =
          "یک ایمیل حرفه‌ای با لحن {لحن} درباره «{موضوع}» بنویس که شامل عنوان مناسب، مقدمه کوتاه و درخواست مشخص برای {هدف} باشد.",
      ),
      PromptTemplateItem(
        id = "writing_social_caption",
        titleFa = "تولید محتوای شبکه‌های اجتماعی",
        subtitleFa = "پست جذاب همراه با قلاب آغازین و فراخوان اقدام",
        categoryId = PromptCategory.WRITING.id,
        templateText =
          "برای پلتفرم {پلتفرم} یک متن جذاب و خواندنی درباره «{موضوع}» بنویس. مخاطب هدف: {مخاطب}. در ابتدا یک جمله قلاب‌دار و در انتها دعوت به تعامل قرار بده.",
      ),
      PromptTemplateItem(
        id = "coding_debug_review",
        titleFa = "دیباگ و عیب‌یابی تخصصی کد",
        subtitleFa = "پیدا کردن باگ، ریسک‌ها و ارائه نسخه اصلاح‌شده",
        categoryId = PromptCategory.CODING.id,
        templateText =
          "این کد را به زبان {زبان_برنامه‌نویسی} بررسی کن، باگ‌ها و گلوگاه‌های عملکردی آن را توضیح بده و نسخه اصلاح‌شده و تمیز را ارائه کن:\n\n{کد}",
      ),
      PromptTemplateItem(
        id = "coding_architecture",
        titleFa = "طراحی معماری و پیاده‌سازی قابلیت",
        subtitleFa = "ساختار ماژولار، مدل داده و کد نمونه آماده اجرا",
        categoryId = PromptCategory.CODING.id,
        templateText =
          "می‌خواهم قابلیت «{قابلیت}» را در پروژه {فریم‌ورک} پیاده‌سازی کنم. لطفاً معماری پیشنهادی، مدل‌های داده، و کد تمیز و گام‌به‌گام آن را به فارسی توضیح بده.",
      ),
      PromptTemplateItem(
        id = "coding_sql_regex",
        titleFa = "نوشتن کوئری SQL یا Regex دقیق",
        subtitleFa = "تولید دستور بهینه همراه با مثال ورودی و خروجی",
        categoryId = PromptCategory.CODING.id,
        templateText =
          "برای نیاز زیر یک دستور دقیق و بهینه ({نوع_دستور}) بنویس و با ۲ مثال ورودی و خروجی نحوه عملکردش را توضیح بده:\n{شرح_نیاز}",
      ),
      PromptTemplateItem(
        id = "translation_fluent_fa",
        titleFa = "ترجمه روان و بومی به فارسی",
        subtitleFa = "ترجمه طبیعی بدون لحن ماشینی و حفظ اصطلاحات فنی",
        categoryId = PromptCategory.TRANSLATION.id,
        templateText =
          "متن زیر را به فارسی روان، طبیعی و استاندارد ترجمه کن. اصطلاحات تخصصی را دقیق معادل‌یابی کن و از ترجمه تحت‌اللفظی پرهیز کن:\n\n{متن}",
      ),
      PromptTemplateItem(
        id = "translation_bilingual_edit",
        titleFa = "ویراستاری و بازنویسی حرفه‌ای متن",
        subtitleFa = "اصلاح نگارش، املا، نیم‌فاصله و روانی جملات",
        categoryId = PromptCategory.TRANSLATION.id,
        templateText =
          "متن زیر را از نظر املا، نگارش، رعایت نیم‌فاصله و انسجام جملات به سبک {سبک_متن} بازنویسی کن و در پایان تغییرات مهم را فهرست کن:\n\n{متن}",
      ),
      PromptTemplateItem(
        id = "summary_executive",
        titleFa = "خلاصه مدیریتی و نکات کلیدی",
        subtitleFa = "استخراج سریع تصمیم‌ها، اعداد و محورهای اصلی",
        categoryId = PromptCategory.SUMMARY.id,
        templateText =
          "متن زیر را بخوان و خروجی را در ۳ بخش ارائه بده: ۱) خلاصه ۳ خطی، ۲) نکات کلیدی فهرست‌شده، ۳) اقدامات پیشنهادی:\n\n{متن}",
      ),
      PromptTemplateItem(
        id = "summary_meeting_tasks",
        titleFa = "استخراج صورت‌جلسه و وظایف",
        subtitleFa = "تبدیل یادداشت‌های پراکنده به فهرست اقدام و مسئول",
        categoryId = PromptCategory.SUMMARY.id,
        templateText =
          "از یادداشت جلسه زیر یک صورت‌جلسه منظم شامل تصمیمات گرفته‌شده، کارهای معوق و زمان‌بندی پیشنهادی بساز:\n\n{یادداشت}",
      ),
      PromptTemplateItem(
        id = "learning_feynman",
        titleFa = "آموزش مفهومی از صفر تا پیشرفته",
        subtitleFa = "توضیح ساده با مثال واقعی و پرسش خودآزمایی",
        categoryId = PromptCategory.LEARNING.id,
        templateText =
          "مفهوم «{مفهوم}» را به زبان ساده، گام‌به‌گام و با یک مثال ملموس از زندگی روزمره آموزش بده و در پایان ۳ سوال برای سنجش یادگیری طرح کن.",
      ),
      PromptTemplateItem(
        id = "learning_pros_cons",
        titleFa = "تحلیل مقایسه و تصمیم‌گیری",
        subtitleFa = "مقایسه دقیق گزینه‌ها در جدول مزایا و معایب",
        categoryId = PromptCategory.LEARNING.id,
        templateText =
          "بین «{گزینه_اول}» و «{گزینه_دوم}» برای هدف «{هدف}» یک مقایسه دقیق از نظر هزینه، کیفیت، زمان و ریسک انجام بده و در نهایت یک پیشنهاد مشخص بده.",
      ),
      PromptTemplateItem(
        id = "writing_article_outline",
        titleFa = "نگارش متن یا مقاله ساختاریافته",
        subtitleFa = "تولید متن منسجم با تیترهای جذاب، مقدمه و جمع‌بندی",
        categoryId = PromptCategory.WRITING.id,
        templateText =
          "یک متن یا مقاله دقیق و خواندنی درباره «{موضوع}» به فارسی بنویس که شامل تیترهای فرعی، مقدمه جذاب، مثال کاربردی و جمع‌بندی نهایی برای مخاطب {مخاطب} باشد.",
      ),
      PromptTemplateItem(
        id = "translation_en_academic",
        titleFa = "ترجمه به انگلیسی حرفه‌ای و روان",
        subtitleFa = "برگردان دقیق متن فارسی به انگلیسی طبیعی و رسمی",
        categoryId = PromptCategory.TRANSLATION.id,
        templateText =
          "متن فارسی زیر را به انگلیسی روان، طبیعی و حرفه‌ای با لحن {لحن} ترجمه کن و در صورت نیاز ۲ گزینه عنوان یا جمله جایگزین بهتر پیشنهاد بده:\n\n{متن}",
      ),
      PromptTemplateItem(
        id = "summary_bullet_fast",
        titleFa = "خلاصه‌سازی سریع در ۵ نکته طلایی",
        subtitleFa = "چکیده فوق‌سریع مقاله‌ها، اخبار و پیام‌های طولانی",
        categoryId = PromptCategory.SUMMARY.id,
        templateText =
          "متن زیر را با دقت بخوان و بدون حاشیه، کل پیام اصلی آن را در حداکثر ۵ نکته بولت‌دار کوتاه و شفاف به فارسی خلاصه کن:\n\n{متن}",
      ),
      PromptTemplateItem(
        id = "image_neon_persian_scene",
        titleFa = "صحنه سایبرپانک / نئونی ایرانی",
        subtitleFa = "الگوی تخصصی برای تصویرساز دستیار زرنگ",
        categoryId = PromptCategory.IMAGE.id,
        templateText =
          "یک صحنه سینمایی و پرجزئیات از {سوژه} در فضای شبانه با نورپردازی نئونی فیروزه‌ای و بنفش، بازتاب نور روی سطوح، عمق میدان حرفه‌ای و کیفیت بالا.",
      ),
      PromptTemplateItem(
        id = "image_minimal_product",
        titleFa = "عکاسی استودیویی محصول یا لوگو",
        subtitleFa = "نورپردازی تمیز، پس‌زمینه مینیمال و کادر تبلیغاتی",
        categoryId = PromptCategory.IMAGE.id,
        templateText =
          "نمای استودیویی مینیمال از {محصول} روی سطح سنگی تیره با نورپردازی نرم کناری، سایه‌های ظریف، بافت واقعی و کادر تمیز.",
      ),
    )

  fun extractPlaceholders(templateText: String): List<String> =
    placeholderRegex
      .findAll(templateText)
      .map { it.groupValues[1].trim() }
      .filter { it.isNotEmpty() }
      .distinct()
      .toList()

  fun applyPlaceholders(templateText: String, values: Map<String, String>): String {
    var result = templateText
    values.forEach { (key, value) ->
      val cleanVal = value.trim()
      if (cleanVal.isNotEmpty()) {
        result = result.replace("{$key}", cleanVal)
      }
    }
    return result
  }

  fun filterTemplates(
    allTemplates: List<PromptTemplateItem>,
    category: PromptCategory,
    query: String,
  ): List<PromptTemplateItem> {
    val q = query.trim()
    return allTemplates.filter { item ->
      val categoryMatches =
        when (category) {
          PromptCategory.ALL -> true
          PromptCategory.CUSTOM -> item.isCustom
          else -> item.categoryId == category.id
        }
      val queryMatches =
        q.isEmpty() ||
          item.titleFa.contains(q, ignoreCase = true) ||
          item.subtitleFa.contains(q, ignoreCase = true) ||
          item.templateText.contains(q, ignoreCase = true)
      categoryMatches && queryMatches
    }
  }

  fun decodeCustomTemplates(rawJson: String): List<PromptTemplateItem> {
    if (rawJson.isBlank()) return emptyList()
    return runCatching {
        json.decodeFromString<List<PromptTemplateItem>>(rawJson).map {
          it.copy(isCustom = true)
        }
      }
      .getOrDefault(emptyList())
  }

  fun encodeCustomTemplates(items: List<PromptTemplateItem>): String {
    val clean = items.map { it.copy(isCustom = true) }
    return json.encodeToString(clean)
  }
}
