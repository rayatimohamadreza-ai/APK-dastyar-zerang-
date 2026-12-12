package com.example.model

import kotlinx.serialization.Serializable

enum class PhoneCommandTab(val labelFa: String) {
  SMS_COMMAND("پیامک و فرمان سریع"),
  ALARM_MEDIA("آلارم و موسیقی"),
  APPS("برنامه‌ها و مستعار"),
  NOTIFICATIONS("اعلان‌ها"),
}

enum class MediaAction(val labelFa: String) {
  PLAY_PAUSE("پخش / توقف"),
  NEXT("آهنگ بعدی"),
  PREVIOUS("آهنگ قبلی"),
  STOP("توقف کامل"),
  OPEN_MUSIC_APP("باز کردن موزیک‌پلیر"),
}

data class SmsDraft(
  val contactName: String = "",
  val phoneNumber: String = "",
  val message: String = "",
)

@Serializable
data class CustomAppAlias(
  val aliasFa: String,
  val packageName: String,
  val appLabel: String,
)

data class InstalledAppEntry(
  val packageName: String,
  val label: String,
  val builtInAliases: List<String> = emptyList(),
)

data class CapturedNotificationItem(
  val key: String,
  val packageName: String,
  val appName: String,
  val title: String,
  val text: String,
  val timestampMs: Long,
)

sealed interface ParsedPhoneCommand {
  data class SetAlarm(val hour: Int, val minute: Int, val label: String) : ParsedPhoneCommand

  data class PrepareSms(val recipientHint: String, val phoneNumber: String, val message: String) :
    ParsedPhoneCommand

  data class MediaControl(val action: MediaAction) : ParsedPhoneCommand

  data class LaunchApp(val appQuery: String) : ParsedPhoneCommand

  data object ReadNotifications : ParsedPhoneCommand

  data class Unknown(val rawText: String) : ParsedPhoneCommand
}

object PhoneCommandParser {

  val builtInPersianAliases: Map<String, List<String>> =
    mapOf(
      "whatsapp" to listOf("واتساپ", "واتس اپ", "whatsapp"),
      "telegram" to listOf("تلگرام", "تله گرام", "telegram"),
      "instagram" to listOf("اینستاگرام", "اینستا", "instagram", "insta"),
      "eitaa" to listOf("ایتا", "eitaa"),
      "rubika" to listOf("روبیکا", "rubika"),
      "bale" to listOf("بله", "bale"),
      "snapp" to listOf("اسنپ", "snapp"),
      "divar" to listOf("دیوار", "divar"),
      "neshan" to listOf("نشان", "نقشه نشان", "neshan"),
      "balad" to listOf("بلد", "نقشه بلد", "balad"),
      "maps" to listOf("نقشه", "گوگل مپ", "مپ", "maps"),
      "camera" to listOf("دوربین", "کمرا", "camera"),
      "dialer" to listOf("تلفن", "شماره گیر", "تماس", "phone"),
      "contacts" to listOf("مخاطبین", "دفترچه تلفن", "contacts"),
      "gallery" to listOf("گالری", "تصاویر", "gallery"),
      "settings" to listOf("تنظیمات گوشی", "تنظیمات", "settings"),
      "calculator" to listOf("ماشین حساب", "حسابگر", "calculator"),
      "clock" to listOf("ساعت", "آلارم", "clock"),
      "chrome" to listOf("کروم", "مرورگر", "chrome"),
      "youtube" to listOf("یوتیوب", "youtube"),
      "spotify" to listOf("اسپاتیفای", "spotify"),
      "music" to listOf("موزیک", "موسیقی", "پخش کننده موسیقی", "music"),
    )

  fun normalizeDigits(raw: String): String {
    val sb = StringBuilder(raw.length)
    for (ch in raw) {
      when (ch) {
        in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
        in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
        else -> sb.append(ch)
      }
    }
    return sb.toString()
  }

