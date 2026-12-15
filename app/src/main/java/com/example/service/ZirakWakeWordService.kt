package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.LiveConversationCoordinator
import com.example.data.SettingsRepository
import com.example.model.WakeWordMatcher
import com.example.model.WakeWordMode
import com.example.model.WakeWordServiceUiState
import com.example.model.WakeWordTriggerEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object WakeWordServiceBus {
  private val _state = MutableStateFlow(WakeWordServiceUiState())
  val state: StateFlow<WakeWordServiceUiState> = _state.asStateFlow()

  private val _triggerEvents = MutableSharedFlow<WakeWordTriggerEvent>(extraBufferCapacity = 4)
  val triggerEvents: SharedFlow<WakeWordTriggerEvent> = _triggerEvents.asSharedFlow()

  internal fun update(transform: (WakeWordServiceUiState) -> WakeWordServiceUiState) {
    _state.value = transform(_state.value)
  }

  internal fun emitTrigger(event: WakeWordTriggerEvent) {
    _triggerEvents.tryEmit(event)
  }
}

class ZirakWakeWordService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val mainHandler = Handler(Looper.getMainLooper())
  private var recognizer: SpeechRecognizer? = null
  private var currentMode: WakeWordMode = WakeWordMode.BOTH
  private var isStopping = false
  private var restartScheduled = false
  private var lastWakeTriggerAtMs = 0L
  private var activeRecognitionSessionId = 0L

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    val settingsRepo = SettingsRepository(applicationContext)
    serviceScope.launch {
      settingsRepo.settingsFlow.collect { settings ->
        currentMode = settings.wakeWordMode
        WakeWordServiceBus.update { it.copy(activeMode = settings.wakeWordMode) }
        if (!isStopping && WakeWordServiceBus.state.value.isServiceRunning) {
          refreshNotification()
        }
      }
    }
    serviceScope.launch {
      LiveConversationCoordinator.shouldPauseWakeWord.collect { pauseRequested ->
        if (isStopping) return@collect
        if (pauseRequested) {
          restartScheduled = false
          mainHandler.removeCallbacksAndMessages(null)
          destroyRecognizer()
          val pausedReason =
            if (LiveConversationCoordinator.isLiveSessionActive.value) {
              "مکالمه زنده فعال است؛ شنود بیدارباش موقتاً مکث شد"
            } else {
              "میکروفون در اختیار بخش صوتی است؛ شنود بیدارباش موقتاً مکث شد"
            }
          WakeWordServiceBus.update {
            it.copy(
              isListeningForWakeWord = false,
              statusTextFa = pausedReason,
            )
          }
        } else if (WakeWordServiceBus.state.value.isServiceRunning) {
          scheduleListenCycle(delayMs = 700L)
        }
      }
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP_SERVICE) {
      stopSelfSafely()
      return START_NOT_STICKY
    }

    if (
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      WakeWordServiceBus.update {
        it.copy(
          isServiceRunning = false,
          isListeningForWakeWord = false,
          statusTextFa = "مجوز میکروفون برای سرویس بیدارباش صادر نشده است.",
          errorMessage = "ابتدا مجوز میکروفون را بدهید.",
        )
      }
      stopSelf()
      return START_NOT_STICKY
    }

    val fgType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
      } else {
        0
      }

    val fgStarted =
      runCatching {
          ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), fgType)
          true
        }
        .getOrDefault(false)
    if (!fgStarted) {
      WakeWordServiceBus.update {
        it.copy(
          isServiceRunning = false,
          isListeningForWakeWord = false,
          errorMessage = "سیستم اجازه اجرای سرویس پس‌زمینه را نداد؛ لطفاً تنظیمات باتری را بررسی کنید.",
        )
      }
      stopSelf()
      return START_NOT_STICKY
    }

    isStopping = false
    WakeWordServiceBus.update {
      it.copy(
        isServiceRunning = true,
        statusTextFa = "در حال گوش دادن برای فرمان بیدارباش (${currentMode.descFa})",
        errorMessage = null,
      )
    }

    if (!LiveConversationCoordinator.shouldPauseWakeWord.value) {
      scheduleListenCycle(delayMs = 250L)
    }
    return START_STICKY
  }

  private fun scheduleListenCycle(delayMs: Long) {
    if (isStopping || restartScheduled || LiveConversationCoordinator.shouldPauseWakeWord.value) return
    restartScheduled = true
    mainHandler.postDelayed(
      {
        restartScheduled = false
        if (!isStopping && !LiveConversationCoordinator.shouldPauseWakeWord.value) {
          startWakeRecognition()
        }
      },
      delayMs,
    )
  }

  private fun startWakeRecognition() {
    if (isStopping || LiveConversationCoordinator.shouldPauseWakeWord.value) return
    if (!SpeechRecognizer.isRecognitionAvailable(this)) {
      WakeWordServiceBus.update {
        it.copy(
          isListeningForWakeWord = false,
          statusTextFa = "سرویس تشخیص گفتار گوشی در دسترس نیست.",
          errorMessage = "سرویس Speech Recognition روی این دستگاه فعال نیست.",
        )
      }
      return
    }

    destroyRecognizer()
    val sessionId = ++activeRecognitionSessionId
    val sr = SpeechRecognizer.createSpeechRecognizer(applicationContext)
    recognizer = sr

    sr.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
          if (sessionId != activeRecognitionSessionId) return
          WakeWordServiceBus.update {
            it.copy(
              isListeningForWakeWord = true,
              statusTextFa = "منتظر فرمان بیدارباش (${currentMode.descFa})...",
              errorMessage = null,
            )
          }
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
          if (sessionId != activeRecognitionSessionId) return
          WakeWordServiceBus.update { it.copy(isListeningForWakeWord = false) }
        }

        override fun onError(error: Int) {
          if (sessionId != activeRecognitionSessionId) return
          WakeWordServiceBus.update { it.copy(isListeningForWakeWord = false) }
          when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
              WakeWordServiceBus.update {
                it.copy(errorMessage = "مجوز میکروفون قطع شد؛ سرویس بیدارباش متوقف شد.")
              }
              stopSelfSafely()
            }
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> scheduleListenCycle(delayMs = 1500L)
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> scheduleListenCycle(delayMs = 650L)
            12,
            13 -> {
              WakeWordServiceBus.update {
                it.copy(
                  statusTextFa = "بسته زبان فارسی تشخیص گفتار در دسترس نیست؛ بررسی مجدد...",
                )
              }
              scheduleListenCycle(delayMs = 5000L)
            }
            SpeechRecognizer.ERROR_AUDIO -> scheduleListenCycle(delayMs = 3500L)
            else -> scheduleListenCycle(delayMs = 1800L)
          }
        }

        override fun onResults(results: Bundle?) {
          if (sessionId != activeRecognitionSessionId) return
          WakeWordServiceBus.update { it.copy(isListeningForWakeWord = false) }
          val text =
            results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
          if (text.isNotBlank()) {
            WakeWordServiceBus.update { it.copy(lastHeardSnippet = text) }
            val matched = WakeWordMatcher.matchesWakeWord(text, currentMode)
            if (matched != null) {
              handleWakeTrigger(matchedPhrase = matched, fullTranscript = text)
              return
            }
          }
          scheduleListenCycle(delayMs = 550L)
        }

        override fun onPartialResults(partialResults: Bundle?) {
          if (sessionId != activeRecognitionSessionId) return
          val partial =
            partialResults
              ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              ?.firstOrNull()
              .orEmpty()
          if (partial.isNotBlank()) {
            WakeWordServiceBus.update { it.copy(lastHeardSnippet = partial) }
            val matched = WakeWordMatcher.matchesWakeWord(partial, currentMode)
            if (matched != null) {
              handleWakeTrigger(matchedPhrase = matched, fullTranscript = partial)
            }
          }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
      }
    )

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
      }
    runCatching { sr.startListening(intent) }
      .onFailure {
        if (sessionId == activeRecognitionSessionId) {
          WakeWordServiceBus.update { it.copy(isListeningForWakeWord = false) }
          scheduleListenCycle(delayMs = 1500L)
        }
      }
  }

  private fun handleWakeTrigger(matchedPhrase: String, fullTranscript: String) {
    if (isStopping) return
    val now = System.currentTimeMillis()
    if (now - lastWakeTriggerAtMs < 2500L) return
    lastWakeTriggerAtMs = now
    activeRecognitionSessionId++
    destroyRecognizer()
    val followUp = WakeWordMatcher.extractFollowUpCommand(fullTranscript, matchedPhrase)
    WakeWordServiceBus.update {
      it.copy(
        isListeningForWakeWord = false,
        lastTriggeredPhrase = matchedPhrase,
        triggerCount = it.triggerCount + 1,
        statusTextFa = "فرمان «$matchedPhrase» تشخیص داده شد!",
      )
    }
    WakeWordServiceBus.emitTrigger(
      WakeWordTriggerEvent(
        matchedPhrase = matchedPhrase,
        followUpCommand = followUp,
        timestampMs = now,
      )
    )

    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_OPEN_LIVE_TALK, true)
        putExtra(EXTRA_AUTO_START_LIVE, true)
        if (followUp.isNotBlank()) {
          putExtra(EXTRA_WAKE_FOLLOW_UP, followUp)
        }
      }
    val startedDirect = runCatching { startActivity(openIntent); true }.getOrDefault(false)
    if (!startedDirect) {
      postWakeTriggerAlertNotification(matchedPhrase, openIntent)
    }
    refreshNotification(wakeAlert = "فرمان «$matchedPhrase» شنیده شد — برای مکالمه زنده لمس کنید")
    // Keep standby cycle resilient if LiveConversation doesn't take over (e.g. background launch blocked)
    if (!LiveConversationCoordinator.shouldPauseWakeWord.value) {
      scheduleListenCycle(delayMs = 4500L)
    }
  }

  private fun postWakeTriggerAlertNotification(matchedPhrase: String, openIntent: Intent) {
    val pending =
      PendingIntent.getActivity(
        this,
        103,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val alertNotification =
      NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_zirak_mic)
        .setContentTitle("دستیار زرنگ آماده صحبت است")
        .setContentText("فرمان «$matchedPhrase» شنیده شد؛ برای شروع مکالمه زنده لمس کنید.")
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setAutoCancel(true)
        .setContentIntent(pending)
        .build()
    runCatching {
      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      manager.notify(ALERT_NOTIFICATION_ID, alertNotification)
    }
  }

  private fun destroyRecognizer() {
    try {
      recognizer?.cancel()
      recognizer?.destroy()
    } catch (_: Exception) {
    }
    recognizer = null
  }

  private fun stopSelfSafely() {
    isStopping = true
    mainHandler.removeCallbacksAndMessages(null)
    destroyRecognizer()
    WakeWordServiceBus.update {
      it.copy(
        isServiceRunning = false,
        isListeningForWakeWord = false,
        statusTextFa = "سرویس بیدارباش خاموش است",
      )
    }
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  override fun onDestroy() {
    isStopping = true
    mainHandler.removeCallbacksAndMessages(null)
    destroyRecognizer()
    serviceScope.cancel()
    WakeWordServiceBus.update {
      it.copy(
        isServiceRunning = false,
        isListeningForWakeWord = false,
        statusTextFa = "سرویس بیدارباش خاموش است",
      )
    }
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          "سرویس بیدارباش دستیار زرنگ",
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = "نمایش شفاف وضعیت فعال بودن میکروفون برای تشخیص فرمان بیدارباش"
          setShowBadge(false)
        }
      val alertChannel =
        NotificationChannel(
          ALERT_CHANNEL_ID,
          "هشدار تشخیص بیدارباش",
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = "باز کردن سریع مکالمه زنده هنگام تشخیص فرمان صوتی در پس‌زمینه"
        }
      manager.createNotificationChannel(channel)
      manager.createNotificationChannel(alertChannel)
    }
  }

  private fun refreshNotification(wakeAlert: String? = null) {
    runCatching {
      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      manager.notify(NOTIFICATION_ID, buildNotification(wakeAlert))
    }
  }

  private fun buildNotification(customBody: String? = null): Notification {
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_OPEN_LIVE_TALK, true)
      }
    val openPending =
      PendingIntent.getActivity(
        this,
        101,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopIntent =
      Intent(this, ZirakWakeWordService::class.java).apply { action = ACTION_STOP_SERVICE }
    val stopPending =
      PendingIntent.getService(
        this,
        102,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val bodyText =
      customBody ?: "میکروفون برای شنود ${currentMode.descFa} فعال است"

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_zirak_mic)
      .setContentTitle("دستیار زرنگ • بیدارباش فعال")
      .setContentText(bodyText)
      .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(openPending)
      .addAction(0, "مکالمه زنده", openPending)
      .addAction(0, "توقف سرویس", stopPending)
      .setCategory(NotificationCompat.CATEGORY_SERVICE)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "zirak_wake_word_channel"
    const val ALERT_CHANNEL_ID = "zirak_wake_alert_channel"
    const val NOTIFICATION_ID = 4041
    const val ALERT_NOTIFICATION_ID = 4042
    const val ACTION_START_SERVICE = "com.rayati.zirak.action.START_WAKE_WORD"
    const val ACTION_STOP_SERVICE = "com.rayati.zirak.action.STOP_WAKE_WORD"
    const val EXTRA_OPEN_LIVE_TALK = "extra_open_live_talk"
    const val EXTRA_AUTO_START_LIVE = "extra_auto_start_live"
    const val EXTRA_WAKE_FOLLOW_UP = "extra_wake_follow_up"

    fun start(context: Context) {
      val intent = Intent(context, ZirakWakeWordService::class.java).apply {
        action = ACTION_START_SERVICE
      }
      ContextCompat.startForegroundService(context, intent)
    }

    fun stop(context: Context) {
      val intent = Intent(context, ZirakWakeWordService::class.java).apply {
        action = ACTION_STOP_SERVICE
      }
      context.stopService(intent)
    }
  }
}
