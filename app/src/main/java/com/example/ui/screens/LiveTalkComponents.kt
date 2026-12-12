package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ZirakSettingsData
import com.example.model.LiveConversationPhase
import com.example.model.WakeWordMode
import com.example.model.WakeWordServiceUiState
import com.example.ui.components.StageStatusPill
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LiveNeonStatusOrb(
  phase: LiveConversationPhase,
  rmsLevel: Float,
  animate: Boolean,
  primary: Color,
  secondary: Color,
  onOrbClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val phaseColor =
    when (phase) {
      LiveConversationPhase.IDLE -> primary
      LiveConversationPhase.LISTENING -> NeonCyan
      LiveConversationPhase.THINKING -> NeonPurple
      LiveConversationPhase.SPEAKING -> NeonGreen
      LiveConversationPhase.PAUSED -> secondary
    }

  val pulse =
    if (animate && (phase == LiveConversationPhase.LISTENING || phase == LiveConversationPhase.THINKING || phase == LiveConversationPhase.SPEAKING)) {
      val transition = rememberInfiniteTransition(label = "live_orb_pulse")
      val p by
        transition.animateFloat(
          initialValue = 0.72f,
          targetValue = 1.0f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "live_orb_scale",
        )
      p
    } else {
      0.75f
    }

  val glowAlpha =
    when (phase) {
      LiveConversationPhase.LISTENING -> (0.28f + rmsLevel * 0.42f) * pulse
      LiveConversationPhase.THINKING,
      LiveConversationPhase.SPEAKING -> 0.34f * pulse
      else -> 0.16f
    }

  val icon =
    when (phase) {
      LiveConversationPhase.IDLE -> Icons.Rounded.Mic
      LiveConversationPhase.LISTENING -> Icons.Rounded.GraphicEq
      LiveConversationPhase.THINKING -> Icons.Rounded.Psychology
      LiveConversationPhase.SPEAKING -> Icons.Rounded.RecordVoiceOver
      LiveConversationPhase.PAUSED -> Icons.Rounded.PlayArrow
    }

  Box(
    modifier =
      modifier
        .size(136.dp)
        .drawBehind {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    phaseColor.copy(alpha = glowAlpha),
                    secondary.copy(alpha = glowAlpha * 0.35f),
                    Color.Transparent,
                  )
              ),
            radius = size.minDimension * (0.50f + rmsLevel * 0.14f),
          )
          drawCircle(
            color = phaseColor.copy(alpha = if (phase == LiveConversationPhase.IDLE) 0.40f else 0.85f),
            radius = size.minDimension * 0.39f,
            style = Stroke(width = 2.dp.toPx()),
          )
        }
        .clip(CircleShape)
        .clickable(onClick = onOrbClick)
        .testTag("live_talk_main_orb"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(92.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(phaseColor, secondary))),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = phase.labelFa,
        tint = ZirakBgDeep,
        modifier = Modifier.size(40.dp),
      )
    }
  }
}

@Composable
fun LiveSessionControlsRow(
  phase: LiveConversationPhase,
  bargeInEnabled: Boolean,
  primary: Color,
  onStart: () -> Unit,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onStop: () -> Unit,
  onInterruptAndListen: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    when (phase) {
      LiveConversationPhase.IDLE -> {
        Button(
          onClick = onStart,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("live_start_btn"),
          colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = ZirakBgDeep),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("شروع مکالمه زنده")
        }
      }

      LiveConversationPhase.PAUSED -> {
        Button(
          onClick = onResume,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("live_resume_btn"),
          colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ZirakBgDeep),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("ادامه")
        }
        OutlinedButton(
          onClick = onStop,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("live_stop_btn"),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.Stop, contentDescription = null, tint = NeonError)
          Spacer(modifier = Modifier.width(4.dp))
          Text("پایان", color = NeonError)
        }
      }

      LiveConversationPhase.SPEAKING -> {
        Button(
          onClick = onInterruptAndListen,
          modifier =
            Modifier.weight(1f).minimumInteractiveComponentSize().testTag("live_interrupt_btn"),
          colors =
            ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ZirakBgDeep),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.Mic, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (bargeInEnabled) "قطع پاسخ و صحبت فوری" else "قطع و گوش‌دادن")
        }
        OutlinedButton(
          onClick = onPause,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("live_pause_btn"),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.Pause, contentDescription = "مکث")
        }
        OutlinedButton(
          onClick = onStop,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("live_stop_btn"),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.Stop, contentDescription = "پایان", tint = NeonError)
        }
      }

      LiveConversationPhase.LISTENING,
      LiveConversationPhase.THINKING -> {
        OutlinedButton(
          onClick = onPause,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("live_pause_btn"),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.Pause, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("مکث موقت")
        }
        OutlinedButton(
          onClick = onStop,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("live_stop_btn"),
          shape = RoundedCornerShape(16.dp),
        ) {
          Icon(Icons.Rounded.Stop, contentDescription = null, tint = NeonError)
          Spacer(modifier = Modifier.width(6.dp))
          Text("پایان مکالمه", color = NeonError)
        }
      }
    }
  }
}

