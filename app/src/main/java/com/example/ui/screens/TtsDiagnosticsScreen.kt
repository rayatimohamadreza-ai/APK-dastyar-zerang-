package com.example.ui.screens

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.DeviceTtsEnvironmentHelper
import com.example.audio.TtsDiagnosticsRecorder
import com.example.data.ZirakSettingsData
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsDiagnosticCategory
import com.example.model.TtsDiagnosticEvent
import com.example.model.TtsDiagnostics
import com.example.model.TtsPlaybackStatus
import com.example.model.TtsRuntimeTelemetry
import com.example.model.TtsSelfTestReport
import com.example.model.VoiceProfile
import com.example.service.TtsServiceUiState
import com.example.ui.components.StageStatusPill
import com.example.ui.components.openSystemTtsSettings
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TtsDiagnosticsScreen(
  settings: ZirakSettingsData,
  diagnostics: TtsDiagnostics,
  telemetry: TtsRuntimeTelemetry,
  serviceState: TtsServiceUiState,
  playbackStatus: TtsPlaybackStatus,
  selfTestReport: TtsSelfTestReport,
  diagnosticEvents: List<TtsDiagnosticEvent>,
  onBackClick: () -> Unit,
  onRecheckLocale: () -> Unit,
  onRunSelfTest: () -> Unit,
  onSpeakWithSpeaker: (VoiceProfile) -> Unit,
  onPausePlayback: () -> Unit,
  onResumePlayback: () -> Unit,
  onStopPlayback: () -> Unit,
  onSimulateFocusCycle: () -> Unit,
  onClearLog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val primary = MaterialTheme.colorScheme.primary
  var envRefreshTrigger by remember { mutableStateOf(0) }
  val deviceEnv =
    remember(diagnostics.installedEngines, envRefreshTrigger) {
      DeviceTtsEnvironmentHelper.inspect(context, diagnostics.installedEngines)
    }

  val testSpeakers =
    remember {
      listOf(
        PersianVoiceProfiles.findById("female_calm_natural"),
        PersianVoiceProfiles.findById("male_warm_friendly"),
        PersianVoiceProfiles.findById("female_energetic"),
        PersianVoiceProfiles.findById("male_formal_clear"),
      )
    }

  LaunchedEffect(Unit) { onRecheckLocale() }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.tts_diagnostics_title),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("tts_diag_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          IconButton(
            onClick = {
              envRefreshTrigger++
              onRecheckLocale()
            },
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("tts_diag_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "بررسی مجدد وضعیت سرویس و زبان فارسی",
              tint = primary,
            )
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // 1. Automated Verification Suite
        item {
          SelfTestCard(
            selfTestReport = selfTestReport,
            primary = primary,
            onRunSelfTest = onRunSelfTest,
            onStopPlayback = onStopPlayback,
          )
        }

        // 2. Persian Locale & TTS Engine Inspector
        item {
          PersianLocaleCard(
            diagnostics = diagnostics,
            telemetry = telemetry,
            primary = primary,
            onRecheckLocale = onRecheckLocale,
            onInstallPersianData = {
              val intent =
                Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                  addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
              runCatching { context.startActivity(intent) }
                .onFailure { openSystemTtsSettings(context) }
            },
            onOpenSystemTts = { openSystemTtsSettings(context) },
          )
        }

        // 3. Foreground Service & AudioFocus Speaker-Switching Lab
        item {
          ForegroundAndAudioFocusCard(
            settings = settings,
            telemetry = telemetry,
            serviceState = serviceState,
            playbackStatus = playbackStatus,
            testSpeakers = testSpeakers,
            primary = primary,
            onSpeakWithSpeaker = onSpeakWithSpeaker,
            onPausePlayback = onPausePlayback,
            onResumePlayback = onResumePlayback,
            onStopPlayback = onStopPlayback,
            onSimulateFocusCycle = onSimulateFocusCycle,
          )
        }

        // 4. Redmi Note 8 & MIUI 12 Environment Compatibility
        item {
          RedmiMiuiCompatibilityCard(
            deviceEnv = deviceEnv,
            primary = primary,
            onOpenBatterySettings = {
              DeviceTtsEnvironmentHelper.openBatteryOptimizationSettings(context)
            },
            onOpenNotificationSettings = {
              DeviceTtsEnvironmentHelper.openAppNotificationSettings(context)
            },
          )
        }

        // 5. Event Log Header
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "گزارش زنده رویدادهای سرویس و فوکوس (${diagnosticEvents.size})",
              style = MaterialTheme.typography.titleMedium,
              color = primary,
            )
            if (diagnosticEvents.isNotEmpty()) {
              TextButton(
                onClick = onClearLog,
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("tts_diag_clear_log_button"),
              ) {
                Icon(
                  Icons.Rounded.DeleteSweep,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("پاک‌کردن لاگ")
              }
            }
          }
        }

        if (diagnosticEvents.isEmpty()) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = ZirakSurface.copy(alpha = 0.85f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Text(
                text =
                  "هنوز رویدادی ثبت نشده است. با دکمه «اجرای تست خودکار» یا انتخاب یکی از گویندگان، چرخه کامل سرویس پیش‌زمینه و AudioFocus را ثبت کنید.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(diagnosticEvents, key = { it.id }) { event ->
            DiagnosticEventRow(event = event, primary = primary)
          }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
      }
    }
  }
}

