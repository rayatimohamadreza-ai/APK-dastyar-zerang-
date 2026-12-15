package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CustomAppAlias
import com.example.model.InstalledAppEntry
import com.example.model.MediaAction
import com.example.model.PhoneCommandParser
import com.example.model.SmsDraft
import com.example.ui.components.StageStatusPill
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import java.util.Locale

@Composable
fun SmsComposerSection(
  draft: SmsDraft,
  primary: Color,
  onDraftChange: (contactName: String, phoneNumber: String, message: String) -> Unit,
  onPickContact: () -> Unit,
  onRequestConfirmation: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = ZirakSurface.copy(alpha = 0.92f),
    border = BorderStroke(1.dp, primary.copy(alpha = 0.40f)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Sms, contentDescription = null, tint = primary)
        Spacer(modifier = Modifier.width(8.dp))
        Column {
          Text("آماده‌سازی پیامک با تأیید اجباری", style = MaterialTheme.typography.titleMedium)
          Text(
            "هیچ پیامکی بدون تأیید صریح شما ارسال نمی‌شود",
            style = MaterialTheme.typography.labelSmall,
            color = NeonGreen,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = draft.phoneNumber,
          onValueChange = { onDraftChange(draft.contactName, it, draft.message) },
          label = { Text("شماره گیرنده") },
          placeholder = { Text("مثلاً 09123456789") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).testTag("sms_phone_input"),
        )
        OutlinedButton(
          onClick = onPickContact,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("pick_contact_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.Contacts, contentDescription = null, tint = primary)
          Spacer(modifier = Modifier.width(4.dp))
          Text("مخاطبین")
        }
      }

      if (draft.contactName.isNotBlank()) {
        Text(
          text = "نام مخاطب: ${draft.contactName}",
          style = MaterialTheme.typography.labelMedium,
          color = primary,
        )
      }

      OutlinedTextField(
        value = draft.message,
        onValueChange = { onDraftChange(draft.contactName, draft.phoneNumber, it) },
        label = { Text("متن پیامک") },
        placeholder = { Text("متن پیام فارسی را بنویسید...") },
        minLines = 3,
        maxLines = 5,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("sms_body_input"),
      )

      Button(
        onClick = onRequestConfirmation,
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sms_review_button"),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = ZirakBgDeep),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("بررسی و تأیید ارسال پیامک")
      }
    }
  }
}