@Composable
fun WakeWordControlCard(
  wakeState: WakeWordServiceUiState,
  selectedMode: WakeWordMode,
  isIgnoringBatteryOptimizations: Boolean,
  primary: Color,
  onToggleWakeWordService: (Boolean) -> Unit,
  onSelectWakeMode: (WakeWordMode) -> Unit,
  onOpenMiuiSettings: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = ZirakSurface.copy(alpha = 0.92f),
    border =
      BorderStroke(
        1.1.dp,
        if (wakeState.isServiceRunning) NeonGreen.copy(alpha = 0.6f) else NeonPurple.copy(alpha = 0.45f),
      ),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(NeonPurple.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Hearing, contentDescription = null, tint = NeonPurple)
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text("سرویس فرمان بیدارباش", style = MaterialTheme.typography.titleMedium)
            Text(
              text = wakeState.statusTextFa,
              style = MaterialTheme.typography.labelMedium,
              color = if (wakeState.isServiceRunning) NeonGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Switch(
          checked = wakeState.isServiceRunning,
          onCheckedChange = onToggleWakeWordService,
          modifier = Modifier.testTag("wake_word_service_switch"),
          colors = SwitchDefaults.colors(checkedThumbColor = ZirakBgDeep, checkedTrackColor = NeonGreen),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StageStatusPill(
          text = if (wakeState.isServiceRunning) "اعلان میکروفون فعال" else "سرویس متوقف",
          color = if (wakeState.isServiceRunning) NeonGreen else NeonPurple,
          isActive = wakeState.isServiceRunning,
        )
        if (wakeState.triggerCount > 0) {
          StageStatusPill(
            text = "${wakeState.triggerCount} بار بیدارشدن",
            color = primary,
            isActive = true,
          )
        }
      }

      if (wakeState.lastHeardSnippet.isNotBlank()) {
        Text(
          text = "آخرین عبارت شنیده‌شده: «${wakeState.lastHeardSnippet}»",
          style = MaterialTheme.typography.labelMedium,
          color = primary,
        )
      }

      if (wakeState.errorMessage != null) {
        Text(
          text = wakeState.errorMessage,
          style = MaterialTheme.typography.labelMedium,
          color = NeonError,
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Text("انتخاب عبارت بیدارباش:", style = MaterialTheme.typography.labelLarge)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WakeWordMode.entries.forEach { mode ->
          val selected = mode == selectedMode
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onSelectWakeMode(mode) }
                .testTag("wake_mode_${mode.key}"),
            shape = RoundedCornerShape(14.dp),
            color = if (selected) NeonPurple.copy(alpha = 0.16f) else ZirakSurfaceElevated,
            border =
              BorderStroke(
                width = if (selected) 1.3.dp else 0.8.dp,
                color = if (selected) NeonPurple else MaterialTheme.colorScheme.outline,
              ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(mode.labelFa, style = MaterialTheme.typography.labelLarge)
                Text(
                  mode.descFa,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = NeonPurple)
              }
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(
            Icons.Rounded.BatteryChargingFull,
            contentDescription = null,
            tint = if (isIgnoringBatteryOptimizations) NeonGreen else primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text =
              if (isIgnoringBatteryOptimizations) {
                "بهینه‌سازی باتری گوشی غیرفعال است (آماده MIUI 12)"
              } else {
                "برای پایداری در MIUI 12، محدودیت باتری و Autostart را آزاد کنید"
              },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        TextButton(
          onClick = onOpenMiuiSettings,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("open_miui_battery_settings"),
        ) {
          Text("تنظیمات MIUI")
        }
      }
    }
  }
}

@Composable
fun LiveTuningSettingsCard(
  settings: ZirakSettingsData,
  isHardwareBargeInActive: Boolean,
  primary: Color,
  onToggleBargeIn: (Boolean) -> Unit,
  onBargeInSensitivityChange: (Float) -> Unit,
  onSilenceTimeoutChange: (Int) -> Unit,
  onToggleAutoResumeAfterTts: (Boolean) -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = ZirakSurface.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, primary.copy(alpha = 0.30f)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Tune, contentDescription = null, tint = primary)
        Spacer(modifier = Modifier.width(8.dp))
        Text("تنظیمات چرخه مکالمه زنده", style = MaterialTheme.typography.titleMedium)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("قطع فوری پاسخ هنگام صحبت شما", style = MaterialTheme.typography.labelLarge)
          Text(
            text =
              if (isHardwareBargeInActive) "حسگر میکروفون حین پخش پاسخ فعال است"
              else "تشخیص صوتی هنگام پاسخ + دکمه قطع فوری",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = settings.bargeInEnabled,
          onCheckedChange = onToggleBargeIn,
          colors = SwitchDefaults.colors(checkedThumbColor = ZirakBgDeep, checkedTrackColor = primary),
        )
      }

      if (settings.bargeInEnabled) {
        Column {
          Text(
            text = "حساسیت قطع صحبت: ${(settings.bargeInSensitivity * 100).roundToInt()}٪",
            style = MaterialTheme.typography.labelMedium,
          )
          Slider(
            value = settings.bargeInSensitivity,
            onValueChange = onBargeInSensitivityChange,
            valueRange = 0.25f..0.90f,
            colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column {
        val secondsLabel = String.format(Locale.US, "%.1f", settings.liveSilenceTimeoutMs / 1000f)
        Text(
          text = "زمان مکث سکوت پیش از ارسال: $secondsLabel ثانیه",
          style = MaterialTheme.typography.labelMedium,
        )
        Slider(
          value = settings.liveSilenceTimeoutMs.toFloat(),
          onValueChange = { onSilenceTimeoutChange(it.roundToInt()) },
          valueRange = 1000f..3000f,
          steps = 3,
          colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("بازگشت خودکار به گوش‌دادن", style = MaterialTheme.typography.labelLarge)
          Text(
            "بعد از پایان خواندن پاسخ، میکروفون دوباره آماده شنیدن می‌شود",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = settings.autoResumeAfterTts,
          onCheckedChange = onToggleAutoResumeAfterTts,
          colors = SwitchDefaults.colors(checkedThumbColor = ZirakBgDeep, checkedTrackColor = primary),
        )
      }
    }
  }
}