@Composable
private fun SelfTestCard(
  selfTestReport: TtsSelfTestReport,
  primary: Color,
  onRunSelfTest: () -> Unit,
  onStopPlayback: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("tts_diag_selftest_card"),
    shape = RoundedCornerShape(20.dp),
    color = ZirakSurface.copy(alpha = 0.94f),
    border = BorderStroke(1.2.dp, primary.copy(alpha = 0.50f)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("تست خودکار TTS فارسی و فوکوس صدا", style = MaterialTheme.typography.titleMedium)
        }
        StageStatusPill(
          text = selfTestReport.phase.labelFa,
          color = if (selfTestReport.isRunning) NeonAmber else NeonGreen,
          isActive = selfTestReport.isRunning,
        )
      }

      if (selfTestReport.isRunning) {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth(),
          color = primary,
          trackColor = primary.copy(alpha = 0.18f),
        )
      }

      DiagnosticCheckRow(
        label = "۱. آماده‌سازی موتور با زبان فارسی (fa-IR / fa)",
        passed = selfTestReport.persianLocalePassed,
        primary = primary,
      )
      DiagnosticCheckRow(
        label = "۲. اتصال Bound Service به ZirakTtsService",
        passed = selfTestReport.serviceBoundPassed,
        primary = primary,
      )
      DiagnosticCheckRow(
        label = "۳. اجرای سرویس پیش‌زمینه (mediaPlayback)",
        passed = selfTestReport.foregroundPromotedPassed,
        primary = primary,
      )
      DiagnosticCheckRow(
        label = "۴. حفظ فوکوس صدا هنگام تغییر گوینده (بهاره ← آرش)",
        passed = selfTestReport.speakerSwitchFocusPassed,
        primary = primary,
      )
      DiagnosticCheckRow(
        label = "۵. مکث و ادامه خودکار در وقفه AudioFocus",
        passed = selfTestReport.transientFocusRecoveryPassed,
        primary = primary,
      )

      Text(
        text = selfTestReport.summaryFa,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onRunSelfTest,
          enabled = !selfTestReport.isRunning,
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("run_tts_selftest_button"),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = ZirakBgDeep),
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text(if (selfTestReport.isRunning) "در حال اجرا..." else "اجرای تست خودکار کامل")
        }
        if (selfTestReport.isRunning) {
          OutlinedButton(
            onClick = onStopPlayback,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("stop_tts_selftest_button"),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.Stop, contentDescription = "توقف تست", tint = NeonError)
            Spacer(modifier = Modifier.width(4.dp))
            Text("توقف", color = NeonError)
          }
        }
      }
    }
  }
}

