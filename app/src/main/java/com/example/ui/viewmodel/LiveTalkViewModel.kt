package com.example.ui.viewmodel

import android.app.Application
import android.speech.SpeechRecognizer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.BargeInAudioMonitor
import com.example.audio.LiveConversationCoordinator
import com.example.audio.PersianSttManager
import com.example.audio.PersianTtsManager
import com.example.audio.SttUiState
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.data.local.ChatMessageEntity
import com.example.model.AiEngineMode
import com.example.model.ApiProfileUi
import com.example.model.KeylessPublicCatalog
import com.example.model.LiveConversationPhase
import com.example.model.PersianResponseSpeedMode
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsDiagnostics
import com.example.model.TtsPlaybackStatus
import com.example.model.VoiceProfile
import com.example.model.WakeWordMode
import com.example.model.WakeWordServiceUiState
import com.example.service.WakeWordServiceBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LiveTalkUiState(
  val phase: LiveConversationPhase = LiveConversationPhase.IDLE,
  val conversationId: Long? = null,
  val messages: List<ChatMessageEntity> = emptyList(),
  val activeProfile: ApiProfileUi? = null,
  val hasAnyProfile: Boolean = true,
  val activeModelLabel: String = "Gemini داخلی • ${com.example.model.BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL}",
  val settings: ZirakSettingsData = ZirakSettingsData(),
  val selectedVoiceProfile: VoiceProfile = PersianVoiceProfiles.all.first(),
  val sttState: SttUiState = SttUiState(),
  val ttsDiagnostics: TtsDiagnostics = TtsDiagnostics(),
  val playbackStatus: TtsPlaybackStatus = TtsPlaybackStatus.IDLE,
  val wakeWordServiceState: WakeWordServiceUiState = WakeWordServiceUiState(),
  val liveTranscriptPreview: String = "",
  val statusHintFa: String = "برای شروع گفت‌وگوی پیوسته دکمه شروع را بزنید.",
  val isBargeInHardwareActive: Boolean = false,
  val bargeInCount: Int = 0,
  val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LiveTalkViewModel(
  private val application: Application,
  private val aiRepository: AiRepository,
  private val settingsRepository: SettingsRepository,
  private val sttManager: PersianSttManager,
  private val ttsManager: PersianTtsManager,
) : ViewModel() {

  private val bargeInMonitor = BargeInAudioMonitor(application.applicationContext)

  private val phaseFlow = MutableStateFlow(LiveConversationPhase.IDLE)
  private val conversationIdFlow = MutableStateFlow<Long?>(null)
  private val liveTranscriptFlow = MutableStateFlow("")
  private val statusHintFlow =
    MutableStateFlow("برای شروع گفت‌وگوی پیوسته دکمه شروع را بزنید.")
  private val bargeInHardwareActiveFlow = MutableStateFlow(false)
  private val bargeInCountFlow = MutableStateFlow(0)
  private val errorMessageFlow = MutableStateFlow<String?>(null)

  private var loopJob: Job? = null
  private var thinkingJob: Job? = null
  private var seenSpeakingStartForCurrentReply = false

  private val messagesFlow =
    conversationIdFlow.flatMapLatest { id ->
      if (id == null) flowOf(emptyList()) else aiRepository.observeMessages(id)
    }

  val uiState: StateFlow<LiveTalkUiState> =
    combine(
        phaseFlow,
        conversationIdFlow,
        messagesFlow,
        aiRepository.profilesFlow,
        settingsRepository.settingsFlow,
        sttManager.state,
        ttsManager.diagnostics,
        ttsManager.playbackStatus,
        WakeWordServiceBus.state,
        liveTranscriptFlow,
        statusHintFlow,
        bargeInHardwareActiveFlow,
        bargeInCountFlow,
        errorMessageFlow,
      ) { values ->
        val phase = values[0] as LiveConversationPhase
        val convId = values[1] as Long?
        @Suppress("UNCHECKED_CAST")
        val msgs = values[2] as List<ChatMessageEntity>
        @Suppress("UNCHECKED_CAST")
        val profiles = values[3] as List<ApiProfileUi>
        val settings = values[4] as ZirakSettingsData
        val stt = values[5] as SttUiState
        val diag = values[6] as TtsDiagnostics
        val playback = values[7] as TtsPlaybackStatus
        val wakeState = values[8] as WakeWordServiceUiState
        val transcript = values[9] as String
        val hint = values[10] as String
        val hardwareActive = values[11] as Boolean
        val bargeCount = values[12] as Int
        val err = values[13] as String?

        val activeProfile = profiles.firstOrNull { it.isDefault } ?: profiles.firstOrNull()
        val voiceProfile = PersianVoiceProfiles.findById(settings.selectedVoiceProfileId)
        val engineMode =
          if (settings.aiEngineMode == AiEngineMode.CUSTOM_PROFILE && activeProfile == null) {
            AiEngineMode.BUILT_IN_GEMINI
          } else {
            settings.aiEngineMode
          }
        val modelLabel =
          when (engineMode) {
            AiEngineMode.BUILT_IN_GEMINI -> "Gemini داخلی • ${settings.builtInGeminiModelId}"
            AiEngineMode.KEYLESS_PUBLIC ->
              "${KeylessPublicCatalog.findChatModel(settings.keylessChatModelId).displayName} (بدون کلید)"
            AiEngineMode.CUSTOM_PROFILE ->
              activeProfile?.selectedModelId?.ifBlank { "مدل پیش‌فرض" } ?: "بدون پروفایل"
          }

        LiveTalkUiState(
          phase = phase,
          conversationId = convId,
          messages = msgs,
          activeProfile = activeProfile,
          hasAnyProfile = true,
          activeModelLabel = modelLabel,
          settings = settings,
          selectedVoiceProfile = voiceProfile,
          sttState = stt,
          ttsDiagnostics = diag,
          playbackStatus = playback,
          wakeWordServiceState = wakeState,
          liveTranscriptPreview = transcript,
          statusHintFa = hint,
          isBargeInHardwareActive = hardwareActive,
          bargeInCount = bargeCount,
          errorMessage = err,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LiveTalkUiState(),
      )

  init {
    viewModelScope.launch {
      ttsManager.playbackStatus.collect { status ->
        if (phaseFlow.value == LiveConversationPhase.SPEAKING) {
          if (status == TtsPlaybackStatus.LOADING || status == TtsPlaybackStatus.SPEAKING) {
            seenSpeakingStartForCurrentReply = true
          } else if (status == TtsPlaybackStatus.IDLE && seenSpeakingStartForCurrentReply) {
            handleTtsPlaybackCompleted()
          }
        }
      }
    }
  }

  private fun handleTtsPlaybackCompleted() {
    seenSpeakingStartForCurrentReply = false
    loopJob?.cancel()
    loopJob =
      viewModelScope.launch {
        bargeInMonitor.stopAndWait()
        bargeInHardwareActiveFlow.value = false
        if (phaseFlow.value != LiveConversationPhase.SPEAKING) return@launch
        if (uiState.value.settings.autoResumeAfterTts) {
          statusHintFlow.value = "پاسخ تمام شد؛ دوباره گوش می‌دهم..."
          delay(320L)
          if (
            phaseFlow.value != LiveConversationPhase.IDLE &&
              phaseFlow.value != LiveConversationPhase.PAUSED
          ) {
            beginListeningTurn()
          }
        } else {
          phaseFlow.value = LiveConversationPhase.PAUSED
          statusHintFlow.value = "پاسخ تمام شد؛ برای ادامه شنیدن دکمه ادامه را بزنید."
          LiveConversationCoordinator.setLiveSessionActive(false)
        }
      }
  }

  fun startLiveSession(initialFollowUpCommand: String? = null) {
    errorMessageFlow.value = null
    seenSpeakingStartForCurrentReply = false
    loopJob?.cancel()
    thinkingJob?.cancel()
    LiveConversationCoordinator.setLiveSessionActive(true)
    ttsManager.stop()
    bargeInHardwareActiveFlow.value = false

    val followUp = initialFollowUpCommand?.trim().orEmpty()
    if (followUp.isNotEmpty()) {
      bargeInMonitor.stop()
      processRecognizedTurn(followUp)
    } else {
      loopJob =
        viewModelScope.launch {
          bargeInMonitor.stopAndWait()
          beginListeningTurn()
        }
    }
  }

  fun pauseLiveSession() {
    seenSpeakingStartForCurrentReply = false
    loopJob?.cancel()
    thinkingJob?.cancel()
    sttManager.cancelListening()
    ttsManager.stop()
    bargeInMonitor.stop()
    bargeInHardwareActiveFlow.value = false
    phaseFlow.value = LiveConversationPhase.PAUSED
    statusHintFlow.value = "مکالمه زنده موقتاً متوقف شد."
    LiveConversationCoordinator.setLiveSessionActive(false)
  }

  fun resumeLiveSession() {
    errorMessageFlow.value = null
    seenSpeakingStartForCurrentReply = false
    LiveConversationCoordinator.setLiveSessionActive(true)
    loopJob?.cancel()
    loopJob =
      viewModelScope.launch {
        bargeInMonitor.stopAndWait()
        beginListeningTurn()
      }
  }

  fun stopLiveSession() {
    seenSpeakingStartForCurrentReply = false
    loopJob?.cancel()
    thinkingJob?.cancel()
    sttManager.cancelListening()
    ttsManager.stop()
    bargeInMonitor.stop()
    bargeInHardwareActiveFlow.value = false
    liveTranscriptFlow.value = ""
    phaseFlow.value = LiveConversationPhase.IDLE
    statusHintFlow.value = "مکالمه زنده پایان یافت."
    LiveConversationCoordinator.setLiveSessionActive(false)
  }

  fun interruptAndListenNow() {
    if (phaseFlow.value == LiveConversationPhase.SPEAKING) {
      bargeInCountFlow.value = bargeInCountFlow.value + 1
    }
    seenSpeakingStartForCurrentReply = false
    loopJob?.cancel()
    thinkingJob?.cancel()
    ttsManager.stop()
    LiveConversationCoordinator.setLiveSessionActive(true)
    statusHintFlow.value = "پاسخ قطع شد؛ در حال گوش دادن به شما..."
    loopJob =
      viewModelScope.launch {
        bargeInMonitor.stopAndWait()
        bargeInHardwareActiveFlow.value = false
        delay(150L)
        if (
          phaseFlow.value != LiveConversationPhase.IDLE &&
            phaseFlow.value != LiveConversationPhase.PAUSED
        ) {
          beginListeningTurn()
        }
      }
  }

  fun startNewLiveConversation() {
    stopLiveSession()
    conversationIdFlow.value = null
    errorMessageFlow.value = null
    statusHintFlow.value = "گفت‌وگوی زنده جدید آماده شروع است."
  }

  fun clearError() {
    errorMessageFlow.value = null
  }

  fun setWakeWordMode(mode: WakeWordMode) {
    viewModelScope.launch { settingsRepository.setWakeWordMode(mode) }
  }

  fun setLiveSilenceTimeoutMs(timeoutMs: Int) {
    viewModelScope.launch { settingsRepository.setLiveSilenceTimeoutMs(timeoutMs) }
  }

  fun setBargeInEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setBargeInEnabled(enabled) }
  }

  fun setBargeInSensitivity(sensitivity: Float) {
    viewModelScope.launch { settingsRepository.setBargeInSensitivity(sensitivity) }
  }

  fun setAutoResumeAfterTts(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoResumeAfterTts(enabled) }
  }

  fun setWakeWordPreference(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setWakeWordEnabled(enabled) }
  }

  private fun scheduleNextListenCycle(delayMs: Long) {
    loopJob?.cancel()
    loopJob =
      viewModelScope.launch {
        delay(delayMs)
        if (
          phaseFlow.value != LiveConversationPhase.IDLE &&
            phaseFlow.value != LiveConversationPhase.PAUSED
        ) {
          beginListeningTurn()
        }
      }
  }

  private fun beginListeningTurn() {
    val current = uiState.value
    phaseFlow.value = LiveConversationPhase.LISTENING
    liveTranscriptFlow.value = ""
    statusHintFlow.value = "بفرمایید؛ به فارسی صحبت کنید (پس از مکث کوتاه ارسال می‌شود)"

    sttManager.startListening(
      completeSilenceLengthMs = current.settings.liveSilenceTimeoutMs.toLong(),
      suppressDefaultErrorBanner = true,
      onPartialResult = { partial ->
        liveTranscriptFlow.value = partial
      },
      onError = { code, messageFa ->
        if (phaseFlow.value != LiveConversationPhase.LISTENING) return@startListening
        when (code) {
          SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
          SpeechRecognizer.ERROR_CLIENT -> {
            errorMessageFlow.value = messageFa
            pauseLiveSession()
          }
          SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
            statusHintFlow.value = "آماده‌سازی میکروفون..."
            scheduleNextListenCycle(delayMs = 900L)
          }
          SpeechRecognizer.ERROR_NO_MATCH,
          SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
            statusHintFlow.value = "صدایی شنیده نشد؛ همچنان گوش می‌دهم..."
            scheduleNextListenCycle(delayMs = 500L)
          }
          else -> {
            statusHintFlow.value = "تلاش مجدد برای شنیدن ($messageFa)..."
            scheduleNextListenCycle(delayMs = 1100L)
          }
        }
      },
      onFinalResult = { recognized ->
        if (phaseFlow.value == LiveConversationPhase.LISTENING) {
          processRecognizedTurn(recognized)
        }
      },
    )
  }

  private fun processRecognizedTurn(recognizedText: String) {
    val clean = recognizedText.trim()
    if (clean.isEmpty()) {
      scheduleNextListenCycle(delayMs = 400L)
      return
    }

    val current = uiState.value
    if (!current.hasAnyProfile) {
      errorMessageFlow.value = "برای دریافت پاسخ هوشمند، ابتدا یک پروفایل API تنظیم کنید."
      pauseLiveSession()
      return
    }

    phaseFlow.value = LiveConversationPhase.THINKING
    liveTranscriptFlow.value = clean
    statusHintFlow.value = "در حال دریافت پاسخ از هوش مصنوعی..."

    thinkingJob?.cancel()
    thinkingJob =
      viewModelScope.launch {
        val profile = current.activeProfile
        val engineMode =
          if (current.settings.aiEngineMode == AiEngineMode.CUSTOM_PROFILE && profile == null) {
            AiEngineMode.BUILT_IN_GEMINI
          } else {
            current.settings.aiEngineMode
          }
        val builtInModel = current.settings.builtInGeminiModelId
        val keylessModel = current.settings.keylessChatModelId
        val convId =
          conversationIdFlow.value
            ?: aiRepository.createConversation(
              initialTitle = "زنده: ${clean.take(34)}",
              profileId = if (engineMode == AiEngineMode.CUSTOM_PROFILE) profile?.id else null,
              modelId =
                when (engineMode) {
                  AiEngineMode.BUILT_IN_GEMINI -> builtInModel
                  AiEngineMode.KEYLESS_PUBLIC -> keylessModel
                  AiEngineMode.CUSTOM_PROFILE -> profile?.selectedModelId.orEmpty()
                },
              sessionType = "LIVE",
            )
        conversationIdFlow.value = convId

        aiRepository.addUserMessage(convId, clean, imageUri = null)

        try {
          val outcome =
            when (engineMode) {
              AiEngineMode.BUILT_IN_GEMINI -> {
                val liveSpeed =
                  if (current.settings.responseSpeedMode == PersianResponseSpeedMode.DEEP) {
                    PersianResponseSpeedMode.DEEP
                  } else {
                    PersianResponseSpeedMode.FAST
                  }
                aiRepository.sendBuiltInGeminiCompletion(
                  conversationId = convId,
                  modelId = builtInModel,
                  smartMemoryEnabled = current.settings.smartMemoryEnabled,
                  enableWebSearch = current.settings.builtInWebSearchEnabled,
                  speedMode = liveSpeed,
                  spokenReplyMode = true,
                )
              }
              AiEngineMode.KEYLESS_PUBLIC ->
                aiRepository.sendKeylessCompletion(
                  conversationId = convId,
                  modelId = keylessModel,
                  smartMemoryEnabled = current.settings.smartMemoryEnabled,
                  spokenReplyMode = true,
                )
              AiEngineMode.CUSTOM_PROFILE ->
                aiRepository.sendChatCompletion(
                  conversationId = convId,
                  activeProfileId = profile!!.id,
                  autoSelectModel = current.settings.autoSelectModelEnabled,
                  smartMemoryEnabled = current.settings.smartMemoryEnabled,
                  userText = clean,
                  hasImageAttachment = false,
                )
            }

          aiRepository.saveAssistantMessage(
            conversationId = convId,
            content = outcome.replyText,
            modelUsed = outcome.modelUsed,
            isError = false,
          )

          if (
            phaseFlow.value == LiveConversationPhase.IDLE ||
              phaseFlow.value == LiveConversationPhase.PAUSED
          ) {
            return@launch
          }

          val latestSettings = uiState.value.settings
          if (latestSettings.autoSpeakVoiceReplies) {
            phaseFlow.value = LiveConversationPhase.SPEAKING
            seenSpeakingStartForCurrentReply = false
            statusHintFlow.value =
              if (latestSettings.bargeInEnabled) {
                "در حال خواندن پاسخ (با صحبت شما فوراً قطع می‌شود)..."
              } else {
                "در حال خواندن پاسخ..."
              }

            val started =
              ttsManager.speak(
                text = outcome.replyText,
                profile = uiState.value.selectedVoiceProfile,
                speed = latestSettings.ttsSpeed,
                volume = latestSettings.ttsVolume,
              )

            if (!started) {
              if (latestSettings.autoResumeAfterTts) {
                scheduleNextListenCycle(delayMs = 600L)
              } else {
                phaseFlow.value = LiveConversationPhase.PAUSED
                LiveConversationCoordinator.setLiveSessionActive(false)
              }
            } else {
              when (ttsManager.playbackStatus.value) {
                TtsPlaybackStatus.LOADING,
                TtsPlaybackStatus.SPEAKING -> {
                  seenSpeakingStartForCurrentReply = true
                  if (latestSettings.bargeInEnabled) {
                    startBargeInMonitor(latestSettings.bargeInSensitivity)
                  }
                }
                TtsPlaybackStatus.IDLE -> handleTtsPlaybackCompleted()
                TtsPlaybackStatus.PAUSED -> Unit
              }
            }
          } else {
            statusHintFlow.value = "پاسخ متنی ثبت شد؛ دوباره گوش می‌دهم..."
            if (latestSettings.autoResumeAfterTts) {
              scheduleNextListenCycle(delayMs = 900L)
            } else {
              phaseFlow.value = LiveConversationPhase.PAUSED
              LiveConversationCoordinator.setLiveSessionActive(false)
            }
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (e: Exception) {
          bargeInMonitor.stop()
          bargeInHardwareActiveFlow.value = false
          val errModelTag =
            when (engineMode) {
              AiEngineMode.BUILT_IN_GEMINI -> "Gemini داخلی: $builtInModel"
              AiEngineMode.KEYLESS_PUBLIC -> "رایگان عمومی: $keylessModel"
              AiEngineMode.CUSTOM_PROFILE -> profile?.selectedModelId?.ifBlank { "خطا" } ?: "خطا"
            }
          aiRepository.saveAssistantMessage(
            conversationId = convId,
            content = e.message ?: "خطا در دریافت پاسخ هوش مصنوعی.",
            modelUsed = errModelTag,
            isError = true,
          )
          errorMessageFlow.value = e.message ?: "خطا در ارتباط با هوش مصنوعی."
          statusHintFlow.value = "خطا رخ داد؛ مکالمه متوقف موقت شد."
          phaseFlow.value = LiveConversationPhase.PAUSED
          LiveConversationCoordinator.setLiveSessionActive(false)
        }
      }
  }

  private fun startBargeInMonitor(sensitivity: Float) {
    bargeInMonitor.start(
      scope = viewModelScope,
      sensitivity = sensitivity,
      onMonitorStatusChanged = { active -> bargeInHardwareActiveFlow.value = active },
      onSpeechDetected = {
        viewModelScope.launch {
          if (phaseFlow.value == LiveConversationPhase.SPEAKING) {
            interruptAndListenNow()
          }
        }
      },
    )
  }

  override fun onCleared() {
    bargeInMonitor.stop()
    sttManager.cancelListening()
    ttsManager.stop()
    LiveConversationCoordinator.setLiveSessionActive(false)
    super.onCleared()
  }

  class Factory(
    private val application: Application,
    private val aiRepository: AiRepository,
    private val settingsRepository: SettingsRepository,
    private val sttManager: PersianSttManager,
    private val ttsManager: PersianTtsManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(LiveTalkViewModel::class.java)) {
        return LiveTalkViewModel(
          application = application,
          aiRepository = aiRepository,
          settingsRepository = settingsRepository,
          sttManager = sttManager,
          ttsManager = ttsManager,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
