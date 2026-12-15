package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.CustomAppAlias
import com.example.model.InstalledAppEntry
import com.example.model.MediaAction
import com.example.model.PhoneCommandTab
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import com.example.ui.viewmodel.PhoneCommandsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhoneCommandsScreen(
  uiState: PhoneCommandsUiState,
  bottomBarPadding: Dp,
  onBackClick: () -> Unit,
  onRefreshDeviceStatus: () -> Unit,
  onSelectTab: (PhoneCommandTab) -> Unit,
  onCommandInputChange: (String) -> Unit,
  onStartVoiceCommand: () -> Unit,
  onStopVoiceCommand: () -> Unit,
  onMicPermissionDenied: () -> Unit = {},
  onClearSttError: () -> Unit = {},
  onExecuteCommand: (String) -> Unit,
  onUpdateSmsDraft: (String, String, String) -> Unit,
  onPickedContactUri: (Uri) -> Unit,
  onRequestSmsConfirmation: () -> Unit,
  onDismissSmsConfirmation: () -> Unit,
  onConfirmAndOpenSmsApp: () -> Unit,
  onUpdateAlarm: (Int, Int, String) -> Unit,
  onSetAlarm: () -> Unit,
  onOpenClock: () -> Unit,
  onMediaAction: (MediaAction) -> Unit,
  onAppSearchChange: (String) -> Unit,
  onLaunchApp: (InstalledAppEntry) -> Unit,
  onAddCustomAlias: (String, InstalledAppEntry) -> Unit,
  onRemoveCustomAlias: (CustomAppAlias) -> Unit,
  onClearBanner: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val primary = MaterialTheme.colorScheme.primary

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        onRefreshDeviceStatus()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val contactPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val uri = result.data?.data
      if (uri != null) {
        onPickedContactUri(uri)
      }
    }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) onStartVoiceCommand() else onMicPermissionDenied()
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
              text = stringResource(R.string.section_phone_cmd_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "پیامک، آلارم، موسیقی و اجرای برنامه‌ها (بدون VPN)",
              style = MaterialTheme.typography.labelSmall,
              color = primary,
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("phone_cmd_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          IconButton(
            onClick = onRefreshDeviceStatus,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "به‌روزرسانی وضعیت گوشی")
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
        // Quick Persian Command Bar (Voice + Text)
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("اجرای فرمان فارسی با متن یا صدا", style = MaterialTheme.typography.titleSmall)
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                IconButton(
                  onClick = {
                    if (uiState.sttState.isListening) {
                      onStopVoiceCommand()
                    } else if (
                      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) {
                      onStartVoiceCommand()
                    } else {
                      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                  },
                  modifier =
                    Modifier.size(48.dp)
                      .clip(CircleShape)
                      .background(if (uiState.sttState.isListening) NeonError else primary)
                      .testTag("phone_cmd_mic_btn"),
                ) {
                  Icon(
                    imageVector =
                      if (uiState.sttState.isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                    contentDescription = "فرمان صوتی گوشی",
                    tint = ZirakBgDeep,
                  )
                }

                OutlinedTextField(
                  value = uiState.commandInput,
                  onValueChange = onCommandInputChange,
                  placeholder = { Text("مثلاً: ساعت ۷:۳۰ صبح آلارم بذار") },
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).testTag("phone_cmd_text_input"),
                )

                IconButton(
                  onClick = { onExecuteCommand(uiState.commandInput) },
                  enabled = uiState.commandInput.isNotBlank(),
                  modifier =
                    Modifier.size(48.dp)
                      .clip(CircleShape)
                      .background(
                        if (uiState.commandInput.isNotBlank()) primary else ZirakSurfaceElevated
                      )
                      .testTag("phone_cmd_run_btn"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "اجرای فرمان",
                    tint = ZirakBgDeep,
                  )
                }
              }

              if (uiState.sttState.isListening) {
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(12.dp),
                  color = primary.copy(alpha = 0.12f),
                  border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
                ) {
                  Text(
                    text =
                      uiState.sttState.partialTranscript.ifBlank {
                        "در حال گوش دادن به فرمان فارسی..."
                      },
                    style = MaterialTheme.typography.labelMedium,
                    color = primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }

              uiState.sttState.errorMessage?.let { sttErr ->
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(12.dp),
                  color = NeonError.copy(alpha = 0.12f),
                  border = BorderStroke(1.dp, NeonError.copy(alpha = 0.45f)),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = sttErr,
                      style = MaterialTheme.typography.labelSmall,
                      color = NeonError,
                      modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClearSttError) { Text("بستن") }
                  }
                }
              }

              // Quick clickable command examples
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                listOf(
                  "ساعت ۷:۳۰ صبح آلارم بذار",
                  "آهنگ بعدی",
                  "دوربین رو باز کن",
                ).forEach { sample ->
                  Surface(
                    modifier =
                      Modifier.clip(RoundedCornerShape(12.dp))
                        .clickable {
                          onCommandInputChange(sample)
                          onExecuteCommand(sample)
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = primary.copy(alpha = 0.12f),
                    border = BorderStroke(0.8.dp, primary.copy(alpha = 0.35f)),
                  ) {
                    Text(
                      text = sample,
                      style = MaterialTheme.typography.labelSmall,
                      color = primary,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // Status / Error Banner
        if (uiState.statusBannerFa != null) {
          item {
            val bannerColor = if (uiState.isErrorBanner) NeonError else NeonGreen
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(14.dp),
              color = bannerColor.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.55f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = uiState.statusBannerFa,
                  style = MaterialTheme.typography.labelMedium,
                  modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClearBanner) { Text("بستن") }
              }
            }
          }
        }

        // Tabs Row
        item {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            PhoneCommandTab.entries.forEach { tab ->
              val selected = tab == uiState.activeTab
              Surface(
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectTab(tab) }
                    .testTag("phone_cmd_tab_${tab.name}"),
                shape = RoundedCornerShape(14.dp),
                color = if (selected) primary.copy(alpha = 0.18f) else ZirakSurface.copy(alpha = 0.85f),
                border =
                  BorderStroke(
                    width = if (selected) 1.3.dp else 0.8.dp,
                    color = if (selected) primary else MaterialTheme.colorScheme.outline,
                  ),
              ) {
                Text(
                  text = tab.labelFa,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
              }
            }
          }
        }

        // Active Tab Body
        item {
          when (uiState.activeTab) {
            PhoneCommandTab.SMS_COMMAND ->
              SmsComposerSection(
                draft = uiState.smsDraft,
                primary = primary,
                onDraftChange = onUpdateSmsDraft,
                onPickContact = {
                  val pickIntent =
                    Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                  runCatching { contactPickerLauncher.launch(pickIntent) }
                },
                onRequestConfirmation = onRequestSmsConfirmation,
              )

            PhoneCommandTab.ALARM_MEDIA ->
              AlarmAndMusicSection(
                hour = uiState.alarmHour,
                minute = uiState.alarmMinute,
                label = uiState.alarmLabel,
                isMusicPlaying = uiState.isMusicPlaying,
                primary = primary,
                onAlarmChange = onUpdateAlarm,
                onSetAlarm = onSetAlarm,
                onOpenClock = onOpenClock,
                onMediaAction = onMediaAction,
              )

            PhoneCommandTab.APPS ->
              AppsAndAliasesSection(
                apps = uiState.installedApps,
                searchQuery = uiState.appSearchQuery,
                customAliases = uiState.customAliases,
                primary = primary,
                onSearchChange = onAppSearchChange,
                onLaunchApp = onLaunchApp,
                onAddAlias = onAddCustomAlias,
                onRemoveAlias = onRemoveCustomAlias,
              )
          }
        }
      }
    }
  }

  val pendingSms = uiState.pendingSmsConfirmation
  if (pendingSms != null) {
    SmsMandatoryConfirmDialog(
      draft = pendingSms,
      primary = primary,
      onDismiss = onDismissSmsConfirmation,
      onConfirmAndOpenSmsApp = onConfirmAndOpenSmsApp,
    )
  }
}
