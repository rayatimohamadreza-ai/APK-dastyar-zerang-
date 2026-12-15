package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ZirakServiceLocator
import com.example.audio.PersianTtsManager
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsPlaybackStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class TtsServiceUiState(
  val isForegroundRunning: Boolean = false,
  val isBound: Boolean = false,
  val activeSpeakerNameFa: String = "",
  val activeSourceLabelFa: String = "",
)

object ZirakTtsServiceBus {
  private val _state = MutableStateFlow(TtsServiceUiState())
  val state: StateFlow<TtsServiceUiState> = _state.asStateFlow()

  internal fun update(transform: (TtsServiceUiState) -> TtsServiceUiState) {
    _state.value = transform(_state.value)
  }
}

/**
 * Foreground and Bound Android Service orchestrating Zirak's Persian TextToSpeech playback,
 * notification playback controls (Pause / Resume / Stop), and background audio continuity.
 */
class ZirakTtsService : Service() {

  inner class LocalBinder : Binder() {
    fun getService(): ZirakTtsService = this@ZirakTtsService

    fun getTtsManager(): PersianTtsManager = ttsManager
  }

  private val binder = LocalBinder()
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private lateinit var ttsManager: PersianTtsManager
  private var isInForeground = false
  private var currentSpeakerLabel: String = PersianVoiceProfiles.all.first().speakerNameFa
  private var currentPreviewText: String = ""

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    ttsManager = ZirakServiceLocator.get(applicationContext).ttsManager