@Composable
private fun PersianLocaleCard(
  diagnostics: TtsDiagnostics,
  telemetry: TtsRuntimeTelemetry,
  primary: Color,
  onRecheckLocale: () -> Unit,
  onInstallPersianData: () -> Unit,
  onOpenSystemTts: () -> Unit,
) {
  val localeColor = if (diagnostics.isPersianSupported) NeonGreen else NeonAmber
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("tts_diag_locale_card"),
    shape = RoundedCornerShape(20.dp),
    color = ZirakSurface.copy(alpha = 0.92f),
    border = BorderStroke(1.dp, localeColor.copy(alpha = 0.45f)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = localeColor)
          Spacer(modifier = Modifier.width(8.dp))
          Text("بررسی Locale فارسی و موتور TTS", style = MaterialTheme.typography.titleMedium)
        }
        StageStatusPill(
          text = if (diagnostics.isPersianSupported) "fa پشتیبانی می‌شود" else "نیاز به داده / لایه داخلی",
          color = localeColor,
          isActive = diagnostics.isPersianSupported,
        )
      }

      TelemetryKeyValue(
        label = "وضعیت راه‌اندازی (OnInit)",
        value = TtsDiagnosticsRecorder.describeTtsInitStatus(telemetry.ttsInitStatusCode),
        valueColor = primary,
      )
      TelemetryKeyValue(
        label = "بررسی fa-IR",
        value = TtsDiagnosticsRecorder.describeLanguageAvailability(telemetry.faIrAvailabilityCode),
        valueColor =
          if (TtsDiagnosticsRecorder.isLanguageCodeSupported(telemetry.faIrAvailabilityCode)) {
            NeonGreen
          } else {
            NeonAmber
          },
      )
      TelemetryKeyValue(
        label = "بررسی fa عمومی",
        value =
          TtsDiagnosticsRecorder.describeLanguageAvailability(telemetry.faGenericAvailabilityCode),
        valueColor =
          if (TtsDiagnosticsRecorder.isLanguageCodeSupported(telemetry.faGenericAvailabilityCode)) {
            NeonGreen
          } else {
            NeonAmber
          },
      )
      TelemetryKeyValue(
        label = "Locale و صدای فعال سیستم",
        value =
          "${telemetry.resolvedLocaleTag.ifBlank { "نامشخص" }} • ${telemetry.activeSystemVoiceName.ifBlank { "پیش‌فرض" }}",
        valueColor = MaterialTheme.colorScheme.onSurface,
      )
      TelemetryKeyValue(
        label = "موتور و تعداد صداهای فارسی",
        value =
          "${diagnostics.activeEngineLabel.ifBlank { "پیش‌فرض سیستم" }} (${diagnostics.persianVoicesCount} صدا)",
        valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onRecheckLocale,
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("tts_diag_recheck_locale_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("بازبینی Locale")
        }
        OutlinedButton(
          onClick = onInstallPersianData,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("نصب بسته فارسی")
        }
        IconButton(
          onClick = onOpenSystemTts,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات TTS سیستم", tint = primary)
        }
      }
    }
  }
}

