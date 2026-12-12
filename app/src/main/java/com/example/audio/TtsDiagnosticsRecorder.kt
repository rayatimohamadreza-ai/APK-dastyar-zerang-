package com.example.audio

import android.media.AudioManager
import android.speech.tts.TextToSpeech
import com.example.model.TtsDiagnosticCategory
import com.example.model.TtsDiagnosticEvent
import com.example.model.TtsRuntimeTelemetry
import com.example.model.TtsSelfTestReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Thread-safe telemetry and ring-buffered event log for Persian TTS locale initialization,
 * foreground service lifecycle transitions, AudioFocus handoffs, and speaker switches.
 */
class TtsDiagnosticsRecorder(
  private val maxEvents: Int = 40,
) {

  private val eventIdCounter = AtomicLong(0L)
  private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

  private val _telemetry = MutableStateFlow(TtsRuntimeTelemetry())
  val telemetry: StateFlow<TtsRuntimeTelemetry> = _telemetry.asStateFlow()

  private val _events = MutableStateFlow<List<TtsDiagnosticEvent>>(emptyList())
  val events: StateFlow<List<TtsDiagnosticEvent>> = _events.asStateFlow()

  private val _selfTestReport = MutableStateFlow(TtsSelfTestReport())
  val selfTestReport: StateFlow<TtsSelfTestReport> = _selfTestReport.asStateFlow()

  fun updateTelemetry(transform: (TtsRuntimeTelemetry) -> TtsRuntimeTelemetry) {
    _telemetry.update(transform)
  }

  fun updateSelfTestReport(transform: (TtsSelfTestReport) -> TtsSelfTestReport) {
    _selfTestReport.update(transform)
  }

  fun recordEvent(
    category: TtsDiagnosticCategory,
    titleFa: String,
    detailFa: String,
    isSuccess: Boolean = true,
  ) {
    val event =
      TtsDiagnosticEvent(
        id = eventIdCounter.incrementAndGet(),
        timestampFormatted = synchronized(timeFormat) { timeFormat.format(Date()) },
        category = category,
        titleFa = titleFa,
        detailFa = detailFa,
        isSuccess = isSuccess,
      )
    _events.update { current -> listOf(event) + current.take(maxEvents - 1) }
  }

  fun clearEvents() {
    _events.value = emptyList()
  }

  companion object {
    fun isLanguageCodeSupported(code: Int): Boolean = code >= TextToSpeech.LANG_AVAILABLE

    fun describeLanguageAvailability(code: Int): String =
      when (code) {
        TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> "پشتیبانی کامل کشور و گویش ($code)"
        TextToSpeech.LANG_COUNTRY_AVAILABLE -> "پشتیبانی زبان و کشور ($code)"
        TextToSpeech.LANG_AVAILABLE -> "پشتیبانی پایه زبان ($code)"
        TextToSpeech.LANG_MISSING_DATA -> "داده صوتی نصب نیست ($code)"
        TextToSpeech.LANG_NOT_SUPPORTED -> "پشتیبانی نمی‌شود ($code)"
        else -> "کد وضعیت ($code)"
      }

    fun describeAudioFocusChange(focusChange: Int): String =
      when (focusChange) {
        AudioManager.AUDIOFOCUS_GAIN -> "AUDIOFOCUS_GAIN (بازگشت فوکوس)"
        AudioManager.AUDIOFOCUS_LOSS -> "AUDIOFOCUS_LOSS (ازدست‌رفتن دائم)"
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> "AUDIOFOCUS_LOSS_TRANSIENT (وقفه موقت)"
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ->
          "AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK (کاهش موقت صدا)"
        else -> "FOCUS_CHANGE($focusChange)"
      }

    fun describeTtsInitStatus(statusCode: Int?): String =
      when (statusCode) {
        null -> "در انتظار آماده‌سازی..."
        TextToSpeech.SUCCESS -> "موفق (SUCCESS = 0)"
        TextToSpeech.ERROR -> "خطا در راه‌اندازی (ERROR = -1)"
        else -> "کد $statusCode"
      }
  }
}