  fun parse(rawCommand: String): ParsedPhoneCommand {
    val normalized =
      WakeWordMatcher.normalizePersian(normalizeDigits(rawCommand))
    if (normalized.isEmpty()) return ParsedPhoneCommand.Unknown(rawCommand)

    // 1. Notifications summary
    if (
      normalized.contains("اعلان") ||
        normalized.contains("نوتیف") ||
        normalized.contains("نوتیفیکیشن")
    ) {
      return ParsedPhoneCommand.ReadNotifications
    }

    // 2. Music / Media control
    when {
      normalized.contains("اهنگ بعد") ||
        normalized.contains("آهنگ بعد") ||
        normalized.contains("موزیک بعد") ||
        normalized.contains("ترک بعد") ||
        normalized.contains("برو بعدی") -> return ParsedPhoneCommand.MediaControl(MediaAction.NEXT)
      normalized.contains("اهنگ قبل") ||
        normalized.contains("آهنگ قبل") ||
        normalized.contains("موزیک قبل") ||
        normalized.contains("ترک قبل") ->
        return ParsedPhoneCommand.MediaControl(MediaAction.PREVIOUS)
      normalized.contains("توقف موسیقی") ||
        normalized.contains("توقف موزیک") ||
        normalized.contains("قطع موسیقی") ||
        normalized.contains("قطع اهنگ") ||
        normalized.contains("موزیک رو قطع") ->
        return ParsedPhoneCommand.MediaControl(MediaAction.STOP)
      normalized.contains("پخش موسیقی") ||
        normalized.contains("پخش موزیک") ||
        normalized.contains("اهنگ پخش") ||
        normalized.contains("آهنگ پخش") ||
        normalized.contains("موزیک رو پخش") ||
        normalized.contains("توقف اهنگ") ||
        normalized.contains("توقف آهنگ") ||
        normalized.contains("پاز") ->
        return ParsedPhoneCommand.MediaControl(MediaAction.PLAY_PAUSE)
    }

    // 3. Alarm
    if (
      normalized.contains("الارم") ||
        normalized.contains("آلارم") ||
        normalized.contains("هشدار ساعت") ||
        normalized.contains("بیدارم کن") ||
        normalized.contains("زنگ ساعت")
    ) {
      val timeMatch = Regex("(\\d{1,2})(?:[:\\s]+(\\d{1,2}))?").find(normalized)
      if (timeMatch != null) {
        var hour = timeMatch.groupValues[1].toIntOrNull() ?: 7
        val minute = (timeMatch.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
        val isPm =
          normalized.contains("شب") ||
            normalized.contains("عصر") ||
            normalized.contains("بعدازظهر") ||
            normalized.contains("بعد از ظهر")
        val isAm = normalized.contains("صبح")
        if (isPm && hour in 1..11) {
          hour += 12
        } else if (isAm && hour == 12) {
          hour = 0
        }
        hour = hour.coerceIn(0, 23)
        val label =
          if (normalized.contains("برای")) {
            normalized.substringAfter("برای").trim().take(40).ifBlank { "آلارم دستیار زرنگ" }
          } else {
            "آلارم دستیار زرنگ"
          }
        return ParsedPhoneCommand.SetAlarm(hour = hour, minute = minute, label = label)
      }
      return ParsedPhoneCommand.SetAlarm(hour = 7, minute = 0, label = "آلارم دستیار زرنگ")
    }

    // 4. SMS Preparation (Always requires user confirmation before sending)
    if (
      normalized.contains("پیامک") ||
        normalized.contains("اس ام اس") ||
        normalized.contains("پیام بده") ||
        normalized.contains("پیام بفرست")
    ) {
      val phoneMatch = Regex("(?:\\+98|0)?9\\d{9}|\\b\\d{5,13}\\b").find(normalized)
      val phone = phoneMatch?.value.orEmpty()
      val hasToDelimiter = normalized.contains(" به ")
      val afterTo =
        when {
          hasToDelimiter -> normalized.substringAfter(" به ").trim()
          else ->
            normalized
              .replace(Regex("^(?:اس ام اس|پیامک|پیام)\\s*(?:بده|بفرست|ارسال کن)?"), "")
              .trim()
        }
      val recipientHint =
        when {
          phone.isNotEmpty() -> phone
          hasToDelimiter -> afterTo.split(" ").firstOrNull().orEmpty()
          else -> ""
        }
      val body =
        when {
          phone.isNotEmpty() -> afterTo.replace(phone, "").trim()
          recipientHint.isNotEmpty() && afterTo.startsWith(recipientHint) ->
            afterTo.removePrefix(recipientHint).trim()
          else -> afterTo
        }.removePrefix("که").removePrefix("بگو").trim()

      return ParsedPhoneCommand.PrepareSms(
        recipientHint = if (phone.isEmpty()) recipientHint else "",
        phoneNumber = phone,
        message = body,
      )
    }

    // 5. Launch App
    val launchVerbs = listOf("باز کن", "اجرا کن", "رو باز", "را باز", "برنامه ", "اپ ")
    if (launchVerbs.any { normalized.contains(it) }) {
      val stripWords = setOf("برنامه", "اپلیکیشن", "اپ", "را", "رو", "باز", "اجرا", "کن", "لطفا", "لطفاً")
      val cleanedQuery =
        normalized
          .split(" ")
          .filter { token -> token.isNotBlank() && token !in stripWords }
          .joinToString(" ")
          .trim()
      if (cleanedQuery.isNotBlank()) {
        return ParsedPhoneCommand.LaunchApp(cleanedQuery)
      }
    }

    return ParsedPhoneCommand.Unknown(rawCommand)
  }
}
