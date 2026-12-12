package com.example.commands

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.view.KeyEvent
import androidx.core.net.toUri
import com.example.model.CustomAppAlias
import com.example.model.InstalledAppEntry
import com.example.model.MediaAction
import com.example.model.PhoneCommandParser
import com.example.model.WakeWordMatcher
import java.util.Locale

/**
 * Executes real Android phone commands using Play-compliant intents, AudioManager media keys,
 * zero-permission contact URI picking, and MAIN/LAUNCHER PackageManager queries.
 */
class PhoneCommandExecutor(private val context: Context) {

  fun parsePickedPhoneContact(uri: Uri): Pair<String, String>? {
    val projection =
      arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
      )
    return runCatching {
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
            val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
            if (number.isNotBlank()) name to number else null
          } else {
            null
          }
        }
      }
      .getOrNull()
  }

  fun launchConfirmedSmsComposer(phoneNumber: String, message: String): Result<String> {
    val cleanNumber = phoneNumber.trim()
    if (cleanNumber.isEmpty()) {
      return Result.failure(IllegalArgumentException("شماره گیرنده پیامک وارد نشده است."))
    }
    val intent =
      Intent(Intent.ACTION_SENDTO).apply {
        data = "smsto:${Uri.encode(cleanNumber)}".toUri()
        putExtra("sms_body", message.trim())
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
      context.startActivity(intent)
      "صفحه ارسال پیامک به $cleanNumber با متن آماده باز شد."
    }.recoverCatching {
      throw IllegalStateException("برنامه پیامک روی این گوشی یافت نشد.")
    }
  }

  fun setAlarm(hour: Int, minute: Int, label: String): Result<String> {
    val safeHour = hour.coerceIn(0, 23)
    val safeMin = minute.coerceIn(0, 59)
    val intent =
      Intent(AlarmClock.ACTION_SET_ALARM).apply {
        putExtra(AlarmClock.EXTRA_HOUR, safeHour)
        putExtra(AlarmClock.EXTRA_MINUTES, safeMin)
        putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "آلارم دستیار زرنگ" })
        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
      context.startActivity(intent)
      val formatted = String.format(Locale.US, "%02d:%02d", safeHour, safeMin)
      "درخواست تنظیم آلارم برای ساعت $formatted به برنامه ساعت ارسال شد."
    }.recoverCatching {
      throw IllegalStateException("برنامه ساعت سازگار روی گوشی پیدا نشد.")
    }
  }

  fun openClockAlarms(): Result<String> {
    val intent =
      Intent(AlarmClock.ACTION_SHOW_ALARMS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    return runCatching {
      context.startActivity(intent)
      "برنامه ساعت و آلارم‌ها باز شد."
    }.recoverCatching {
      throw IllegalStateException("برنامه ساعت در دسترس نیست.")
    }
  }

  fun isMusicCurrentlyPlaying(): Boolean {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    return audioManager?.isMusicActive == true
  }

  fun dispatchMediaAction(action: MediaAction): Result<String> {
    if (action == MediaAction.OPEN_MUSIC_APP) {
      val musicIntent =
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      return runCatching {
        context.startActivity(musicIntent)
        "برنامه پخش‌کننده موسیقی باز شد."
      }.recoverCatching {
        throw IllegalStateException("پخش‌کننده موسیقی پیش‌فرضی روی گوشی یافت نشد.")
      }
    }

    val audioManager =
      context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ?: return Result.failure(IllegalStateException("سرویس صوتی سیستم در دسترس نیست."))

    val keyCode =
      when (action) {
        MediaAction.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        MediaAction.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
        MediaAction.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        MediaAction.STOP -> KeyEvent.KEYCODE_MEDIA_STOP
        MediaAction.OPEN_MUSIC_APP -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
      }

    return runCatching {
      audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
      audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
      "دستور «${action.labelFa}» برای پخش‌کننده موسیقی ارسال شد."
    }
  }

  fun loadLaunchableApps(): List<InstalledAppEntry> {
    val pm = context.packageManager
    val launcherIntent =
      Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }

    val resolveInfos =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
      } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launcherIntent, 0)
      }

    return resolveInfos
      .mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == context.packageName) return@mapNotNull null
        val label = info.loadLabel(pm).toString().trim().ifBlank { pkg }
        val builtIn =
          PhoneCommandParser.builtInPersianAliases.entries
            .filter { (key, _) ->
              pkg.contains(key, ignoreCase = true) || label.contains(key, ignoreCase = true)
            }
            .flatMap { it.value }
            .distinct()
        InstalledAppEntry(packageName = pkg, label = label, builtInAliases = builtIn)
      }
      .distinctBy { it.packageName }
      .sortedBy { it.label.lowercase(java.util.Locale.ROOT) }
  }

  fun launchAppPackage(packageName: String, label: String): Result<String> {
    val launchIntent =
      context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
        ?: return Result.failure(
          IllegalStateException("برنامه «$label» قابلیت اجرای مستقیم ندارد یا حذف شده است.")
        )

    return runCatching {
      context.startActivity(launchIntent)
      "برنامه «$label» باز شد."
    }
  }

  fun launchAppByQuery(
    query: String,
    installedApps: List<InstalledAppEntry>,
    customAliases: List<CustomAppAlias>,
  ): Result<String> {
    val normQuery = WakeWordMatcher.normalizePersian(query)
    if (normQuery.isEmpty()) {
      return Result.failure(IllegalArgumentException("نام برنامه مشخص نیست."))
    }

    // 1. Check user custom aliases first
    val customMatch =
      customAliases.firstOrNull {
        val normAlias = WakeWordMatcher.normalizePersian(it.aliasFa)
        normAlias == normQuery || normQuery.contains(normAlias) || normAlias.contains(normQuery)
      }
    if (customMatch != null) {
      return launchAppPackage(customMatch.packageName, customMatch.appLabel)
    }

    // 2. Check installed apps by exact/partial label or built-in Persian aliases
    val matchedApp =
      installedApps.firstOrNull { entry ->
        val normLabel = WakeWordMatcher.normalizePersian(entry.label)
        normLabel == normQuery ||
          normLabel.contains(normQuery) ||
          normQuery.contains(normLabel) ||
          entry.builtInAliases.any { alias ->
            val normAlias = WakeWordMatcher.normalizePersian(alias)
            normAlias == normQuery || normQuery.contains(normAlias)
          }
      }

    if (matchedApp != null) {
      return launchAppPackage(matchedApp.packageName, matchedApp.label)
    }

    return Result.failure(
      IllegalStateException("برنامه‌ای با نام یا مستعار «$query» روی گوشی پیدا نشد.")
    )
  }
}
