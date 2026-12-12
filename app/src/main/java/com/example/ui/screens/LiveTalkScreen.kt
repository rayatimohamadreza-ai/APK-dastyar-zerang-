package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.LiveConversationPhase
import com.example.model.WakeWordMode
import com.example.service.ZirakWakeWordService
import com.example.ui.components.StageStatusPill
import com.example.ui.components.VoiceModelMenuTriggerButton
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.viewmodel.LiveTalkUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTalkScreen(
  uiState: LiveTalkUiState,
  bottomBarPadding: Dp,
  onBackClick: () -> Unit,
  onOpenVoiceModelMenu: () -> Unit,
  onOpenVoiceSettings: () -> Unit,
  onOpenApiSettings: () -> Unit,
  onStartLiveSession: () -> Unit,
  onPauseLiveSession: () -> Unit,
  onResumeLiveSession: () -> Unit,
  onStopLiveSession: () -> Unit,
  onInterruptAndListen: () -> Unit,
  onNewLiveConversation: () -> Unit,
  onSelectWakeMode: (WakeWordMode) -> Unit,
  onSetWakeWordPreference: (Boolean) -> Unit,
  onToggleBargeIn: (Boolean) -> Unit,
  onBargeInSensitivityChange: (Float) -> Unit,
  onSilenceTimeoutChange: (Int) -> Unit,
  onToggleAutoResumeAfterTts: (Boolean) -> Unit,
  onClearError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  var hasMicPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var pendingAction by remember { mutableStateOf<String?>(null) }
  var showPermissionWarning by remember { mutableStateOf(false) }

  val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
  var isIgnoringBattery by remember {
    mutableStateOf(powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true)
  }

  DisposableEffect(lifecycleOwner, context, powerManager) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasMicPermission =
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        isIgnoringBattery =
          powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val multiPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
      val micGranted =
        result[Manifest.permission.RECORD_AUDIO]
          ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED)
      hasMicPermission = micGranted
      if (micGranted) {
        showPermissionWarning = false
        when (pendingAction) {
          "live" -> onStartLiveSession()
          "wake" -> {
            onSetWakeWordPreference(true)
            ZirakWakeWordService.start(context)
          }
        }
      } else {
        showPermissionWarning = true
      }
      pendingAction = null
    }

  fun requestPermissionsFor(action: String) {
    val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
    if (
      action == "wake" &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      perms.add(Manifest.permission.POST_NOTIFICATIONS)
    }

    val allGranted =
      perms.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
      }

    if (allGranted) {
      when (action) {
        "live" -> onStartLiveSession()
        "wake" -> {
          onSetWakeWordPreference(true)
          ZirakWakeWordService.start(context)
        }
      }
    } else {
      pendingAction = action
      multiPermissionLauncher.launch(perms.toTypedArray())
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets =
      WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = stringResource(R.string.section_live_talk_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "${uiState.phase.labelFa} • ${uiState.activeModelLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("live_talk_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          VoiceModelMenuTriggerButton(
            selectedProfile = uiState.selectedVoiceProfile,
            accentColor = primary,
            onClick = onOpenVoiceModelMenu,
          )
          IconButton(
            onClick = onNewLiveConversation,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("new_live_chat_button"),
          ) {
            Icon(Icons.Rounded.AddComment, contentDescription = "مکالمه زنده جدید", tint = primary)
          }
          IconButton(
            onClick = onOpenVoiceSettings,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("live_voice_settings_button"),
          ) {
            Icon(Icons.Rounded.Tune, contentDescription = "تنظیمات صدای فارسی")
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
        modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomBarPadding + 28.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (!uiState.hasAnyProfile) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(20.dp),
              color = ZirakSurface.copy(alpha = 0.92f),
              border = BorderStroke(1.dp, primary.copy(alpha = 0.5f)),
            ) {
              Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Rounded.Key, contentDescription = null, tint = primary)
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("پروفایل API تنظیم نشده است", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  "برای پاسخ‌گویی در مکالمه زنده، ابتدا یک کلید API در تنظیمات ثبت کنید.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                  onClick = onOpenApiSettings,
                  colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = ZirakBgDeep),
                ) {
                  Text("تنظیمات API")
                }
              }
            }
          }
        }

        if (showPermissionWarning && !hasMicPermission) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = NeonError.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, NeonError.copy(alpha = 0.5f)),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  "مکالمه زنده و فرمان بیدارباش بدون مجوز میکروفون کار نمی‌کنند.",
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.weight(1f),
                )
                TextButton(
                  onClick = {
                    val intent =
                      Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                      )
                    runCatching { context.startActivity(intent) }
                  }
                ) {
                  Text("مجوزها")
                }
              }
            }
          }
        }

        if (uiState.errorMessage != null) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(14.dp),
              color = NeonError.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, NeonError.copy(alpha = 0.5f)),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  uiState.errorMessage,
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClearError) { Text("بستن") }
              }
            }
          }
        }

        // Main Neon Live Conversation Card
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, primary.copy(alpha = 0.45f)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StageStatusPill(
                  text = uiState.phase.labelFa,
                  color =
                    when (uiState.phase) {
                      LiveConversationPhase.SPEAKING -> NeonGreen
                      LiveConversationPhase.THINKING -> NeonPurple
                      LiveConversationPhase.LISTENING -> primary
                      else -> secondary
                    },
                  isActive = uiState.phase != LiveConversationPhase.IDLE,
                )
                if (uiState.bargeInCount > 0) {
                  StageStatusPill(
                    text = "${uiState.bargeInCount} قطع فوری",
                    color = primary,
                    isActive = true,
                  )
                }
              }

              LiveNeonStatusOrb(
                phase = uiState.phase,
                rmsLevel = uiState.sttState.rmsLevel,
                animate = uiState.settings.lightAnimationsEnabled,
                primary = primary,
                secondary = secondary,
                onOrbClick = {
                  when (uiState.phase) {
                    LiveConversationPhase.IDLE -> requestPermissionsFor("live")
                    LiveConversationPhase.PAUSED -> onResumeLiveSession()
                    LiveConversationPhase.SPEAKING -> onInterruptAndListen()
                    LiveConversationPhase.LISTENING,
                    LiveConversationPhase.THINKING -> onPauseLiveSession()
                  }
                },
              )

              Text(
                text = uiState.statusHintFa,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              AnimatedVisibility(visible = uiState.liveTranscriptPreview.isNotBlank()) {
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(14.dp),
                  color = primary.copy(alpha = 0.12f),
                  border = BorderStroke(0.8.dp, primary.copy(alpha = 0.35f)),
                ) {
                  Text(
                    text = "متن شما: ${uiState.liveTranscriptPreview}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = primary,
                    modifier = Modifier.padding(12.dp),
                  )
                }
              }

              LiveSessionControlsRow(
                phase = uiState.phase,
                bargeInEnabled = uiState.settings.bargeInEnabled,
                primary = primary,
                onStart = { requestPermissionsFor("live") },
                onPause = onPauseLiveSession,
                onResume = onResumeLiveSession,
                onStop = onStopLiveSession,
                onInterruptAndListen = onInterruptAndListen,
              )
            }
          }
        }

        // Wake Word Foreground Service Card
        item {
          WakeWordControlCard(
            wakeState = uiState.wakeWordServiceState,
            selectedMode = uiState.settings.wakeWordMode,
            isIgnoringBatteryOptimizations = isIgnoringBattery,
            primary = primary,
            onToggleWakeWordService = { enabled ->
              if (enabled) {
                requestPermissionsFor("wake")
              } else {
                onSetWakeWordPreference(false)
                ZirakWakeWordService.stop(context)
              }
            },
            onSelectWakeMode = onSelectWakeMode,
            onOpenMiuiSettings = {
              val intent =
                Intent(
                  Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                  Uri.fromParts("package", context.packageName, null),
                )
              runCatching { context.startActivity(intent) }
            },
          )
        }

        // Live Loop & Barge-in Settings
        item {
          LiveTuningSettingsCard(
            settings = uiState.settings,
            isHardwareBargeInActive = uiState.isBargeInHardwareActive,
            primary = primary,
            onToggleBargeIn = onToggleBargeIn,
            onBargeInSensitivityChange = onBargeInSensitivityChange,
            onSilenceTimeoutChange = onSilenceTimeoutChange,
            onToggleAutoResumeAfterTts = onToggleAutoResumeAfterTts,
          )
        }

        // Live conversation turns log
        if (uiState.messages.isNotEmpty()) {
          item {
            Text(
              text = "گفت‌وگوهای این نشست زنده",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp),
            )
          }

          items(uiState.messages, key = { it.id }) { msg ->
            val isUser = msg.role == "USER"
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color =
                when {
                  msg.isError -> NeonError.copy(alpha = 0.14f)
                  isUser -> primary.copy(alpha = 0.14f)
                  else -> ZirakSurface.copy(alpha = 0.90f)
                },
              border =
                BorderStroke(
                  0.8.dp,
                  if (isUser) primary.copy(alpha = 0.40f) else MaterialTheme.colorScheme.outline,
                ),
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text(
                  text = if (isUser) "شما" else "دستیار زرنگ (${msg.modelUsed})",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (isUser) primary else NeonGreen,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = msg.content, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
        }
      }
    }
  }
}