@Composable
private fun ForegroundAndAudioFocusCard(
  settings: ZirakSettingsData,
  telemetry: TtsRuntimeTelemetry,
  serviceState: TtsServiceUiState,
  playbackStatus: TtsPlaybackStatus,
  testSpeakers: List<VoiceProfile>,
  primary: Color,
  onSpeakWithSpeaker: (VoiceProfile) -> Unit,
  onPausePlayback: () -> Unit,
  onResumePlayback: () -> Unit,
  onStopPlayback: () -> Unit,
  onSimulateFocusCycle: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("tts_diag_audiofocus_card"),
    shape = RoundedCornerShape(20.dp),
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
          Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = NeonPurple)
          Spacer(modifier = Modifier.width(8.dp))
          Text("سرویس پیش‌زمینه و تست فوکوس صدا", style = MaterialTheme.typography.titleMedium)
        }
        StageStatusPill(
          text = playbackStatus.name,
          color = if (playbackStatus == TtsPlaybackStatus.IDLE) primary else NeonGreen,
          isActive = playbackStatus != TtsPlaybackStatus.IDLE,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        StageStatusPill(
          text = if (serviceState.isBound) "Bound: متصل" else "Bound: قطع",
          color = if (serviceState.isBound) NeonGreen else NeonError,
          isActive = serviceState.isBound,
        )
        StageStatusPill(
          text = if (serviceState.isForegroundRunning) "Foreground: فعال" else "Foreground: آماده",
          color = if (serviceState.isForegroundRunning) NeonGreen else primary,
          isActive = serviceState.isForegroundRunning,
        )
        StageStatusPill(
          text = if (telemetry.hasAudioFocus) "AudioFocus: در اختیار" else "AudioFocus: آزاد",
          color = if (telemetry.hasAudioFocus) NeonGreen else NeonAmber,
          isActive = telemetry.hasAudioFocus,
        )
      }

      TelemetryKeyValue(
        label = "گوینده فعلی / قبلی",
        value =
          "${telemetry.currentSpeakerNameFa.ifBlank { settings.selectedVoiceProfileId }} (قبلی: ${telemetry.previousSpeakerNameFa.ifBlank { "—" }})",
        valueColor = MaterialTheme.colorScheme.onSurface,
      )
      TelemetryKeyValue(
        label = "آخرین وضعیت AudioFocus",
        value = telemetry.lastAudioFocusResultLabel,
        valueColor = if (telemetry.hasAudioFocus) NeonGreen else primary,
      )
      TelemetryKeyValue(
        label = "آخرین رویداد تغییر فوکوس",
        value = telemetry.lastAudioFocusChangeLabel,
        valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      TelemetryKeyValue(
        label = "شمارنده فوکوس (دریافت / آزاد / وقفه / بازیابی)",
        value =
          "${telemetry.audioFocusGrantCount} / ${telemetry.audioFocusAbandonCount} / ${telemetry.audioFocusTransientLossCount} / ${telemetry.audioFocusGainRecoveryCount}",
        valueColor = primary,
      )
      TelemetryKeyValue(
        label = "تغییر گوینده (کل / با حفظ فوکوس)",
        value =
          "${telemetry.speakerSwitchCount} تغییر • ${telemetry.speakerSwitchFocusPreservedCount} حفظ بدون قطعی",
        valueColor = NeonGreen,
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "جابه‌جایی سریع بین گویندگان (روی یکی بزنید و حین پخش، دیگری را انتخاب کنید):",
          style = MaterialTheme.typography.labelMedium,
          color = primary,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        testSpeakers.forEach { profile ->
          val isCurrent =
            telemetry.currentSpeakerId == profile.id && playbackStatus != TtsPlaybackStatus.IDLE
          FilterChip(
            selected = isCurrent,
            onClick = { onSpeakWithSpeaker(profile) },
            modifier = Modifier.testTag("diag_switch_speaker_${profile.id}"),
            label = { Text("${profile.speakerNameFa} (${profile.gender.labelFa})") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = NeonGreen.copy(alpha = 0.22f),
                selectedLabelColor = NeonGreen,
              ),
          )
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick =
            if (playbackStatus == TtsPlaybackStatus.PAUSED) onResumePlayback else onPausePlayback,
          enabled =
            playbackStatus == TtsPlaybackStatus.SPEAKING ||
              playbackStatus == TtsPlaybackStatus.PAUSED,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector =
              if (playbackStatus == TtsPlaybackStatus.PAUSED) Icons.Rounded.PlayArrow
              else Icons.Rounded.Pause,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (playbackStatus == TtsPlaybackStatus.PAUSED) "ادامه" else "مکث")
        }

        OutlinedButton(
          onClick = onStopPlayback,
          enabled = playbackStatus != TtsPlaybackStatus.IDLE,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.Stop, contentDescription = null, tint = NeonError, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("توقف", color = NeonError)
        }
      }

      OutlinedButton(
        onClick = onSimulateFocusCycle,
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("simulate_audiofocus_cycle_button"),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NeonAmber.copy(alpha = 0.65f)),
      ) {
        Text("شبیه‌سازی وقفه فوکوس صدا (تماس/اعلان) و بازگشت خودکار", color = NeonAmber)
      }
    }
  }
}

