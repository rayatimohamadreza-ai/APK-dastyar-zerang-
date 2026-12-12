package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.TtsPlaybackStatus
import com.example.ui.components.NeonMorphingVisualizer
import com.example.ui.components.NeonVisualizerStyle
import com.example.ui.components.StageStatusPill
import com.example.ui.components.VisualizerVoiceState
import com.example.ui.components.VoiceModelMenuTriggerButton
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import com.example.ui.viewmodel.VoiceChatUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceVisualizerScreen(
  uiState: VoiceChatUiState,
  bottomBarPadding: Dp,
  onBackClick: () -> Unit,
  onOpenClassicVoiceChat: () -> Unit,
  onOpenLiveTalk: () -> Unit,
  onOpenVoiceModelMenu: () -> Unit,
  onOpenVoiceSettings: () -> Unit,
  onOpenApiSettings: () -> Unit,
  onStartRecording: () -> Unit,
  onStopRecording: () -> Unit,
  onUpdateTranscript: (String) -> Unit,
  onSendTranscript: (String) -> Unit,
  onStopGenerating: () -> Unit,
  onSpeakText: (String) -> Unit,
  onPausePlayback: () -> Unit,
  onResumePlayback: () -> Unit,
  onStopPlayback: () -> Unit,
  onNewVoiceChat: () -> Unit,
  onClearSttError: () -> Unit,
  onClearTtsFeedback: () -> Unit,
  onRefreshStt: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  var selectedStyle by remember { mutableStateOf(NeonVisualizerStyle.WAVE_BLOB) }
  var hasMicPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var showPermissionRationale by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasMicPermission =
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        onRefreshStt()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasMicPermission = granted
      if (granted) {
        showPermissionRationale = false
        onStartRecording()
      } else {
        showPermissionRationale = true
      }
    }

  val voiceState =
    when {
      uiState.sttState.isListening -> VisualizerVoiceState.LISTENING
      uiState.isGeneratingReply || uiState.playbackStatus == TtsPlaybackStatus.LOADING ->
        VisualizerVoiceState.THINKING
      uiState.playbackStatus == TtsPlaybackStatus.SPEAKING -> VisualizerVoiceState.SPEAKING
      else -> VisualizerVoiceState.IDLE
    }

  val latestUserMsg = uiState.messages.lastOrNull { it.role == "USER" }
  val latestAssistantMsg = uiState.messages.lastOrNull { it.role != "USER" }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets =
      WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    topBar = {
      TopAppBar(
        title = {
          Column(
            modifier =
              Modifier.clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenVoiceModelMenu)
                .padding(vertical = 2.dp, horizontal = 4.dp)
          ) {
            Text(
              text = "نمای صوتی نئونی",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text =
                "${uiState.selectedVoiceProfile.speakerNameFa} (${uiState.selectedVoiceProfile.gender.labelFa}) • ${uiState.activeModelLabel}",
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
            modifier = Modifier.minimumInteractiveComponentSize().testTag("visualizer_back_button"),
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
            onClick = onOpenClassicVoiceChat,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("open_classic_voice_chat"),
          ) {
            Icon(Icons.Rounded.Forum, contentDescription = "نمای حبابی گفتگو", tint = primary)
          }
          IconButton(
            onClick = onNewVoiceChat,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("visualizer_new_chat"),
          ) {
            Icon(Icons.Rounded.AddComment, contentDescription = "مکالمه جدید")
          }
          IconButton(
            onClick = onOpenVoiceSettings,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("visualizer_voice_settings"),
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
      modifier = Modifier.fillMaxSize().padding(innerPadding).imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 640.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
              start = 16.dp,
              end = 16.dp,
              top = 6.dp,
              bottom = bottomBarPadding + 24.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Visualizer Morph Style Selector
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          NeonVisualizerStyle.entries.forEach { style ->
            val selected = style == selectedStyle
            Surface(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { selectedStyle = style }
                  .testTag("visualizer_style_${style.key}"),
              shape = RoundedCornerShape(14.dp),
              color = if (selected) primary.copy(alpha = 0.18f) else ZirakSurface.copy(alpha = 0.85f),
              border =
                BorderStroke(
                  width = if (selected) 1.3.dp else 0.8.dp,
                  color = if (selected) primary else MaterialTheme.colorScheme.outline,
                ),
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = style.labelFa,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Permission rationale card
        AnimatedVisibility(visible = showPermissionRationale && !hasMicPermission) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = NeonPurple.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.55f)),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "برای واکنش ویژوالایزر به صدای شما، مجوز میکروفون لازم است.",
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

        // Missing API Warning
        if (!uiState.hasAnyProfile) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ZirakSurface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = primary)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  "برای پاسخ هوشمند، ابتدا یک پروفایل API ثبت کنید.",
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
              TextButton(onClick = onOpenApiSettings) { Text("تنظیم API") }
            }
          }
        }

        // Morphing Audio Visualizer Hero Stage
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(28.dp),
          color = ZirakSurface.copy(alpha = 0.88f),
          border = BorderStroke(1.1.dp, primary.copy(alpha = 0.35f)),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StageStatusPill(
                text = voiceState.labelFa,
                color =
                  when (voiceState) {
                    VisualizerVoiceState.LISTENING -> primary
                    VisualizerVoiceState.SPEAKING -> NeonGreen
                    VisualizerVoiceState.THINKING -> NeonPurple
                    VisualizerVoiceState.IDLE -> secondary
                  },
                isActive = voiceState != VisualizerVoiceState.IDLE,
              )

              val signalPct = (uiState.sttState.rmsLevel * 100).roundToInt()
              Text(
                text =
                  if (uiState.sttState.isListening) "سطح صدا: $signalPct٪"
                  else selectedStyle.labelFa,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            BoxWithConstraints(
              modifier = Modifier.fillMaxWidth(),
              contentAlignment = Alignment.Center,
            ) {
              val orbSize = minOf(maxWidth * 0.74f, 260.dp)
              NeonMorphingVisualizer(
                voiceState = voiceState,
                audioLevel = uiState.sttState.rmsLevel,
                style = selectedStyle,
                primaryColor = primary,
                secondaryColor = secondary,
                tertiaryColor = NeonGreen,
                animate = uiState.settings.lightAnimationsEnabled,
                onClick = {
                  if (uiState.sttState.isListening) {
                    onStopRecording()
                  } else if (hasMicPermission) {
                    onStartRecording()
                  } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                },
                modifier = Modifier.size(orbSize),
              )
            }

            // Live speech transcript preview
            val liveText =
              when {
                uiState.sttState.isListening && uiState.sttState.partialTranscript.isNotBlank() ->
                  uiState.sttState.partialTranscript
                latestUserMsg != null -> latestUserMsg.content
                else -> "ویژوالایزر نئونی را لمس کنید و به فارسی صحبت کنید"
              }
            Text(
              text = liveText,
              style = MaterialTheme.typography.bodyLarge,
              color =
                if (uiState.sttState.isListening) primary
                else MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )

            // Primary Mic Trigger & Live Mode Shortcut
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = {
                  if (uiState.sttState.isListening) {
                    onStopRecording()
                  } else if (hasMicPermission) {
                    onStartRecording()
                  } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                },
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("visualizer_mic_trigger"),
                shape = RoundedCornerShape(18.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = if (uiState.sttState.isListening) NeonError else primary,
                    contentColor = ZirakBgDeep,
                  ),
              ) {
                Icon(
                  imageVector =
                    if (uiState.sttState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                  contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (uiState.sttState.isListening) "توقف شنیدن" else "شروع صحبت")
              }

              OutlinedButton(
                onClick = onOpenLiveTalk,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("visualizer_to_live_talk"),
                shape = RoundedCornerShape(18.dp),
              ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = NeonPurple)
                Spacer(modifier = Modifier.width(6.dp))
                Text("حالت زنده")
              }
            }
          }
        }

        // Thinking / Generating indicator
        if (uiState.isGeneratingReply) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = NeonPurple.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NeonPurple)
                Spacer(modifier = Modifier.width(10.dp))
                Text("در حال آماده‌سازی پاسخ فارسی...", style = MaterialTheme.typography.labelLarge)
              }
              TextButton(onClick = onStopGenerating) {
                Icon(Icons.Rounded.StopCircle, contentDescription = null, tint = NeonError)
                Spacer(modifier = Modifier.width(4.dp))
                Text("توقف", color = NeonError)
              }
            }
          }
        }

        // Errors (STT / TTS)
        val err = uiState.sttState.errorMessage ?: uiState.ttsUnavailableFeedback
        if (err != null) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = NeonError.copy(alpha = 0.14f),
            border = BorderStroke(0.8.dp, NeonError.copy(alpha = 0.5f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(err, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
              TextButton(
                onClick = {
                  onClearSttError()
                  onClearTtsFeedback()
                }
              ) {
                Text("باشه")
              }
            }
          }
        }

        // Latest Assistant Reply Card with Playback Controls
        if (latestAssistantMsg != null) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border =
              BorderStroke(
                1.dp,
                if (latestAssistantMsg.isError) NeonError.copy(alpha = 0.5f)
                else NeonGreen.copy(alpha = 0.45f),
              ),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StageStatusPill(
                  text = "پاسخ دستیار • ${latestAssistantMsg.modelUsed}",
                  color = if (latestAssistantMsg.isError) NeonError else NeonGreen,
                  isActive = !latestAssistantMsg.isError,
                )

                if (!latestAssistantMsg.isError) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    when (uiState.playbackStatus) {
                      TtsPlaybackStatus.LOADING -> {
                        CircularProgressIndicator(
                          modifier = Modifier.size(18.dp),
                          strokeWidth = 2.dp,
                          color = primary,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                          onClick = onStopPlayback,
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(Icons.Rounded.Stop, contentDescription = "لغو آماده سازی صدا", tint = NeonError)
                        }
                      }
                      TtsPlaybackStatus.SPEAKING -> {
                        IconButton(
                          onClick = onPausePlayback,
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(Icons.Rounded.Pause, contentDescription = "توقف موقت", tint = primary)
                        }
                        IconButton(
                          onClick = onStopPlayback,
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(Icons.Rounded.Stop, contentDescription = "توقف کامل", tint = NeonError)
                        }
                      }
                      TtsPlaybackStatus.PAUSED -> {
                        IconButton(
                          onClick = onResumePlayback,
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(Icons.Rounded.PlayArrow, contentDescription = "ادامه", tint = NeonGreen)
                        }
                        IconButton(
                          onClick = onStopPlayback,
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(Icons.Rounded.Stop, contentDescription = "توقف", tint = NeonError)
                        }
                      }
                      TtsPlaybackStatus.IDLE -> {
                        IconButton(
                          onClick = { onSpeakText(latestAssistantMsg.content) },
                          modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                          Icon(
                            Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "پخش صوتی پاسخ",
                            tint = primary,
                          )
                        }
                      }
                    }
                  }
                }
              }

              Text(
                text = latestAssistantMsg.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        // Optional Transcript Edit & Manual Send Bar
        AnimatedVisibility(visible = uiState.editableTranscript.isNotBlank() || !uiState.settings.autoSendVoiceTranscript) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = uiState.editableTranscript,
              onValueChange = onUpdateTranscript,
              placeholder = { Text("ویرایش یا تایپ متن فارسی...") },
              maxLines = 2,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = { onSendTranscript(uiState.editableTranscript) },
              enabled = !uiState.isGeneratingReply && uiState.editableTranscript.isNotBlank(),
              modifier =
                Modifier.size(48.dp)
                  .clip(CircleShape)
                  .background(
                    if (!uiState.isGeneratingReply && uiState.editableTranscript.isNotBlank()) primary
                    else ZirakSurfaceElevated
                  ),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "ارسال متن",
                tint = ZirakBgDeep,
              )
            }
          }
        }
      }
    }
  }
}
