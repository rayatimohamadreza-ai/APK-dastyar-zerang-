package com.example.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.remote.FirebaseAiLogicClient
import com.example.model.InstalledTtsEngine
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsDiagnosticCategory
import com.example.model.TtsDiagnosticEvent
import com.example.model.TtsDiagnostics
import com.example.model.TtsPlaybackStatus
import com.example.model.TtsRuntimeTelemetry
import com.example.model.TtsSelfTestPhase
import com.example.model.TtsSelfTestReport
import com.example.model.VoiceGender
import com.example.model.VoicePlaybackSource
import com.example.model.VoiceProfile
import com.example.service.ZirakTtsService
import com.example.service.ZirakTtsServiceBus
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 3-Layer Persian TTS & Voice Engine:
 * 1) Android System fa-IR TextToSpeech (when installed on device)
 * 2) Live Cloud Persian Speech Synthesis via Firebase AI Logic (cached to voice_tts_cache/)
 * 3) Bundled per-speaker offline WAV samples in res/raw/ so every speaker card plays real audio even offline.
 */
class PersianTtsManager(
  private val context: Context,
  private val firebaseAiClient: FirebaseAiLogicClient? = null,
) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var tts: TextToSpeech? = null
  private var mediaPlayer: MediaPlayer? = null
  private var activeSynthJob: Job? = null
  private var selfTestJob: Job? = null
  private var requestedEnginePackage: String = ""

  private val diagnosticsRecorder = TtsDiagnosticsRecorder()
  val telemetry: StateFlow<TtsRuntimeTelemetry> = diagnosticsRecorder.telemetry
  val diagnosticEvents: StateFlow<List<TtsDiagnosticEvent>> = diagnosticsRecorder.events
  val selfTestReport: StateFlow<TtsSelfTestReport> = diagnosticsRecorder.selfTestReport

  private val audioManager: AudioManager? =
    runCatching { context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
      .getOrNull()
  private var audioFocusRequest: AudioFocusRequest? = null
  private var hasAudioFocus: Boolean = false
  private var pausedByAudioFocus: Boolean = false
  private var duckedByAudioFocus: Boolean = false

  private val audioFocusChangeListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      scope.launch {
        handleAudioFocusChange(focusChange)
      }
    }

  private fun handleAudioFocusChange(focusChange: Int) {
    val label = TtsDiagnosticsRecorder.describeAudioFocusChange(focusChange)
    diagnosticsRecorder.updateTelemetry { it.copy(lastAudioFocusChangeLabel = label) }

    when (focusChange) {
      AudioManager.AUDIOFOCUS_LOSS -> {
        pausedByAudioFocus = false
        duckedByAudioFocus = false
        diagnosticsRecorder.updateTelemetry {
          it.copy(
            pausedByAudioFocus = false,
            audioFocusLossCount = it.audioFocusLossCount + 1,
          )
        }
        diagnosticsRecorder.recordEvent(
          category = TtsDiagnosticCategory.AUDIO_FOCUS,
          titleFa = "ازدست‌رفتن دائم فوکوس صدا",
          detailFa = "$label — پخش متوقف و فوکوس آزاد شد.",
          isSuccess = true,
        )
        stopInternal(keepFeedback = true, preserveSessionResources = false)
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
        diagnosticsRecorder.updateTelemetry {
          it.copy(audioFocusTransientLossCount = it.audioFocusTransientLossCount + 1)
        }
        if (_playbackStatus.value == TtsPlaybackStatus.SPEAKING ||
          _playbackStatus.value == TtsPlaybackStatus.LOADING
        ) {
          pausedByAudioFocus = true
          diagnosticsRecorder.updateTelemetry { it.copy(pausedByAudioFocus = true) }
          diagnosticsRecorder.recordEvent(
            category = TtsDiagnosticCategory.AUDIO_FOCUS,
            titleFa = "وقفه موقت فوکوس صدا (Pause خودکار)",
            detailFa = "$label — پخش به‌صورت موقت مکث شد تا پس از پایان رویداد ادامه یابد.",
            isSuccess = true,
          )
          pause()
        } else {
          diagnosticsRecorder.recordEvent(
            category = TtsDiagnosticCategory.AUDIO_FOCUS,
            titleFa = "رویداد وقفه موقت فوکوس",
            detailFa = label,
            isSuccess = true,
          )
        }
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        duckedByAudioFocus = true
        runCatching {
          mediaPlayer?.setVolume(
            (lastVolume * 0.3f).coerceAtLeast(0.1f),
            (lastVolume * 0.3f).coerceAtLeast(0.1f),
          )
        }
        diagnosticsRecorder.recordEvent(
          category = TtsDiagnosticCategory.AUDIO_FOCUS,
          titleFa = "کاهش موقت صدای دستیار (Ducking)",
          detailFa = "$label — بلندی صدا موقتاً کاهش یافت.",
          isSuccess = true,
        )
      }
      AudioManager.AUDIOFOCUS_GAIN -> {
        if (duckedByAudioFocus) {
          duckedByAudioFocus = false
          runCatching { mediaPlayer?.setVolume(lastVolume, lastVolume) }
        }
        if (pausedByAudioFocus && _playbackStatus.value == TtsPlaybackStatus.PAUSED) {
          pausedByAudioFocus = false
          diagnosticsRecorder.updateTelemetry {
            it.copy(
              pausedByAudioFocus = false,
              hasAudioFocus = true,
              audioFocusGainRecoveryCount = it.audioFocusGainRecoveryCount + 1,
            )
          }
          diagnosticsRecorder.recordEvent(
            category = TtsDiagnosticCategory.AUDIO_FOCUS,
            titleFa = "بازگشت فوکوس و ادامه خودکار پخش",
            detailFa = "$label — پخش از ادامه متن ازسر گرفته شد.",
            isSuccess = true,
          )
          resume()
        } else {
          diagnosticsRecorder.updateTelemetry {
            it.copy(
              pausedByAudioFocus = false,
              audioFocusGainRecoveryCount = it.audioFocusGainRecoveryCount + 1,
            )
          }
          diagnosticsRecorder.recordEvent(
            category = TtsDiagnosticCategory.AUDIO_FOCUS,
            titleFa = "دریافت مجدد فوکوس صدا",
            detailFa = label,
            isSuccess = true,
          )
        }
      }
    }
  }

  private val _diagnostics =
    MutableStateFlow(
      TtsDiagnostics(
        activePlaybackSource = VoicePlaybackSource.BUNDLED_OFFLINE,
        isAnyPersianAudioReady = true,
      )
    )
  val diagnostics: StateFlow<TtsDiagnostics> = _diagnostics.asStateFlow()

  private val _playbackStatus = MutableStateFlow(TtsPlaybackStatus.IDLE)
  val playbackStatus: StateFlow<TtsPlaybackStatus> = _playbackStatus.asStateFlow()

  private val _unavailableFeedback = MutableStateFlow<String?>(null)
  val unavailableFeedback: StateFlow<String?> = _unavailableFeedback.asStateFlow()

  private val _previewingProfileId = MutableStateFlow<String?>(null)
  val previewingProfileId: StateFlow<String?> = _previewingProfileId.asStateFlow()

  private val _activeUtteranceTag = MutableStateFlow<String?>(null)
  val activeUtteranceTag: StateFlow<String?> = _activeUtteranceTag.asStateFlow()

  private val _activeSpeakerLabel = MutableStateFlow("")
  val activeSpeakerLabel: StateFlow<String> = _activeSpeakerLabel.asStateFlow()

  private val _activePreviewText = MutableStateFlow("")
  val activePreviewText: StateFlow<String> = _activePreviewText.asStateFlow()

  private var activeChunks: List<String> = emptyList()
  private var currentChunkIndex: Int = 0
  private var lastProfile: VoiceProfile? = null
  private var lastSpeed: Float = 1.0f
  private var lastVolume: Float = 1.0f
  private var utteranceSessionId: Int = 0
  private var usingMediaPlayerSession: Boolean = false

  private val voiceCacheDir: File
    get() = File(context.cacheDir, "voice_tts_cache").apply { if (!exists()) mkdirs() }

  init {
    initializeEngine("")
  }

  fun initializeEngine(preferredPackage: String) {
    val normalized = preferredPackage.trim()
    if (tts != null && requestedEnginePackage == normalized && _diagnostics.value.isInitialized) {
      return
    }
    requestedEnginePackage = normalized
    stop()
    tts?.shutdown()
    tts = null

    val listener =
      TextToSpeech.OnInitListener { status ->
        val engine = tts ?: return@OnInitListener
        diagnosticsRecorder.updateTelemetry { it.copy(ttsInitStatusCode = status) }
        if (status != TextToSpeech.SUCCESS) {
          diagnosticsRecorder.recordEvent(
            category = TtsDiagnosticCategory.LOCALE_INIT,
            titleFa = "خطا در راه‌اندازی موتور TTS سیستم",
            detailFa = "کد وضعیت OnInitListener = $status؛ استفاده از لایه پشتیبان فارسی",
            isSuccess = false,
          )
          _diagnostics.value =
            TtsDiagnostics(
              isInitialized = true,
              isPersianSupported = false,
              activePlaybackSource =
                if (firebaseAiClient != null) VoicePlaybackSource.CLOUD_GEMINI
                else VoicePlaybackSource.BUNDLED_OFFLINE,
              isAnyPersianAudioReady = true,
              statusNoteFa =
                "موتور گفتار گوشی آماده نبود؛ صدای فارسی ابری و صدای داخلی برنامه فعال هستند.",
            )
          return@OnInitListener
        }

        val speechUsage =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioAttributes.USAGE_ASSISTANT
          } else {
            AudioAttributes.USAGE_MEDIA
          }
        engine.setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(speechUsage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        )

        engine.setOnUtteranceProgressListener(
          object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
              if (utteranceId == null) return
              val parts = utteranceId.split("_")
              val session = parts.getOrNull(1)?.toIntOrNull()
              val index = parts.getOrNull(2)?.toIntOrNull()
              scope.launch {
                if (!usingMediaPlayerSession && session == utteranceSessionId && index != null) {
                  val nextIndex = index + 1
                  if (nextIndex < activeChunks.size && _playbackStatus.value == TtsPlaybackStatus.SPEAKING) {
                    currentChunkIndex = nextIndex
                    speakCurrentChunk()
                  } else if (nextIndex >= activeChunks.size) {
                    finishPlaybackToIdle()
                  }
                }
              }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
              val session = utteranceId?.split("_")?.getOrNull(1)?.toIntOrNull()
              scope.launch {
                if (!usingMediaPlayerSession && (session == null || session == utteranceSessionId)) {
                  finishPlaybackToIdle()
                }
              }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
              val session = utteranceId?.split("_")?.getOrNull(1)?.toIntOrNull()
              scope.launch {
                if (!usingMediaPlayerSession && (session == null || session == utteranceSessionId)) {
                  finishPlaybackToIdle()
                }
              }
            }
          }
        )

        refreshDiagnostics(engine)
      }

    tts =
      if (normalized.isNotEmpty()) {
        TextToSpeech(context.applicationContext, listener, normalized)
      } else {
        TextToSpeech(context.applicationContext, listener)
      }
  }

  private fun refreshDiagnostics(engine: TextToSpeech) {
    val persianIr = Locale.forLanguageTag("fa-IR")
    val persianGeneric = Locale.forLanguageTag("fa")
    val langResultIr = engine.isLanguageAvailable(persianIr)
    val langResultFa = engine.isLanguageAvailable(persianGeneric)
    val persianVoices =
      try {
        engine.voices.orEmpty().filter {
          it.locale.language.equals("fa", ignoreCase = true)
        }
      } catch (_: Exception) {
        emptyList()
      }

    val supported =
      langResultIr >= TextToSpeech.LANG_AVAILABLE ||
        langResultFa >= TextToSpeech.LANG_AVAILABLE ||
        persianVoices.isNotEmpty()

    val chosenLocale =
      if (supported) {
        if (TtsDiagnosticsRecorder.isLanguageCodeSupported(langResultIr)) persianIr
        else persianGeneric
      } else {
        null
      }

    if (chosenLocale != null) {
      engine.language = chosenLocale
    }

    val installedEngines =
      engine.engines.orEmpty().map {
        InstalledTtsEngine(packageName = it.name, label = it.label)
      }
    val defaultPkg = engine.defaultEngine.orEmpty()
    val activePkg = requestedEnginePackage.ifBlank { defaultPkg }
    val activeLabel =
      installedEngines.firstOrNull { it.packageName == activePkg }?.label ?: activePkg

    val hasFemale =
      persianVoices.any { it.name.contains("female", true) || it.name.contains("-f-", true) }
    val hasMale =
      persianVoices.any { it.name.contains("male", true) || it.name.contains("-m-", true) }

    val activeSource =
      when {
        supported -> VoicePlaybackSource.SYSTEM_TTS
        firebaseAiClient != null -> VoicePlaybackSource.CLOUD_GEMINI
        else -> VoicePlaybackSource.BUNDLED_OFFLINE
      }

    val note =
      when {
        !supported ->
          "بسته فارسی روی TTS گوشی نصب نیست؛ اما صدای ابری فارسی (Gemini) و صدای داخلی آفلاین برنامه برای هر ۸ گوینده فعال است."
        persianVoices.size > 1 ->
          "موتور گفتار فارسی گوشی فعال است (${persianVoices.size} صدای فارسی شناسایی شد؛ ۸ گوینده زن و مرد آماده هستند)."
        else ->
          "موتور گفتار فارسی گوشی فعال است؛ ۸ گوینده زن و مرد با تنظیم دقیق زیر و بم و سرعت اختصاصی اجرا می‌شوند."
      }

    val resolvedVoiceName =
      runCatching { engine.voice?.name.orEmpty() }.getOrDefault("")
    val resolvedLocaleTag =
      chosenLocale?.toLanguageTag()
        ?: runCatching { engine.voice?.locale?.toLanguageTag().orEmpty() }.getOrDefault("")

    diagnosticsRecorder.updateTelemetry {
      it.copy(
        faIrAvailabilityCode = langResultIr,
        faGenericAvailabilityCode = langResultFa,
        resolvedLocaleTag = resolvedLocaleTag,
        activeSystemVoiceName = resolvedVoiceName,
      )
    }
    diagnosticsRecorder.recordEvent(
      category = TtsDiagnosticCategory.LOCALE_INIT,
      titleFa = if (supported) "زبان فارسی در موتور TTS تأیید شد" else "بسته فارسی TTS روی دستگاه یافت نشد",
      detailFa =
        "fa-IR=${TtsDiagnosticsRecorder.describeLanguageAvailability(langResultIr)} | fa=${TtsDiagnosticsRecorder.describeLanguageAvailability(langResultFa)} | موتور=${activeLabel.ifBlank { "پیش‌فرض" }} | صداهای فارسی=${persianVoices.size}",
      isSuccess = supported,
    )

    _diagnostics.value =
      TtsDiagnostics(
        isInitialized = true,
        isPersianSupported = supported,
        activeEngineLabel = activeLabel,
        activeEnginePackage = activePkg,
        installedEngines = installedEngines,
        persianVoicesCount = persianVoices.size,
        hasDistinctGenderVoices = hasFemale && hasMale,
        activePlaybackSource = activeSource,
        isAnyPersianAudioReady = true,
        statusNoteFa = note,
      )
  }

  fun clearUnavailableFeedback() {
    _unavailableFeedback.value = null
  }

  fun toggleSample(profile: VoiceProfile, speed: Float, volume: Float): Boolean {
    val activeStatus = _playbackStatus.value
    if (
      _previewingProfileId.value == profile.id &&
        (activeStatus == TtsPlaybackStatus.SPEAKING || activeStatus == TtsPlaybackStatus.LOADING)
    ) {
      stop()
      return false
    }
    return playSample(profile = profile, speed = speed, volume = volume)
  }

  fun playSample(profile: VoiceProfile, speed: Float, volume: Float): Boolean {
    return speak(
      text = profile.sampleTextFa,
      profile = profile,
      speed = speed,
      volume = volume,
      previewProfileId = profile.id,
    )
  }

  fun createInstallTtsDataIntent(): Intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)

  fun speak(
    text: String,
    profile: VoiceProfile,
    speed: Float,
    volume: Float,
    previewProfileId: String? = null,
    utteranceTag: String? = null,
  ): Boolean {
    val chunks = splitIntoSpeechChunks(text)
    if (chunks.isEmpty()) return false

    val wasActiveSession =
      _playbackStatus.value == TtsPlaybackStatus.SPEAKING ||
        _playbackStatus.value == TtsPlaybackStatus.LOADING ||
        _playbackStatus.value == TtsPlaybackStatus.PAUSED
    val previousSpeaker =
      if (wasActiveSession) {
        lastProfile?.speakerNameFa ?: _activeSpeakerLabel.value
      } else {
        ""
      }
    val previousProfileId = if (wasActiveSession) lastProfile?.id.orEmpty() else ""
    val isSwitchingSpeaker =
      wasActiveSession && previousProfileId.isNotBlank() && previousProfileId != profile.id

    // Preserve AudioFocus & Foreground Service cleanly across active transitions / speaker switches
    stopInternal(keepFeedback = false, preserveSessionResources = wasActiveSession)
    utteranceSessionId++
    val sessionId = utteranceSessionId

    lastProfile = profile
    lastSpeed = speed.coerceIn(0.6f, 1.6f)
    lastVolume = volume.coerceIn(0.2f, 1.0f)
    activeChunks = chunks
    currentChunkIndex = 0
    _previewingProfileId.value = previewProfileId
    _activeUtteranceTag.value = utteranceTag
    _activeSpeakerLabel.value = profile.speakerNameFa
    val previewSnippet = chunks.joinToString(" ").take(90)
    _activePreviewText.value = previewSnippet

    val focusAlreadyHeldBeforeSwitch = hasAudioFocus
    requestTransientAudioFocus()

    diagnosticsRecorder.updateTelemetry { current ->
      current.copy(
        currentSpeakerId = profile.id,
        currentSpeakerNameFa = profile.speakerNameFa,
        previousSpeakerNameFa =
          if (isSwitchingSpeaker) previousSpeaker else current.previousSpeakerNameFa,
        speakerSwitchCount =
          if (isSwitchingSpeaker) current.speakerSwitchCount + 1 else current.speakerSwitchCount,
        speakerSwitchFocusPreservedCount =
          if (isSwitchingSpeaker && focusAlreadyHeldBeforeSwitch && hasAudioFocus) {
            current.speakerSwitchFocusPreservedCount + 1
          } else {
            current.speakerSwitchFocusPreservedCount
          },
      )
    }

    if (isSwitchingSpeaker) {
      val preservedFocus = focusAlreadyHeldBeforeSwitch && hasAudioFocus
      diagnosticsRecorder.recordEvent(
        category = TtsDiagnosticCategory.SPEAKER_SWITCH,
        titleFa = "تغییر گوینده از «$previousSpeaker» به «${profile.speakerNameFa}»",
        detailFa =
          if (preservedFocus) {
            "فوکوس صدا و سرویس پیش‌زمینه بدون قطع یا تداخل حفظ شدند (Pitch=${profile.pitchMultiplier})."
          } else {
            "تغییر گوینده انجام شد و فوکوس صدا درخواست گردید."
          },
        isSuccess = hasAudioFocus,
      )
    }

    ZirakTtsService.startOrSync(context, profile.speakerNameFa, previewSnippet)
    diagnosticsRecorder.recordEvent(
      category = TtsDiagnosticCategory.FOREGROUND_SERVICE,
      titleFa = "همگام‌سازی سرویس پیش‌زمینه برای «${profile.speakerNameFa}»",
      detailFa =
        "Bound=${ZirakTtsServiceBus.state.value.isBound} • Foreground=${ZirakTtsServiceBus.state.value.isForegroundRunning}",
      isSuccess = true,
    )

    val engine = tts
    if (engine != null && _diagnostics.value.isInitialized && _diagnostics.value.isPersianSupported) {
      usingMediaPlayerSession = false
      _diagnostics.value =
        _diagnostics.value.copy(activePlaybackSource = VoicePlaybackSource.SYSTEM_TTS)
      applyVoiceTuning(engine, profile, lastSpeed)
      _playbackStatus.value = TtsPlaybackStatus.SPEAKING
      speakCurrentChunk()
      return true
    }

    startMediaPlayerFallbackSession(chunks = chunks, profile = profile, sessionId = sessionId)
    return true
  }

  private fun startMediaPlayerFallbackSession(
    chunks: List<String>,
    profile: VoiceProfile,
    sessionId: Int,
  ) {
    usingMediaPlayerSession = true
    val speechText = chunks.joinToString(" ").take(450)
    _playbackStatus.value = TtsPlaybackStatus.LOADING
    activeSynthJob?.cancel()
    activeSynthJob =
      scope.launch {
        val cloudFile =
          if (firebaseAiClient != null) {
            runCatching { getOrSynthesizeCloudWav(speechText, profile) }.getOrNull()
          } else {
            null
          }

        if (sessionId != utteranceSessionId) return@launch

        if (cloudFile != null && cloudFile.exists() && cloudFile.length() > 44L) {
          val playedCloud = playFileWithMediaPlayer(cloudFile, profile, sessionId)
          if (playedCloud) {
            _diagnostics.value =
              _diagnostics.value.copy(activePlaybackSource = VoicePlaybackSource.CLOUD_GEMINI)
            return@launch
          }
        }

        val playedBundled = playBundledRawSample(profile, sessionId)
        if (playedBundled) {
          _diagnostics.value =
            _diagnostics.value.copy(activePlaybackSource = VoicePlaybackSource.BUNDLED_OFFLINE)
        } else {
          finishPlaybackToIdle()
          _unavailableFeedback.value =
            "پخش صوت در این دستگاه با خطا مواجه شد. وضعیت صدای رسانه گوشی را بررسی کنید."
        }
      }
  }

  private suspend fun getOrSynthesizeCloudWav(text: String, profile: VoiceProfile): File? =
    withContext(Dispatchers.IO) {
      val hash = sha256Hex("${profile.id}|$text").take(24)
      val cacheFile = File(voiceCacheDir, "voice_${profile.id}_$hash.wav")
      if (cacheFile.exists() && cacheFile.length() > 44L) {
        return@withContext cacheFile
      }
      val client = firebaseAiClient ?: return@withContext null
      val bytes = client.synthesizePersianSpeech(text = text, geminiVoiceName = profile.geminiVoiceName)
      if (bytes.size <= 44) return@withContext null
      cacheFile.writeBytes(bytes)
      cacheFile
    }

  private fun playFileWithMediaPlayer(file: File, profile: VoiceProfile, sessionId: Int): Boolean {
    return try {
      releaseMediaPlayerOnly()
      val player =
        MediaPlayer().apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          setDataSource(file.absolutePath)
          prepare()
          applyPlayerParams(this, profile)
          setOnCompletionListener {
            scope.launch {
              if (sessionId == utteranceSessionId) {
                releaseMediaPlayerOnly()
                finishPlaybackToIdle()
              }
            }
          }
          setOnErrorListener { _, _, _ ->
            scope.launch {
              if (sessionId == utteranceSessionId) {
                releaseMediaPlayerOnly()
                finishPlaybackToIdle()
              }
            }
            true
          }
          if (!pausedByAudioFocus) {
            start()
          }
        }
      mediaPlayer = player
      _playbackStatus.value =
        if (pausedByAudioFocus) TtsPlaybackStatus.PAUSED else TtsPlaybackStatus.SPEAKING
      true
    } catch (_: Exception) {
      releaseMediaPlayerOnly()
      false
    }
  }

  private fun playBundledRawSample(profile: VoiceProfile, sessionId: Int): Boolean {
    val resId =
      context.resources.getIdentifier(profile.bundledSampleFileKey, "raw", context.packageName)
    if (resId == 0) return false
    return try {
      releaseMediaPlayerOnly()
      val player =
        MediaPlayer().apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          context.resources.openRawResourceFd(resId).use { afd ->
            setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
          }
          prepare()
          applyPlayerParams(this, profile)
          setOnCompletionListener {
            scope.launch {
              if (sessionId == utteranceSessionId) {
                releaseMediaPlayerOnly()
                finishPlaybackToIdle()
              }
            }
          }
          setOnErrorListener { _, _, _ ->
            scope.launch {
              if (sessionId == utteranceSessionId) {
                releaseMediaPlayerOnly()
                finishPlaybackToIdle()
              }
            }
            true
          }
          if (!pausedByAudioFocus) {
            start()
          }
        }
      mediaPlayer = player
      _playbackStatus.value =
        if (pausedByAudioFocus) TtsPlaybackStatus.PAUSED else TtsPlaybackStatus.SPEAKING
      true
    } catch (_: Exception) {
      releaseMediaPlayerOnly()
      false
    }
  }

  private fun applyPlayerParams(player: MediaPlayer, profile: VoiceProfile) {
    player.setVolume(lastVolume, lastVolume)
    val speed = (lastSpeed * profile.rateMultiplier).coerceIn(0.65f, 1.55f)
    if (kotlin.math.abs(speed - 1.0f) > 0.03f) {
      runCatching {
        player.playbackParams = PlaybackParams().setSpeed(speed)
      }
      if (pausedByAudioFocus && runCatching { player.isPlaying }.getOrDefault(false)) {
        runCatching { player.pause() }
      }
    }
  }

  fun pause() {
    if (usingMediaPlayerSession) {
      val player = mediaPlayer
      if (player != null && player.isPlaying) {
        runCatching { player.pause() }
        _playbackStatus.value = TtsPlaybackStatus.PAUSED
      } else if (_playbackStatus.value == TtsPlaybackStatus.LOADING ||
        _playbackStatus.value == TtsPlaybackStatus.SPEAKING
      ) {
        _playbackStatus.value = TtsPlaybackStatus.PAUSED
      }
      return
    }
    if (_playbackStatus.value == TtsPlaybackStatus.SPEAKING ||
      _playbackStatus.value == TtsPlaybackStatus.LOADING
    ) {
      tts?.stop()
      _playbackStatus.value = TtsPlaybackStatus.PAUSED
    }
  }

  fun resume() {
    if (_playbackStatus.value != TtsPlaybackStatus.PAUSED) return
    pausedByAudioFocus = false
    requestTransientAudioFocus()
    if (usingMediaPlayerSession) {
      val player = mediaPlayer
      if (player != null) {
        runCatching {
          player.start()
          _playbackStatus.value = TtsPlaybackStatus.SPEAKING
        }.onFailure {
          finishPlaybackToIdle()
        }
      }
      return
    }

    if (currentChunkIndex < activeChunks.size) {
      val engine = tts ?: return
      val profile = lastProfile
      if (profile != null) {
        applyVoiceTuning(engine, profile, lastSpeed)
      }
      _playbackStatus.value = TtsPlaybackStatus.SPEAKING
      speakCurrentChunk()
    }
  }

  fun stop() {
    selfTestJob?.cancel()
    selfTestJob = null
    if (diagnosticsRecorder.selfTestReport.value.isRunning) {
      diagnosticsRecorder.updateSelfTestReport {
        it.copy(
          isRunning = false,
          phase = TtsSelfTestPhase.IDLE,
          summaryFa = "تست توسط کاربر متوقف شد.",
        )
      }
    }
    stopInternal(keepFeedback = true, preserveSessionResources = false)
  }

  private fun stopInternal(keepFeedback: Boolean, preserveSessionResources: Boolean = false) {
    utteranceSessionId++
    pausedByAudioFocus = false
    duckedByAudioFocus = false
    activeSynthJob?.cancel()
    activeSynthJob = null
    tts?.stop()
    releaseMediaPlayerOnly()
    if (!preserveSessionResources) {
      abandonAudioFocus()
      ZirakTtsService.stopForegroundIfRunning(context)
    }
    activeChunks = emptyList()
    currentChunkIndex = 0
    _playbackStatus.value =
      if (preserveSessionResources) TtsPlaybackStatus.LOADING else TtsPlaybackStatus.IDLE
    if (!preserveSessionResources) {
      _previewingProfileId.value = null
      _activeUtteranceTag.value = null
      _activePreviewText.value = ""
    }
    if (!keepFeedback) {
      _unavailableFeedback.value = null
    }
    diagnosticsRecorder.updateTelemetry { it.copy(pausedByAudioFocus = false) }
  }

  private fun finishPlaybackToIdle() {
    pausedByAudioFocus = false
    duckedByAudioFocus = false
    abandonAudioFocus()
    activeChunks = emptyList()
    currentChunkIndex = 0
    _playbackStatus.value = TtsPlaybackStatus.IDLE
    _previewingProfileId.value = null
    _activeUtteranceTag.value = null
    _activePreviewText.value = ""
    diagnosticsRecorder.updateTelemetry { it.copy(pausedByAudioFocus = false) }
    ZirakTtsService.stopForegroundIfRunning(context)
  }

  private fun requestTransientAudioFocus() {
    val manager = audioManager
    if (manager == null) {
      diagnosticsRecorder.updateTelemetry {
        it.copy(
          hasAudioFocus = false,
          lastAudioFocusResultLabel = "AudioManager در دسترس نیست",
        )
      }
      return
    }
    if (hasAudioFocus) return
    val resultCode =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val attrs =
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val req =
          AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(audioFocusChangeListener)
            .build()
        audioFocusRequest = req
        manager.requestAudioFocus(req)
      } else {
        @Suppress("DEPRECATION")
        manager.requestAudioFocus(
          audioFocusChangeListener,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
        )
      }
    val granted = resultCode == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    hasAudioFocus = granted
    val resultLabel =
      when (resultCode) {
        AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> "AUDIOFOCUS_REQUEST_GRANTED"
        AudioManager.AUDIOFOCUS_REQUEST_FAILED -> "AUDIOFOCUS_REQUEST_FAILED"
        AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> "AUDIOFOCUS_REQUEST_DELAYED"
        else -> "CODE($resultCode)"
      }
    diagnosticsRecorder.updateTelemetry {
      it.copy(
        hasAudioFocus = granted,
        lastAudioFocusResultLabel = resultLabel,
        audioFocusGrantCount = if (granted) it.audioFocusGrantCount + 1 else it.audioFocusGrantCount,
      )
    }
    diagnosticsRecorder.recordEvent(
      category = TtsDiagnosticCategory.AUDIO_FOCUS,
      titleFa = if (granted) "فوکوس صدا با موفقیت دریافت شد" else "درخواست فوکوس صدا رد شد",
      detailFa = "$resultLabel (AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK / USAGE_ASSISTANT)",
      isSuccess = granted,
    )
  }

  private fun abandonAudioFocus() {
    if (!hasAudioFocus) return
    val manager = audioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
      audioFocusRequest = null
    } else {
      @Suppress("DEPRECATION")
      manager.abandonAudioFocus(audioFocusChangeListener)
    }
    hasAudioFocus = false
    diagnosticsRecorder.updateTelemetry {
      it.copy(
        hasAudioFocus = false,
        audioFocusAbandonCount = it.audioFocusAbandonCount + 1,
        lastAudioFocusResultLabel = "آزادشده (Abandoned)",
      )
    }
    diagnosticsRecorder.recordEvent(
      category = TtsDiagnosticCategory.AUDIO_FOCUS,
      titleFa = "فوکوس صدا آزاد شد",
      detailFa = "پایان پخش و رهاسازی منابع صوتی سیستم",
      isSuccess = true,
    )
  }

  private fun releaseMediaPlayerOnly() {
    val player = mediaPlayer ?: return
    mediaPlayer = null
    runCatching {
      if (player.isPlaying) player.stop()
    }
    runCatching { player.release() }
  }

  private fun speakCurrentChunk() {
    val engine = tts
    if (engine == null) {
      val fallbackProfile = lastProfile
      if (fallbackProfile != null && activeChunks.isNotEmpty()) {
        startMediaPlayerFallbackSession(activeChunks, fallbackProfile, utteranceSessionId)
      } else {
        finishPlaybackToIdle()
      }
      return
    }
    if (currentChunkIndex >= activeChunks.size) {
      finishPlaybackToIdle()
      return
    }
    val chunk = activeChunks[currentChunkIndex]
    val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, lastVolume) }
    val utteranceId = "zirak_${utteranceSessionId}_$currentChunkIndex"
    val speakResult = engine.speak(chunk, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    if (speakResult != TextToSpeech.SUCCESS) {
      diagnosticsRecorder.recordEvent(
        category = TtsDiagnosticCategory.LOCALE_INIT,
        titleFa = "پخش مستقیم سیستم ناموفق بود؛ جابه‌جایی به لایه پشتیبان",
        detailFa = "TextToSpeech.speak بازگشت=$speakResult؛ استفاده از پخش ابری یا آفلاین.",
        isSuccess = false,
      )
      val fallbackProfile = lastProfile
      val remainingChunks = activeChunks.drop(currentChunkIndex)
      if (fallbackProfile != null && remainingChunks.isNotEmpty()) {
        startMediaPlayerFallbackSession(remainingChunks, fallbackProfile, utteranceSessionId)
      } else {
        finishPlaybackToIdle()
      }
    }
  }

  private fun applyVoiceTuning(engine: TextToSpeech, profile: VoiceProfile, userSpeed: Float) {
    try {
      val persianVoices =
        engine.voices.orEmpty().filter { it.locale.language.equals("fa", ignoreCase = true) }
      val genderMatched =
        persianVoices.filter { voice ->
          val name = voice.name.lowercase(Locale.ROOT)
          when (profile.gender) {
            VoiceGender.FEMALE ->
              name.contains("female") || name.contains("-f-") || name.contains("fad") || name.contains("fah")
            VoiceGender.MALE ->
              name.contains("male") ||
                name.contains("-m-") ||
                name.contains("amir") ||
                name.contains("gyro") ||
                name.contains("ganji")
          }
        }
      val keywordMatched =
        persianVoices.firstOrNull { voice ->
          val name = voice.name.lowercase(Locale.ROOT)
          profile.voiceMatchKeywords.any { kw -> name.contains(kw.lowercase(Locale.ROOT)) }
        }
      val chosenVoice: Voice? =
        keywordMatched
          ?: if (genderMatched.isNotEmpty()) {
            genderMatched[profile.genderSlotIndex % genderMatched.size]
          } else if (persianVoices.isNotEmpty()) {
            persianVoices[profile.genderSlotIndex % persianVoices.size]
          } else {
            null
          }
      if (chosenVoice != null) {
        engine.voice = chosenVoice
        diagnosticsRecorder.updateTelemetry { it.copy(activeSystemVoiceName = chosenVoice.name) }
      }
    } catch (_: Exception) {
      // Fallback safely to locale + pitch/rate tuning
    }

    engine.setPitch(profile.pitchMultiplier.coerceIn(0.6f, 1.5f))
    engine.setSpeechRate((userSpeed * profile.rateMultiplier).coerceIn(0.5f, 1.8f))
  }

  fun recheckPersianLocale() {
    val engine = tts
    if (engine != null && _diagnostics.value.isInitialized) {
      refreshDiagnostics(engine)
    } else {
      initializeEngine(requestedEnginePackage)
    }
  }

  fun clearDiagnosticEvents() {
    diagnosticsRecorder.clearEvents()
  }

  fun simulateTransientFocusLossAndRecovery(speed: Float = lastSpeed, volume: Float = lastVolume) {
    scope.launch {
      val wasIdle = _playbackStatus.value == TtsPlaybackStatus.IDLE
      if (wasIdle) {
        val speaker = lastProfile ?: PersianVoiceProfiles.all.first()
        speak(
          text = "آزمون کنترل وقفه و بازگشت فوکوس صدا در سرویس پیش‌زمینه دستیار زرنگ.",
          profile = speaker,
          speed = speed,
          volume = volume,
          previewProfileId = speaker.id,
          utteranceTag = "diag_focus_test",
        )
        delay(900L)
      }
      handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
      delay(1100L)
      handleAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
    }
  }

  fun runSelfTest(speed: Float, volume: Float) {
    selfTestJob?.cancel()
    val speakerOne = PersianVoiceProfiles.femaleVoices.first()
    val speakerTwo = PersianVoiceProfiles.maleVoices.first()

    selfTestJob =
      scope.launch {
        diagnosticsRecorder.updateSelfTestReport {
          TtsSelfTestReport(
            phase = TtsSelfTestPhase.CHECKING_LOCALE,
            isRunning = true,
            summaryFa = "در حال بررسی زبان فارسی و اتصال سرویس پیش‌زمینه...",
          )
        }

        recheckPersianLocale()
        repeat(15) {
          if (_diagnostics.value.isInitialized) return@repeat
          delay(100L)
        }

        val currentTelemetry = telemetry.value
        val localeOk =
          _diagnostics.value.isPersianSupported ||
            TtsDiagnosticsRecorder.isLanguageCodeSupported(currentTelemetry.faIrAvailabilityCode) ||
            TtsDiagnosticsRecorder.isLanguageCodeSupported(currentTelemetry.faGenericAvailabilityCode)
        val boundOk = ZirakTtsServiceBus.state.value.isBound

        diagnosticsRecorder.updateSelfTestReport {
          it.copy(
            phase = TtsSelfTestPhase.SPEAKING_FIRST_SPEAKER,
            persianLocalePassed = localeOk,
            serviceBoundPassed = boundOk,
            summaryFa = "شروع پخش گوینده اول (${speakerOne.speakerNameFa}) و بررسی ارتقای سرویس پیش‌زمینه...",
          )
        }

        val baselineFocusPreservedCount = telemetry.value.speakerSwitchFocusPreservedCount
        speak(
          text = "تست مرحله اول با صدای ${speakerOne.speakerNameFa} برای بررسی سرویس پیش‌زمینه و زبان فارسی.",
          profile = speakerOne,
          speed = speed,
          volume = volume,
          previewProfileId = speakerOne.id,
          utteranceTag = "diag_selftest_1",
        )

        var foregroundOk = false
        repeat(12) {
          delay(200L)
          if (ZirakTtsServiceBus.state.value.isForegroundRunning) {
            foregroundOk = true
            return@repeat
          }
        }
        val focusGrantedFirst = telemetry.value.hasAudioFocus

        diagnosticsRecorder.updateSelfTestReport {
          it.copy(
            phase = TtsSelfTestPhase.SWITCHING_SECOND_SPEAKER,
            foregroundPromotedPassed = foregroundOk,
            summaryFa =
              "در حال جابه‌جایی مستقیم به گوینده دوم (${speakerTwo.speakerNameFa}) بدون از دست دادن فوکوس...",
          )
        }

        speak(
          text = "اکنون گوینده به ${speakerTwo.speakerNameFa} تغییر کرد و فوکوس صدا باید بدون قطعی حفظ شده باشد.",
          profile = speakerTwo,
          speed = speed,
          volume = volume,
          previewProfileId = speakerTwo.id,
          utteranceTag = "diag_selftest_2",
        )
        delay(850L)

        val switchPreservedOk =
          focusGrantedFirst &&
            telemetry.value.hasAudioFocus &&
            telemetry.value.speakerSwitchFocusPreservedCount > baselineFocusPreservedCount

        diagnosticsRecorder.updateSelfTestReport {
          it.copy(
            phase = TtsSelfTestPhase.TESTING_FOCUS_DUCK_RECOVERY,
            speakerSwitchFocusPassed = switchPreservedOk,
            summaryFa = "در حال آزمون وقفه موقت AudioFocus و ازسرگیری خودکار...",
          )
        }

        val gainCountBefore = telemetry.value.audioFocusGainRecoveryCount
        handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        delay(350L)
        val pausedOnTransientLoss =
          _playbackStatus.value == TtsPlaybackStatus.PAUSED && telemetry.value.pausedByAudioFocus
        handleAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        delay(500L)
        val resumedAfterGain =
          pausedOnTransientLoss &&
            telemetry.value.audioFocusGainRecoveryCount > gainCountBefore &&
            (_playbackStatus.value == TtsPlaybackStatus.SPEAKING ||
              _playbackStatus.value == TtsPlaybackStatus.LOADING)

        delay(1000L)
        stopInternal(keepFeedback = true, preserveSessionResources = false)

        val summary =
          buildString {
            append(if (localeOk) "زبان فارسی TTS آماده است. " else "بسته فارسی TTS سیستم نصب نیست (لایه پشتیبان فعال است). ")
            append(if (foregroundOk && boundOk) "سرویس پیش‌زمینه بدون خطا اجرا شد. " else "وضعیت اتصال/پیش‌زمینه سرویس را بررسی کنید. ")
            append(
              if (switchPreservedOk && resumedAfterGain) {
                "جابه‌جایی گوینده و بازیابی فوکوس صدا کاملاً موفق بود."
              } else {
                "جزئیات فوکوس صدا را در فهرست رویدادهای پایین بررسی کنید."
              }
            )
          }

        diagnosticsRecorder.updateSelfTestReport {
          it.copy(
            phase = TtsSelfTestPhase.COMPLETED,
            isRunning = false,
            persianLocalePassed = localeOk,
            serviceBoundPassed = boundOk,
            foregroundPromotedPassed = foregroundOk,
            speakerSwitchFocusPassed = switchPreservedOk,
            transientFocusRecoveryPassed = resumedAfterGain,
            summaryFa = summary,
          )
        }
      }
  }

  fun release() {
    selfTestJob?.cancel()
    stopInternal(keepFeedback = true, preserveSessionResources = false)
    tts?.shutdown()
    tts = null
    scope.cancel()
  }

  private fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  companion object {
    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\(https?://[^)]+\\)")
    private val BARE_URL_REGEX = Regex("https?://\\S+")

    fun splitIntoSpeechChunks(rawText: String): List<String> {
      val cleaned =
        rawText
          .replace(MARKDOWN_LINK_REGEX, "$1")
          .replace(BARE_URL_REGEX, "")
          .replace("```", " ")
          .replace("`", "")
          .replace("**", "")
          .replace("##", "")
          .replace("#", "")
          .replace(Regex("(?m)^\\s*[-*]\\s+"), "")
          .replace(Regex("\\s{2,}"), " ")
          .trim()
      if (cleaned.isEmpty()) return emptyList()

      val rawParts = cleaned.split(Regex("(?<=[.!؟?\\n])\\s+"))
      val result = mutableListOf<String>()
      for (part in rawParts) {
        val trimmed = part.trim()
        if (trimmed.isNotEmpty()) {
          if (trimmed.length <= 240) {
            result.add(trimmed)
          } else {
            trimmed.chunked(220).forEach { result.add(it) }
          }
        }
      }
      return result
    }
  }
}
