package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.model.TtsPlaybackStatus
import com.example.ui.components.StageStatusPill
import com.example.ui.components.VoiceModelMenuTriggerButton
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import com.example.ui.viewmodel.VoiceChatUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceChatScreen(
  uiState: VoiceChatUiState,
  bottomBarPadding: Dp,
  onBackClick: () -> Unit,
  onOpenVisualizer: () -> Unit,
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
  val listState = rememberLazyListState()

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

  LaunchedEffect(uiState.messages.size) {
    if (uiState.messages.isNotEmpty()) {
      listState.animateScrollToItem(uiState.messages.lastIndex)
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
          Column(
            modifier =
              Modifier.clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenVoiceModelMenu)
                .padding(vertical = 2.dp, horizontal = 4.dp)
          ) {
            Text(
              text = stringResource(R.string.section_voice_chat_title),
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
            modifier = Modifier.minimumInteractiveComponentSize().testTag("voice_chat_back_button"),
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
            onClick = onOpenVisualizer,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("open_voice_visualizer_button"),
          ) {
            Icon(
              Icons.Rounded.GraphicEq,
              contentDescription = "نمای ویژوالایزر نئونی",
              tint = secondary,
            )
          }
          IconButton(
            onClick = onNewVoiceChat,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("new_voice_chat_button"),
          ) {
            Icon(Icons.Rounded.AddComment, contentDescription = "گفت‌وگوی صوتی جدید", tint = primary)
          }
          IconButton(
            onClick = onOpenVoiceSettings,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("open_voice_settings_button"),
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
            .padding(bottom = bottomBarPadding + 18.dp)
      ) {
        // Layered Persian TTS availability info banner when device TTS lacks fa-IR
        if (uiState.ttsDiagnostics.isInitialized && !uiState.ttsDiagnostics.isPersianSupported) {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(14.dp),
            color = primary.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "صدای فارسی ابری و داخلی فعال است.",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = onOpenVoiceSettings) { Text("تنظیمات صدا") }
            }
          }
        }

        // Permission rationale if user denied mic
        AnimatedVisibility(visible = showPermissionRationale && !hasMicPermission) {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(14.dp),
            color = NeonPurple.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.50f)),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(
                text = "برای شنیدن صدای شما و تبدیل گفتار فارسی به متن، مجوز میکروفون لازم است.",
                style = MaterialTheme.typography.bodyMedium,
              )
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { showPermissionRationale = false }) { Text("بستن") }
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
                  Text("تنظیمات مجوز گوشی")
                }
              }
            }
          }
        }

        // Active TTS Playback Bar (Loading / Pause / Resume / Stop)
        AnimatedVisibility(visible = uiState.playbackStatus != TtsPlaybackStatus.IDLE) {
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("tts_playback_bar"),
            shape = RoundedCornerShape(16.dp),
            color = primary.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.55f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (uiState.playbackStatus == TtsPlaybackStatus.LOADING) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = primary,
                  )
                } else {
                  Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = primary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text =
                    when (uiState.playbackStatus) {
                      TtsPlaybackStatus.LOADING -> "در حال آماده‌سازی صدا..."
                      TtsPlaybackStatus.SPEAKING -> "در حال خواندن پاسخ..."
                      TtsPlaybackStatus.PAUSED -> "پخش صوتی متوقف موقت شد"
                      TtsPlaybackStatus.IDLE -> ""
                    },
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              Row {
                when (uiState.playbackStatus) {
                  TtsPlaybackStatus.SPEAKING -> {
                    IconButton(
                      onClick = onPausePlayback,
                      modifier = Modifier.minimumInteractiveComponentSize().testTag("tts_pause_btn"),
                    ) {
                      Icon(Icons.Rounded.Pause, contentDescription = "توقف موقت پخش", tint = primary)
                    }
                  }
                  TtsPlaybackStatus.PAUSED -> {
                    IconButton(
                      onClick = onResumePlayback,
                      modifier =
                        Modifier.minimumInteractiveComponentSize().testTag("tts_resume_btn"),
                    ) {
                      Icon(Icons.Rounded.PlayArrow, contentDescription = "ادامه پخش", tint = NeonGreen)
                    }
                  }
                  TtsPlaybackStatus.LOADING,
                  TtsPlaybackStatus.IDLE -> Unit
                }
                IconButton(
                  onClick = onStopPlayback,
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("tts_stop_btn"),
                ) {
                  Icon(Icons.Rounded.Stop, contentDescription = "توقف کامل پخش", tint = NeonError)
                }
              }
            }
          }
        }

        if (!uiState.hasAnyProfile) {
          Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = RoundedCornerShape(22.dp),
              color = ZirakSurface.copy(alpha = 0.92f),
              border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
            ) {
              Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = primary, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("ابتدا یک پروفایل API تنظیم کنید", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "برای ارسال متن گفتار به هوش مصنوعی و دریافت پاسخ صوتی، کلید API خود را ثبت نمایید.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                  onClick = onOpenApiSettings,
                  colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = ZirakBgDeep),
                ) {
                  Text("مدیریت API و مدل‌ها")
                }
              }
            }
          }
        } else {
          // Messages list
          LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (uiState.messages.isEmpty()) {
              item {
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(20.dp),
                  color = ZirakSurface.copy(alpha = 0.85f),
                  border = BorderStroke(1.dp, primary.copy(alpha = 0.25f)),
                ) {
                  Column(modifier = Modifier.padding(16.dp)) {
                    Text("چت صوتی آماده است", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                      text = "میکروفون پایین را بزنید و به فارسی صحبت کنید.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            } else {
              items(uiState.messages, key = { it.id }) { msg ->
                val isUser = msg.role == "USER"
                Column(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalAlignment = if (isUser) Alignment.Start else Alignment.End,
                ) {
                  Surface(
                    modifier = Modifier.widthIn(max = 520.dp),
                    shape = RoundedCornerShape(18.dp),
                    color =
                      when {
                        msg.isError -> NeonError.copy(alpha = 0.14f)
                        isUser -> primary.copy(alpha = 0.16f)
                        else -> ZirakSurface.copy(alpha = 0.94f)
                      },
                    border =
                      BorderStroke(
                        1.dp,
                        when {
                          msg.isError -> NeonError.copy(alpha = 0.55f)
                          isUser -> primary.copy(alpha = 0.45f)
                          else -> MaterialTheme.colorScheme.outline
                        },
                      ),
                  ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                      if (!isUser && msg.modelUsed.isNotBlank()) {
                        StageStatusPill(
                          text = msg.modelUsed,
                          color = if (msg.isError) NeonError else primary,
                          isActive = !msg.isError,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                      }
                      Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      if (!isUser && !msg.isError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                          onClick = { onSpeakText(msg.content) },
                          modifier = Modifier.minimumInteractiveComponentSize(),
                          shape = RoundedCornerShape(12.dp),
                        ) {
                          Icon(
                            Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "پخش صوتی پاسخ",
                            tint = primary,
                            modifier = Modifier.size(16.dp),
                          )
                          Spacer(modifier = Modifier.width(6.dp))
                          Text("پخش صوتی", style = MaterialTheme.typography.labelMedium, color = primary)
                        }
                      }
                    }
                  }
                }
              }
            }

            if (uiState.isGeneratingReply) {
              item {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("در حال دریافت پاسخ...", style = MaterialTheme.typography.labelMedium, color = primary)
                  }
                  TextButton(onClick = onStopGenerating) {
                    Icon(Icons.Rounded.StopCircle, contentDescription = null, tint = NeonError)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("توقف", color = NeonError)
                  }
                }
              }
            }
          }

          // STT / TTS transient error messages
          val err = uiState.sttState.errorMessage ?: uiState.ttsUnavailableFeedback
          if (err != null) {
            Surface(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
              shape = RoundedCornerShape(12.dp),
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

          // Voice Control Dock (Orb + Live Transcript Preview / Editable Box)
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(24.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.40f)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              if (uiState.sttState.isListening && uiState.sttState.partialTranscript.isNotBlank()) {
                Text(
                  text = "تشخیص زنده: ${uiState.sttState.partialTranscript}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = primary,
                  modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                VoiceRecordNeonOrb(
                  isListening = uiState.sttState.isListening,
                  rmsLevel = uiState.sttState.rmsLevel,
                  animate = uiState.settings.lightAnimationsEnabled,
                  accentColor = primary,
                  secondaryColor = secondary,
                  onClick = {
                    if (uiState.sttState.isListening) {
                      onStopRecording()
                    } else if (hasMicPermission) {
                      onStartRecording()
                    } else {
                      permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                  },
                )

                OutlinedTextField(
                  value = uiState.editableTranscript,
                  onValueChange = onUpdateTranscript,
                  placeholder = {
                    Text(
                      if (uiState.sttState.isListening) "در حال شنیدن صدای فارسی شما..."
                      else "متن گفتار یا پیام فارسی..."
                    )
                  },
                  maxLines = 3,
                  shape = RoundedCornerShape(16.dp),
                  modifier = Modifier.weight(1f).testTag("voice_transcript_input"),
                )

                IconButton(
                  onClick = { onSendTranscript(uiState.editableTranscript) },
                  enabled =
                    !uiState.isGeneratingReply && uiState.editableTranscript.isNotBlank(),
                  modifier =
                    Modifier.size(48.dp)
                      .clip(CircleShape)
                      .background(
                        if (!uiState.isGeneratingReply && uiState.editableTranscript.isNotBlank()) {
                          primary
                        } else {
                          ZirakSurfaceElevated
                        }
                      )
                      .testTag("send_voice_transcript_button"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "ارسال به هوش مصنوعی",
                    tint = ZirakBgDeep,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun VoiceRecordNeonOrb(
  isListening: Boolean,
  rmsLevel: Float,
  animate: Boolean,
  accentColor: Color,
  secondaryColor: Color,
  onClick: () -> Unit,
) {
  val idlePulse =
    if (animate && isListening) {
      val transition = rememberInfiniteTransition(label = "voice_orb")
      val valFloat by
        transition.animateFloat(
          initialValue = 0.6f,
          targetValue = 1.0f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "orb_pulse",
        )
      valFloat
    } else {
      0.5f
    }

  val activeColor = if (isListening) NeonError else accentColor
  val waveBoost = if (isListening) (0.25f + rmsLevel * 0.45f) * idlePulse else 0.18f

  Box(
    modifier =
      Modifier.size(64.dp)
        .drawBehind {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    activeColor.copy(alpha = waveBoost),
                    secondaryColor.copy(alpha = waveBoost * 0.4f),
                    Color.Transparent,
                  )
              ),
            radius = size.minDimension * (0.52f + rmsLevel * 0.14f),
          )
          drawCircle(
            color = activeColor.copy(alpha = if (isListening) 0.85f else 0.45f),
            radius = size.minDimension * 0.42f,
            style = Stroke(width = 1.8.dp.toPx()),
          )
        }
        .clip(CircleShape)
        .clickable(onClick = onClick)
        .testTag("voice_chat_mic_orb"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier.size(48.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(activeColor, secondaryColor))),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = if (isListening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
        contentDescription = if (isListening) "توقف ضبط صدا" else "شروع صحبت فارسی",
        tint = ZirakBgDeep,
        modifier = Modifier.size(26.dp),
      )
    }
  }
}