    serviceScope.launch {
      combine(
          ttsManager.playbackStatus,
          ttsManager.activeSpeakerLabel,
          ttsManager.activePreviewText,
          ttsManager.diagnostics,
        ) { status, speaker, preview, diag ->
          QuadState(status, speaker, preview, diag.activePlaybackSource.labelFa)
        }
        .collect { snapshot ->
          if (snapshot.speaker.isNotBlank()) {
            currentSpeakerLabel = snapshot.speaker
          }
          if (snapshot.preview.isNotBlank()) {
            currentPreviewText = snapshot.preview
          }
          ZirakTtsServiceBus.update {
            it.copy(
              activeSpeakerNameFa = currentSpeakerLabel,
              activeSourceLabelFa = snapshot.sourceLabelFa,
            )
          }

          when (snapshot.status) {
            TtsPlaybackStatus.LOADING,
            TtsPlaybackStatus.SPEAKING,
            TtsPlaybackStatus.PAUSED -> {
              promoteOrUpdateForeground(
                status = snapshot.status,
                speakerName = currentSpeakerLabel,
                previewText = currentPreviewText,
                sourceLabel = snapshot.sourceLabelFa,
              )
            }
            TtsPlaybackStatus.IDLE -> {
              demoteFromForegroundAndStopIfUnbound()
            }
          }
        }
    }
  }

  override fun onBind(intent: Intent?): IBinder {
    ZirakTtsServiceBus.update { it.copy(isBound = true) }
    return binder
  }

  override fun onRebind(intent: Intent?) {
    super.onRebind(intent)
    ZirakTtsServiceBus.update { it.copy(isBound = true) }
  }

  override fun onUnbind(intent: Intent?): Boolean {
    ZirakTtsServiceBus.update { it.copy(isBound = false) }
    if (ttsManager.playbackStatus.value == TtsPlaybackStatus.IDLE && !isInForeground) {
      stopSelf()
    }
    return true
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PAUSE -> ttsManager.pause()
      ACTION_RESUME -> ttsManager.resume()
      ACTION_STOP -> {
        ttsManager.stop()
        demoteFromForegroundAndStopIfUnbound(forceStopSelf = true)
      }
      ACTION_SPEAK -> {
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        val profileId = intent.getStringExtra(EXTRA_PROFILE_ID)
        val speed = intent.getFloatExtra(EXTRA_SPEED, 1.0f)
        val volume = intent.getFloatExtra(EXTRA_VOLUME, 1.0f)
        val utteranceTag = intent.getStringExtra(EXTRA_UTTERANCE_TAG)
        val profile = PersianVoiceProfiles.findById(profileId)
        currentSpeakerLabel = profile.speakerNameFa
        currentPreviewText = text.take(90)
        if (text.isNotBlank()) {
          promoteOrUpdateForeground(
            status = TtsPlaybackStatus.LOADING,
            speakerName = currentSpeakerLabel,
            previewText = currentPreviewText,
            sourceLabel = ttsManager.diagnostics.value.activePlaybackSource.labelFa,
          )
          ttsManager.speak(
            text = text,
            profile = profile,
            speed = speed,
            volume = volume,
            utteranceTag = utteranceTag,
          )
        } else {
          demoteFromForegroundAndStopIfUnbound(forceStopSelf = true)
        }
      }
      ACTION_SYNC_FOREGROUND,
      null -> {
        val speakerExtra = intent?.getStringExtra(EXTRA_SPEAKER_NAME)
        val previewExtra = intent?.getStringExtra(EXTRA_TEXT_PREVIEW)
        if (!speakerExtra.isNullOrBlank()) currentSpeakerLabel = speakerExtra
        if (!previewExtra.isNullOrBlank()) currentPreviewText = previewExtra
        val status = ttsManager.playbackStatus.value
        if (status == TtsPlaybackStatus.IDLE) {
          demoteFromForegroundAndStopIfUnbound()
        } else {
          promoteOrUpdateForeground(
            status = status,
            speakerName = currentSpeakerLabel,
            previewText = currentPreviewText,
            sourceLabel = ttsManager.diagnostics.value.activePlaybackSource.labelFa,
          )
        }
      }
    }
    return START_NOT_STICKY
  }

  private fun promoteOrUpdateForeground(
    status: TtsPlaybackStatus,
    speakerName: String,
    previewText: String,
    sourceLabel: String,
  ) {
    val notification = buildPlaybackNotification(status, speakerName, previewText, sourceLabel)
    val fgType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
      } else {
        0
      }

    if (!isInForeground) {
      runCatching {
          ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
          isInForeground = true
          ZirakTtsServiceBus.update { it.copy(isForegroundRunning = true) }
        }
        .onFailure {
          // If OS denies foreground promotion from background, update regular notification if allowed
          runCatching {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID, notification)
          }
        }
    } else {
      runCatching {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
      }
    }
  }

  private fun demoteFromForegroundAndStopIfUnbound(forceStopSelf: Boolean = false) {
    if (isInForeground) {
      runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
      isInForeground = false
    }
    runCatching {
      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      manager.cancel(NOTIFICATION_ID)
    }
    ZirakTtsServiceBus.update { it.copy(isForegroundRunning = false) }
    if (forceStopSelf || !ZirakTtsServiceBus.state.value.isBound) {
      stopSelf()
    }
  }

  private fun buildPlaybackNotification(
    status: TtsPlaybackStatus,
    speakerName: String,
    previewText: String,
    sourceLabel: String,
  ): Notification {
    val openAppIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
    val openPendingIntent =
      PendingIntent.getActivity(
        this,
        300,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopIntent = Intent(this, ZirakTtsService::class.java).apply { action = ACTION_STOP }
    val stopPendingIntent =
      PendingIntent.getService(
        this,
        301,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val toggleIntent =
      Intent(this, ZirakTtsService::class.java).apply {
        action = if (status == TtsPlaybackStatus.PAUSED) ACTION_RESUME else ACTION_PAUSE
      }
    val togglePendingIntent =
      PendingIntent.getService(
        this,
        302,
        toggleIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val title =
      when (status) {
        TtsPlaybackStatus.LOADING -> "آماده‌سازی گوینده $speakerName..."
        TtsPlaybackStatus.SPEAKING -> getString(R.string.tts_notification_speaking_title)
        TtsPlaybackStatus.PAUSED -> getString(R.string.tts_notification_paused_title)
        TtsPlaybackStatus.IDLE -> getString(R.string.app_name)
      }

    val detail =
      buildString {
        append("گوینده: ")
        append(speakerName)
        if (sourceLabel.isNotBlank()) {
          append(" • ")
          append(sourceLabel)
        }
        if (previewText.isNotBlank()) {
          append("\n")
          append(previewText)
        }
      }

    val builder =
      NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_zirak_mic)
        .setContentTitle(title)
        .setContentText(previewText.ifBlank { "گوینده: $speakerName" })
        .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
        .setOngoing(status == TtsPlaybackStatus.SPEAKING || status == TtsPlaybackStatus.LOADING)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setContentIntent(openPendingIntent)

    if (status == TtsPlaybackStatus.SPEAKING) {
      builder.addAction(
        android.R.drawable.ic_media_pause,
        getString(R.string.tts_action_pause),
        togglePendingIntent,
      )
    } else if (status == TtsPlaybackStatus.PAUSED) {
      builder.addAction(
        android.R.drawable.ic_media_play,
        getString(R.string.tts_action_resume),
        togglePendingIntent,
      )
    }

    builder.addAction(
      android.R.drawable.ic_menu_close_clear_cancel,
      getString(R.string.tts_action_stop),
      stopPendingIntent,
    )

    return builder.build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
            CHANNEL_ID,
            getString(R.string.tts_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = "نمایش وضعیت خواندن پاسخ فارسی و کنترل توقف یا مکث"
            setSound(null, null)
          }
      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      manager.createNotificationChannel(channel)
    }
  }

  override fun onDestroy() {
    isInForeground = false
    ZirakTtsServiceBus.update {
      it.copy(isForegroundRunning = false, isBound = false)
    }
    serviceScope.cancel()
    super.onDestroy()
  }

  private data class QuadState(
    val status: TtsPlaybackStatus,
    val speaker: String,
    val preview: String,
    val sourceLabelFa: String,
  )

  companion object {
    const val CHANNEL_ID = "zirak_tts_playback"
    const val NOTIFICATION_ID = 4108

    const val ACTION_SYNC_FOREGROUND = "com.example.action.TTS_SYNC_FOREGROUND"
    const val ACTION_SPEAK = "com.example.action.TTS_SPEAK"
    const val ACTION_PAUSE = "com.example.action.TTS_PAUSE"
    const val ACTION_RESUME = "com.example.action.TTS_RESUME"
    const val ACTION_STOP = "com.example.action.TTS_STOP"

    const val EXTRA_TEXT = "extra_text"
    const val EXTRA_PROFILE_ID = "extra_profile_id"
    const val EXTRA_SPEED = "extra_speed"
    const val EXTRA_VOLUME = "extra_volume"
    const val EXTRA_UTTERANCE_TAG = "extra_utterance_tag"
    const val EXTRA_SPEAKER_NAME = "extra_speaker_name"
    const val EXTRA_TEXT_PREVIEW = "extra_text_preview"

    private const val MESSAGE_TAG_PREFIX = "msg_"

    fun utteranceTagForMessage(messageId: Long): String = "$MESSAGE_TAG_PREFIX$messageId"

    fun parseMessageIdFromTag(tag: String?): Long? {
      if (tag == null || !tag.startsWith(MESSAGE_TAG_PREFIX)) return null
      return tag.removePrefix(MESSAGE_TAG_PREFIX).toLongOrNull()
    }

    fun startOrSync(context: Context, speakerName: String, textPreview: String) {
      runCatching {
        val intent =
          Intent(context, ZirakTtsService::class.java).apply {
            action = ACTION_SYNC_FOREGROUND
            putExtra(EXTRA_SPEAKER_NAME, speakerName)
            putExtra(EXTRA_TEXT_PREVIEW, textPreview.take(90))
          }
        ContextCompat.startForegroundService(context, intent)
      }
    }

    fun stopForegroundIfRunning(context: Context) {
      if (!ZirakTtsServiceBus.state.value.isForegroundRunning) return
      runCatching {
        val intent = Intent(context, ZirakTtsService::class.java).apply { action = ACTION_STOP }
        context.startService(intent)
      }
    }

    fun bind(context: Context, connection: ServiceConnection): Boolean {
      return runCatching {
          val intent = Intent(context, ZirakTtsService::class.java)
          context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }
        .getOrDefault(false)
    }
  }
}
