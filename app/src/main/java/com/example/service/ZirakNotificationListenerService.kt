package com.example.service

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.model.CapturedNotificationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ZirakNotificationStore {
  private val _notifications = MutableStateFlow<List<CapturedNotificationItem>>(emptyList())
  val notifications: StateFlow<List<CapturedNotificationItem>> = _notifications.asStateFlow()

  fun upsert(item: CapturedNotificationItem) {
    val current = _notifications.value.filterNot { it.key == item.key }
    _notifications.value = (listOf(item) + current).take(30)
  }

  fun removeByKey(key: String) {
    _notifications.value = _notifications.value.filterNot { it.key == key }
  }

  fun replaceAll(items: List<CapturedNotificationItem>) {
    _notifications.value = items.take(30)
  }

  fun clear() {
    _notifications.value = emptyList()
  }

  fun buildOfflineSummary(items: List<CapturedNotificationItem>): String {
    if (items.isEmpty()) {
      return "در حال حاضر هیچ اعلان جدیدی ثبت نشده است."
    }
    val grouped = items.groupBy { it.appName }
    val header = "مجموع ${items.size} اعلان از ${grouped.size} برنامه دریافت شده است:\n"
    val details =
      grouped.entries.joinToString("\n") { (app, list) ->
        val latest = list.first()
        val snippet =
          listOf(latest.title, latest.text).filter { it.isNotBlank() }.joinToString(" — ")
        "• $app (${list.size} مورد): ${snippet.take(90)}"
      }
    return header + details
  }
}

class ZirakNotificationListenerService : NotificationListenerService() {

  override fun onListenerConnected() {
    super.onListenerConnected()
    val active =
      runCatching {
          activeNotifications
            ?.mapNotNull { sbn -> toItem(sbn) }
            ?.sortedByDescending { it.timestampMs }
            .orEmpty()
        }
        .getOrDefault(emptyList())
    ZirakNotificationStore.replaceAll(active)
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    if (sbn == null) return
    val item = toItem(sbn) ?: return
    ZirakNotificationStore.upsert(item)
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification?) {
    if (sbn == null) return
    ZirakNotificationStore.removeByKey(sbn.key)
  }

  private fun toItem(sbn: StatusBarNotification): CapturedNotificationItem? {
    if (sbn.packageName == packageName) return null
    val flags = sbn.notification.flags
    val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
    if (isOngoing) return null

    val extras = sbn.notification.extras
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    val text =
      (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
          ?: extras.getCharSequence(Notification.EXTRA_TEXT))
        ?.toString()
        ?.trim()
        .orEmpty()

    if (title.isBlank() && text.isBlank()) return null

    val appName = resolveAppLabel(packageManager, sbn.packageName)
    return CapturedNotificationItem(
      key = sbn.key,
      packageName = sbn.packageName,
      appName = appName,
      title = title,
      text = text,
      timestampMs = sbn.postTime,
    )
  }

  private fun resolveAppLabel(pm: PackageManager, pkg: String): String {
    return runCatching {
        val info = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(info).toString()
      }
      .getOrDefault(pkg)
  }

  companion object {
    fun isAccessGranted(context: Context): Boolean {
      return NotificationManagerCompat.getEnabledListenerPackages(context)
        .contains(context.packageName)
    }
  }
}
