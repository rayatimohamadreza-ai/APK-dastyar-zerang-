package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SttUiState(
  val isRecognitionAvailable: Boolean = true,
  val isListening: Boolean = false,
  val rmsLevel: Float = 0f,
  val partialTranscript: String = "",
  val errorMessage: String? = null,
)

/**
 * Independent Persian Speech-to-Text controller wrapping Android SpeechRecognizer
 * safely on the Main Looper with live partial transcript and RMS feedback.
 */
class PersianSttManager(private val context: Context) {

  private val mainHandler = Handler(Looper.getMainLooper())
  private var recognizer: SpeechRecognizer? = null

  private val _state =
    MutableStateFlow(
      SttUiState(isRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
  val state: StateFlow<SttUiState> = _state.asStateFlow()

  private var onFinalTranscriptCallback: ((String) -> Unit)? = null
  private var onPartialTranscriptCallback: ((String) -> Unit)? = null
  private var onErrorCallback: ((Int, String) -> Unit)? = null
  private var suppressErrorBannerInState: Boolean = false

  fun refreshAvailability() {
    val available = SpeechRecognizer.isRecognitionAvailable(context)
    _state.value = _state.value.copy(isRecognitionAvailable = available)
  }

  fun startListening(
    completeSilenceLengthMs: Long = 1500L,
    suppressDefaultErrorBanner: Boolean = false,
    onPartialResult: ((String) -> Unit)? = null,
    onError: ((errorCode: Int, messageFa: String) -> Unit)? = null,
    onFinalResult: (String) -> Unit,
  ) {
    onFinalTranscriptCallback = onFinalResult
    onPartialTranscriptCallback = onPartialResult
    onErrorCallback = onError
    suppressErrorBannerInState = suppressDefaultErrorBanner

    mainHandler.post {
      val available = SpeechRecognizer.isRecognitionAvailable(context)
      if (!available) {
        val unavailableMsg =
          "سرویس تشخیص گفتار (Speech Recognition) روی این گوشی فعال نیست. می‌توانید متن را تایپ کنید یا سرویس گفتار گوگل را فعال نمایید."
        _state.value =
          _state.value.copy(
            isRecognitionAvailable = false,
            isListening = false,
            errorMessage = if (suppressErrorBannerInState) null else unavailableMsg,
          )
        onErrorCallback?.invoke(SpeechRecognizer.ERROR_CLIENT, unavailableMsg)
        return@post
      }

      destroyRecognizerInternal()
      val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
      recognizer = sr

      sr.setRecognitionListener(
        object : RecognitionListener {
          override fun onReadyForSpeech(params: Bundle?) {
            _state.value =
              _state.value.copy(
                isListening = true,
                partialTranscript = "",
                errorMessage = null,
              )
          }

          override fun onBeginningOfSpeech() {}

          override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.value = _state.value.copy(rmsLevel = normalized)
          }

          override fun onBufferReceived(buffer: ByteArray?) {}

          override fun onEndOfSpeech() {
            _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
          }

          override fun onError(error: Int) {
            val msg =
              when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "خطا در ضبط صدا از میکروفون."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                  "مجوز میکروفون برای تشخیص گفتار داده نشده است."
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                  "تشخیص گفتار آنلاین با خطای شبکه مواجه شد؛ اتصال اینترنت یا بسته زبان آفلاین فارسی را بررسی کنید."
                SpeechRecognizer.ERROR_NO_MATCH -> "گفتاری تشخیص داده نشد؛ لطفاً واضح‌تر دوباره صحبت کنید."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "صدایی دریافت نشد."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "موتور تشخیص گفتار مشغول است؛ لحظه‌ای بعد تلاش کنید."
                else -> "خطا در تشخیص گفتار (کد $error)."
              }
            _state.value =
              _state.value.copy(
                isListening = false,
                rmsLevel = 0f,
                errorMessage = if (suppressErrorBannerInState) null else msg,
              )
            onErrorCallback?.invoke(error, msg)
          }

          override fun onResults(results: Bundle?) {
            val matches =
              results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val best = matches.firstOrNull()?.trim().orEmpty()
            _state.value =
              _state.value.copy(
                isListening = false,
                rmsLevel = 0f,
                partialTranscript = best,
                errorMessage =
                  if (best.isEmpty() && !suppressErrorBannerInState) "متنی از گفتار استخراج نشد."
                  else null,
              )
            if (best.isNotEmpty()) {
              onFinalTranscriptCallback?.invoke(best)
            } else {
              onErrorCallback?.invoke(SpeechRecognizer.ERROR_NO_MATCH, "متنی از گفتار استخراج نشد.")
            }
          }

          override fun onPartialResults(partialResults: Bundle?) {
            val matches =
              partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val partial = matches.firstOrNull()?.trim().orEmpty()
            if (partial.isNotEmpty()) {
              _state.value = _state.value.copy(partialTranscript = partial)
              onPartialTranscriptCallback?.invoke(partial)
            }
          }

          override fun onEvent(eventType: Int, params: Bundle?) {}
        }
      )

      val clampedSilence = completeSilenceLengthMs.coerceIn(900L, 4000L)
      val intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
          putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
          putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
          putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
          putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
          putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
          putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
          putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, clampedSilence)
          putExtra(
            RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
            (clampedSilence * 0.75f).toLong(),
          )
        }
      sr.startListening(intent)
    }
  }

  fun stopListening() {
    mainHandler.post {
      recognizer?.stopListening()
      _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
    }
  }

  fun cancelListening() {
    mainHandler.post {
      onFinalTranscriptCallback = null
      onPartialTranscriptCallback = null
      onErrorCallback = null
      destroyRecognizerInternal()
      _state.value = _state.value.copy(isListening = false, rmsLevel = 0f)
    }
  }

  fun clearError() {
    _state.value = _state.value.copy(errorMessage = null)
  }

  private fun destroyRecognizerInternal() {
    try {
      recognizer?.cancel()
      recognizer?.destroy()
    } catch (_: Exception) {
    }
    recognizer = null
  }

  fun release() {
    mainHandler.post { destroyRecognizerInternal() }
  }
}
