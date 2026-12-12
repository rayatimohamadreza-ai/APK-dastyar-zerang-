package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.TtsPlaybackStatus
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import com.example.ui.viewmodel.CenterVoiceFabUiState
import java.util.Locale
import kotlin.math.sin

@Composable
fun CenterVoiceRecorderOverlay(
  uiState: CenterVoiceFabUiState,
  showPermissionRationale: Boolean,
  bottomOffset: Dp,
  onStopAndSend: () -> Unit,
  onCancelRecording: () -> Unit,
  onOpenApiSettings: () -> Unit,
  onOpenAppPermissions: () -> Unit,
  onOpenVoiceVisualizer: () -> Unit,
  onOpenConversationInChat: (Long) -> Unit,
  onSpeakReply: () -> Unit,
  onStopTts: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val clipboard = LocalClipboardManager.current

  val visible = uiState.hasOverlayVisible || showPermissionRationale

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + slideInVertically { it / 2 },
    exit = fadeOut() + slideOutVertically { it / 2 },
    modifier =
      modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 14.dp, bottom = bottomOffset + 22.dp),
  ) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
      Surface(
        modifier =
          Modifier.widthIn(max = 580.dp)
            .fillMaxWidth()
            .testTag("center_voice_recorder_overlay"),
        shape = RoundedCornerShape(24.dp),
        color = ZirakSurface.copy(alpha = 0.97f),
        border =
          BorderStroke(
            width = 1.3.dp,
            color =
              when {
                uiState.isRecording -> NeonError.copy(alpha = 0.85f)
                uiState.errorMessage != null || showPermissionRationale -> NeonError.copy(alpha = 0.65f)
                else -> primary.copy(alpha = 0.65f)
              },
          ),
        tonalElevation = 10.dp,
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          when {
            showPermissionRationale -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Icon(Icons.Rounded.Mic, contentDescription = null, tint = NeonError)
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "برای ضبط پیام صوتی و ارسال به Gemini، مجوز میکروفون لازم است.",
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
                IconButton(
                  onClick = onDismiss,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "بستن")
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                TextButton(onClick = onOpenAppPermissions) { Text("تنظیمات مجوز") }
              }
            }

            uiState.isRecording -> {
              val mins = uiState.elapsedSeconds / 60
              val secs = uiState.elapsedSeconds % 60
              val timerText = String.format(Locale.US, "%02d:%02d", mins, secs)

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier = Modifier.size(10.dp).clip(CircleShape).background(NeonError)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "در حال ضبط صدا برای Gemini",
                    style = MaterialTheme.typography.titleSmall,
                    color = NeonError,
                  )
                }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = NeonError.copy(alpha = 0.16f),
                ) {
                  Text(
                    text = timerText,
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonError,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }

              // Live AudioRecord PCM waveform
              Canvas(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ZirakSurfaceElevated)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
              ) {
                val barCount = 24
                val step = size.width / barCount
                val barWidth = step * 0.54f
                val amp = uiState.amplitude.coerceIn(0.08f, 1f)
                for (i in 0 until barCount) {
                  val waveFactor = 0.45f + 0.55f * kotlin.math.abs(sin((i * 0.65f) + amp * 6f))
                  val barHeight = (size.height * amp * waveFactor).coerceAtLeast(4.dp.toPx())
                  val x = i * step + (step - barWidth) / 2f
                  val y = (size.height - barHeight) / 2f
                  drawRoundRect(
                    color = if (i % 2 == 0) primary else secondary,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedButton(
                  onClick = onCancelRecording,
                  modifier =
                    Modifier.weight(1f)
                      .minimumInteractiveComponentSize()
                      .testTag("center_voice_cancel_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(17.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("لغو")
                }

                Button(
                  onClick = onStopAndSend,
                  modifier =
                    Modifier.weight(1.4f)
                      .minimumInteractiveComponentSize()
                      .testTag("center_voice_send_button"),
                  shape = RoundedCornerShape(12.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = primary,
                      contentColor = ZirakBgDeep,
                    ),
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("توقف و ارسال به Gemini", fontWeight = FontWeight.Bold)
                }
              }
            }

            uiState.isSendingToGemini -> {
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CircularProgressIndicator(
                  modifier = Modifier.size(24.dp),
                  strokeWidth = 2.5.dp,
                  color = primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "در حال ارسال پیام صوتی به Gemini...",
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                  )
                  Text(
                    text = "فایل صوتی WAV ضبط‌شده با AudioRecord در حال پردازش است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            uiState.errorMessage != null -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = uiState.errorMessage,
                  style = MaterialTheme.typography.bodySmall,
                  color = NeonError,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = onDismiss,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "بستن")
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (!uiState.hasGeminiProfile) {
                  OutlinedButton(
                    onClick = {
                      onDismiss()
                      onOpenApiSettings()
                    },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(12.dp),
                  ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تنظیم Gemini API")
                  }
                }
                TextButton(
                  onClick = {
                    onDismiss()
                    onOpenVoiceVisualizer()
                  },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(
                    Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("صفحه صوتی")
                }
              }
            }

            uiState.lastReplyText != null -> {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = uiState.lastUserMessageLabel ?: "پاسخ صوتی Gemini",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonGreen,
                  )
                  uiState.lastModelUsed?.let { model ->
                    Text(
                      text = model,
                      style = MaterialTheme.typography.labelSmall,
                      color = primary,
                    )
                  }
                }
                IconButton(
                  onClick = onDismiss,
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("center_voice_close_reply"),
                ) {
                  Icon(Icons.Rounded.Close, contentDescription = "بستن")
                }
              }

              uiState.infoNotice?.let { note ->
                Text(
                  text = note,
                  style = MaterialTheme.typography.labelSmall,
                  color = NeonPurple,
                )
              }

              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ZirakSurfaceElevated.copy(alpha = 0.85f),
              ) {
                Text(
                  text = uiState.lastReplyText,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(116.dp)
                      .verticalScroll(rememberScrollState())
                      .padding(10.dp),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedButton(
                  onClick = { clipboard.setText(AnnotatedString(uiState.lastReplyText)) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Icon(
                    Icons.Rounded.ContentCopy,
                    contentDescription = "کپی پاسخ",
                    modifier = Modifier.size(16.dp),
                  )
                }

                val isTtsActive =
                  uiState.playbackStatus == TtsPlaybackStatus.SPEAKING ||
                    uiState.playbackStatus == TtsPlaybackStatus.LOADING
                OutlinedButton(
                  onClick = {
                    if (isTtsActive) onStopTts()
                    else onSpeakReply()
                  },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  if (uiState.playbackStatus == TtsPlaybackStatus.LOADING) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(16.dp),
                      strokeWidth = 2.dp,
                      color = primary,
                    )
                  } else {
                    Icon(
                      imageVector =
                        if (isTtsActive) Icons.Rounded.Stop
                        else Icons.AutoMirrored.Rounded.VolumeUp,
                      contentDescription = "پخش صوتی پاسخ",
                      modifier = Modifier.size(16.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(if (isTtsActive) "توقف" else "پخش")
                }

                val convId = uiState.activeConversationId
                if (convId != null) {
                  Button(
                    onClick = {
                      onDismiss()
                      onOpenConversationInChat(convId)
                    },
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(12.dp),
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = ZirakBgDeep,
                      ),
                  ) {
                    Icon(
                      Icons.Rounded.Forum,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ادامه در چت", fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