@Composable
private fun RedmiMiuiCompatibilityCard(
  deviceEnv: com.example.audio.DeviceTtsEnvironmentInfo,
  primary: Color,
  onOpenBatterySettings: () -> Unit,
  onOpenNotificationSettings: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().testTag("tts_diag_miui_card"),
    shape = RoundedCornerShape(20.dp),
    color = ZirakSurface.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = primary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("بررسی سازگاری Redmi Note 8 و MIUI 12", style = MaterialTheme.typography.titleMedium)
        }
        if (deviceEnv.isRedmiNote8 || deviceEnv.isXiaomiOrMiui) {
          StageStatusPill(
            text =
              when {
                deviceEnv.isRedmiNote8 -> "Redmi Note 8"
                deviceEnv.miuiVersionName.isNotBlank() -> "MIUI ${deviceEnv.miuiVersionName}"
                else -> "Xiaomi"
              },
            color = NeonGreen,
            isActive = true,
          )
        }
      }

      TelemetryKeyValue(
        label = "دستگاه شناسایی‌شده",
        value = "${deviceEnv.manufacturer} ${deviceEnv.model} (${deviceEnv.deviceCodename})",
        valueColor = MaterialTheme.colorScheme.onSurface,
      )
      TelemetryKeyValue(
        label = "اندروید / رابط MIUI",
        value =
          "Android ${deviceEnv.androidRelease} (SDK ${deviceEnv.sdkInt})" +
            if (deviceEnv.miuiVersionName.isNotBlank()) " • MIUI ${deviceEnv.miuiVersionName}"
            else "",
        valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      DiagnosticStatusActionRow(
        icon = Icons.Rounded.BatteryChargingFull,
        title = "معافیت بهینه‌سازی باتری (MIUI Battery Saver)",
        ok = deviceEnv.isIgnoringBatteryOptimizations,
        okLabel = "بهینه‌سازی غیرفعال (پایدار)",
        warnLabel = "محدودشده (توصیه: بدون محدودیت)",
        actionLabel = "تنظیم باتری",
        onAction = onOpenBatterySettings,
      )

      DiagnosticStatusActionRow(
        icon = Icons.Rounded.NotificationsActive,
        title = "اعلان سرویس پیش‌زمینه پخش صدا",
        ok = deviceEnv.areNotificationsEnabled,
        okLabel = "اعلان مجاز است",
        warnLabel = "اعلان بسته است",
        actionLabel = "تنظیم اعلان",
        onAction = onOpenNotificationSettings,
      )

      TelemetryKeyValue(
        label = "موتور Google TTS (توصیه‌شده برای فارسی)",
        value =
          if (deviceEnv.hasGoogleTtsEngine) "نصب‌شده (com.google.android.tts)"
          else "نصب نیست • صدای ابری و داخلی دستیار زرنگ فعال است",
        valueColor = if (deviceEnv.hasGoogleTtsEngine) NeonGreen else NeonAmber,
      )
    }
  }
}

@Composable
private fun DiagnosticStatusActionRow(
  icon: ImageVector,
  title: String,
  ok: Boolean,
  okLabel: String,
  warnLabel: String,
  actionLabel: String,
  onAction: () -> Unit,
) {
  val color = if (ok) NeonGreen else NeonAmber
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Text(
          text = if (ok) okLabel else warnLabel,
          style = MaterialTheme.typography.labelSmall,
          color = color,
        )
      }
    }
    TextButton(
      onClick = onAction,
      modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
      Text(actionLabel)
    }
  }
}

@Composable
private fun DiagnosticCheckRow(
  label: String,
  passed: Boolean?,
  primary: Color,
) {
  val (icon, tint, statusText) =
    when (passed) {
      true -> Triple(Icons.Rounded.CheckCircle, NeonGreen, "تأیید شد")
      false -> Triple(Icons.Rounded.WarningAmber, NeonError, "نیاز به بررسی")
      null -> Triple(Icons.Rounded.RadioButtonUnchecked, primary.copy(alpha = 0.65f), "در انتظار")
    }
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(8.dp))
      Text(label, style = MaterialTheme.typography.bodyMedium)
    }
    Text(statusText, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
private fun TelemetryKeyValue(
  label: String,
  value: String,
  valueColor: Color,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.45f),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      color = valueColor,
      fontWeight = FontWeight.Medium,
      modifier = Modifier.weight(0.55f),
    )
  }
}

@Composable
private fun DiagnosticEventRow(
  event: TtsDiagnosticEvent,
  primary: Color,
) {
  val categoryColor =
    when (event.category) {
      TtsDiagnosticCategory.LOCALE_INIT -> if (event.isSuccess) NeonGreen else NeonAmber
      TtsDiagnosticCategory.FOREGROUND_SERVICE -> primary
      TtsDiagnosticCategory.AUDIO_FOCUS -> if (event.isSuccess) NeonPurple else NeonError
      TtsDiagnosticCategory.SPEAKER_SWITCH -> NeonGreen
      TtsDiagnosticCategory.PLAYBACK -> primary
    }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = ZirakSurface.copy(alpha = 0.86f),
    border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.28f)),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.background(categoryColor.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
              .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
          Text(
            text = event.category.labelFa,
            style = MaterialTheme.typography.labelSmall,
            color = categoryColor,
          )
        }
        Text(
          text = event.timestampFormatted,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = event.titleFa,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = event.detailFa,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