@Composable
fun AlarmAndMusicSection(
  hour: Int,
  minute: Int,
  label: String,
  isMusicPlaying: Boolean,
  primary: Color,
  onAlarmChange: (Int, Int, String) -> Unit,
  onSetAlarm: () -> Unit,
  onOpenClock: () -> Unit,
  onMediaAction: (MediaAction) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // Smart Alarm Card
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(22.dp),
      color = ZirakSurface.copy(alpha = 0.92f),
      border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = NeonPurple)
            Spacer(modifier = Modifier.width(8.dp))
            Text("تنظیم آلارم هوشمند", style = MaterialTheme.typography.titleMedium)
          }
          TextButton(onClick = onOpenClock) {
            Text("باز کردن ساعت")
          }
        }

        var hourText by remember(hour) { mutableStateOf(hour.toString()) }
        var minuteText by remember(minute) { mutableStateOf(minute.toString().padStart(2, '0')) }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = hourText,
            onValueChange = { raw ->
              val digitsOnly = PhoneCommandParser.normalizeDigits(raw).filter { it.isDigit() }.take(2)
              hourText = digitsOnly
              if (digitsOnly.isNotEmpty()) {
                val clamped = (digitsOnly.toIntOrNull() ?: 0).coerceIn(0, 23)
                if (clamped.toString() != digitsOnly && digitsOnly.length == 2) {
                  hourText = clamped.toString()
                }
                onAlarmChange(clamped, minute, label)
              }
            },
            label = { Text("ساعت (۰-۲۳)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("alarm_hour_input"),
          )
          OutlinedTextField(
            value = minuteText,
            onValueChange = { raw ->
              val digitsOnly = PhoneCommandParser.normalizeDigits(raw).filter { it.isDigit() }.take(2)
              minuteText = digitsOnly
              if (digitsOnly.isNotEmpty()) {
                val clamped = (digitsOnly.toIntOrNull() ?: 0).coerceIn(0, 59)
                if (digitsOnly.length == 2 && clamped != (digitsOnly.toIntOrNull() ?: 0)) {
                  minuteText = clamped.toString().padStart(2, '0')
                }
                onAlarmChange(hour, clamped, label)
              }
            },
            label = { Text("دقیقه (۰-۵۹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("alarm_minute_input"),
          )
        }

        OutlinedTextField(
          value = label,
          onValueChange = { onAlarmChange(hour, minute, it) },
          label = { Text("عنوان آلارم") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )

        Button(
          onClick = onSetAlarm,
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("set_alarm_button"),
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = ZirakBgDeep),
        ) {
          Icon(Icons.Rounded.Alarm, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("ثبت آلارم ساعت ${String.format(Locale.US, "%02d:%02d", hour, minute)}")
        }
      }
    }

    // Music Control Card
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(22.dp),
      color = ZirakSurface.copy(alpha = 0.92f),
      border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NeonCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Text("کنترل موسیقی گوشی", style = MaterialTheme.typography.titleMedium)
          }
          StageStatusPill(
            text = if (isMusicPlaying) "در حال پخش" else "آماده فرمان",
            color = if (isMusicPlaying) NeonGreen else primary,
            isActive = isMusicPlaying,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = { onMediaAction(MediaAction.PREVIOUS) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("media_prev_btn"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "آهنگ قبلی")
          }
          Button(
            onClick = { onMediaAction(MediaAction.PLAY_PAUSE) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("media_play_pause_btn"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = ZirakBgDeep),
          ) {
            Icon(
              if (isMusicPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = "پخش یا توقف",
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("پخش/توقف")
          }
          OutlinedButton(
            onClick = { onMediaAction(MediaAction.NEXT) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("media_next_btn"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "آهنگ بعدی")
          }
          OutlinedButton(
            onClick = { onMediaAction(MediaAction.STOP) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("media_stop_btn"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.Stop, contentDescription = "توقف کامل", tint = NeonError)
          }
        }

        OutlinedButton(
          onClick = { onMediaAction(MediaAction.OPEN_MUSIC_APP) },
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("باز کردن برنامه پخش موسیقی")
        }
      }
    }
  }
}

@Composable
fun AppsAndAliasesSection(
  apps: List<InstalledAppEntry>,
  searchQuery: String,
  customAliases: List<CustomAppAlias>,
  primary: Color,
  onSearchChange: (String) -> Unit,
  onLaunchApp: (InstalledAppEntry) -> Unit,
  onAddAlias: (aliasFa: String, app: InstalledAppEntry) -> Unit,
  onRemoveAlias: (CustomAppAlias) -> Unit,
) {
  var aliasTargetApp by remember { mutableStateOf<InstalledAppEntry?>(null) }

  val filteredApps =
    remember(apps, searchQuery) {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) apps.take(25)
      else
        apps.filter { entry ->
          entry.label.lowercase().contains(q) ||
            entry.packageName.lowercase().contains(q) ||
            entry.builtInAliases.any { it.contains(q, ignoreCase = true) }
        }
    }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    if (customAliases.isNotEmpty()) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ZirakSurface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.40f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("نام‌های مستعار شما", style = MaterialTheme.typography.titleMedium)
          customAliases.forEach { alias ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "«${alias.aliasFa}» ← ${alias.appLabel}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = { onRemoveAlias(alias) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف مستعار", tint = NeonError)
              }
            }
          }
        }
      }
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      label = { Text("جست‌وجوی برنامه یا نام مستعار (مثلاً واتساپ، دوربین)") },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      modifier = Modifier.fillMaxWidth().testTag("apps_search_input"),
    )

    if (filteredApps.isEmpty()) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ZirakSurface.copy(alpha = 0.85f),
      ) {
        Text(
          text = "برنامه‌ای با این نام یافت نشد.",
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.padding(16.dp),
        )
      }
    } else {
      filteredApps.forEach { entry ->
        Surface(
          modifier =
            Modifier.fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(16.dp))
              .clickable { onLaunchApp(entry) },
          shape = RoundedCornerShape(16.dp),
          color = ZirakSurface.copy(alpha = 0.90f),
          border = BorderStroke(0.8.dp, primary.copy(alpha = 0.25f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(primary.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Rounded.Apps, contentDescription = null, tint = primary)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = entry.label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (entry.builtInAliases.isNotEmpty()) {
                Text(
                  text = "مستعار: ${entry.builtInAliases.take(3).joinToString("، ")}",
                  style = MaterialTheme.typography.labelSmall,
                  color = primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(
              onClick = { aliasTargetApp = entry },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "افزودن نام مستعار", tint = NeonGreen)
            }
          }
        }
      }
    }
  }

  val target = aliasTargetApp
  if (target != null) {
    AddAliasDialog(
      app = target,
      onDismiss = { aliasTargetApp = null },
      onConfirm = { alias ->
        onAddAlias(alias, target)
        aliasTargetApp = null
      },
    )
  }
}

@Composable
fun SmsMandatoryConfirmDialog(
  draft: SmsDraft,
  primary: Color,
  onDismiss: () -> Unit,
  onConfirmAndOpenSmsApp: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurfaceElevated,
    title = { Text("تأیید اجباری ارسال پیامک", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "آیا مطمئن هستید که صفحه ارسال پیامک با مشخصات زیر باز شود؟",
          style = MaterialTheme.typography.bodyMedium,
        )
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = ZirakSurface,
          border = BorderStroke(1.dp, primary.copy(alpha = 0.4f)),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (draft.contactName.isNotBlank()) {
              Text("گیرنده: ${draft.contactName}", style = MaterialTheme.typography.labelLarge)
            }
            Text("شماره: ${draft.phoneNumber}", style = MaterialTheme.typography.labelLarge, color = primary)
            Text("متن: ${draft.message}", style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmAndOpenSmsApp,
        modifier = Modifier.testTag("confirm_sms_dialog_button"),
        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = ZirakBgDeep),
      ) {
        Text("تأیید و باز کردن پیامک")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("لغو") }
    },
  )
}

@Composable
private fun AddAliasDialog(
  app: InstalledAppEntry,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var aliasText by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurfaceElevated,
    title = { Text("نام مستعار برای ${app.label}") },
    text = {
      OutlinedTextField(
        value = aliasText,
        onValueChange = { aliasText = it },
        label = { Text("عبارت فارسی دلخواه (مثلاً چت)") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
      )
    },
    confirmButton = {
      Button(onClick = { onConfirm(aliasText) }, enabled = aliasText.isNotBlank()) {
        Text("ذخیره")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("انصراف") }
    },
  )
}
