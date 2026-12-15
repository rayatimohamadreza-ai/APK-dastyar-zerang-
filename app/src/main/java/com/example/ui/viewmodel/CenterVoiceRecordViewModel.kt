package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioRecordUiState
import com.example.audio.AudioRecordVoiceManager
import com.example.audio.LiveConversationCoordinator
import com.example.audio.PersianTtsManager
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.model.AiEngineMode
import com.example.model.AiProviderType
import com.example.model.ApiProfileUi
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsPlaybackStatus
import com.example.service.WakeWordServiceBus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CenterVoiceFabUiState(
  val isRecording: Boolean = false,
  val isSendingToGemini: Boolean = false,
  val amplitude: Float = 0f,
  val elapsedSeconds: Int = 0,
  val hasGeminiProfile: Boolean = false,
  val activeConversationId: Long? = null,
  val lastUserMessageLabel: String? = null,
  val lastReplyText: String? = null,
  val lastModelUsed: String? = null,
  val infoNotice: String? = null,
  val errorMessage: String? = null,
  val playbackStatus: TtsPlaybackStatus = TtsPlaybackStatus.IDLE,
) {
  val hasOverlayVisible: Boolean
    get() =
      isRecording ||
        isSendingToGemini ||
        lastReplyText != null ||
        errorMessage != null
}

class CenterVoiceRecordViewModel(
  private val audioRecorder: AudioRecordVoiceManager,
  private val aiRepository: AiRepository,
  private val settingsRepository: SettingsRepository,
  private val ttsManager: PersianTtsManager,
) : ViewModel() {

  private val isSendingFlow = MutableStateFlow(false)
  private val activeConversationIdFlow = MutableStateFlow<Long?>(null)
  private val lastUserLabelFlow = MutableStateFlow<String?>(null)
  private val lastReplyFlow = MutableStateFlow<String?>(null)
  private val lastModelFlow = MutableStateFlow<String?>(null)
  private val infoNoticeFlow = MutableStateFlow<String?>(null)
  private val errorFlow = MutableStateFlow<String?>(null)

  private var sendJob: Job? = null
  private var startHandoffJob: Job? = null

  private val latestSettings: StateFlow<ZirakSettingsData> =
    settingsRepository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = ZirakSettingsData(),
    )

  private val latestProfiles: StateFlow<List<ApiProfileUi>> =
    aiRepository.profilesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = emptyList(),
    )

  val uiState: StateFlow<CenterVoiceFabUiState> =
    combine(
        audioRecorder.state,
        latestProfiles,
        latestSettings,
        isSendingFlow,
        activeConversationIdFlow,
        lastUserLabelFlow,
        lastReplyFlow,
        lastModelFlow,
        infoNoticeFlow,
        errorFlow,
        ttsManager.playbackStatus,
      ) { values ->
        val rec = values[0] as AudioRecordUiState
        @Suppress("UNCHECKED_CAST")
        val profiles = values[1] as List<ApiProfileUi>
        val settings = values[2] as ZirakSettingsData
        val sending = values[3] as Boolean
        val convId = values[4] as Long?
        val userLabel = values[5] as String?
        val reply = values[6] as String?
        val model = values[7] as String?
        val notice = values[8] as String?
        val localError = values[9] as String?
        val playback = values[10] as TtsPlaybackStatus

        val hasVoiceReady =
          settings.aiEngineMode != AiEngineMode.CUSTOM_PROFILE ||
            profiles.any { it.providerType == AiProviderType.GEMINI } ||
            true

        CenterVoiceFabUiState(
          isRecording = rec.isRecording,
          isSendingToGemini = sending,
          amplitude = rec.amplitude,
          elapsedSeconds = rec.elapsedSeconds,
          hasGeminiProfile = hasVoiceReady,
          activeConversationId = convId,
          lastUserMessageLabel = userLabel,
          lastReplyText = reply,
          lastModelUsed = model,
          infoNotice = notice,
          errorMessage = localError ?: rec.errorMessage,
          playbackStatus = playback,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CenterVoiceFabUiState(hasGeminiProfile = true),
      )

  fun hasMicPermission(): Boolean = audioRecorder.hasRecordAudioPermission()

  fun startRecording() {
    if (isSendingFlow.value) return
    startHandoffJob?.cancel()
    ttsManager.stop()
    audioRecorder.clearError()
    errorFlow.value = null
    infoNoticeFlow.value = null
    LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_CENTER_VOICE, true)

    val needsWakeHandoff = WakeWordServiceBus.state.value.isListeningForWakeWord
    if (needsWakeHandoff) {
      startHandoffJob =
        viewModelScope.launch {
          delay(160L)
          val started = audioRecorder.startRecording { stopAndSendToGemini() }
          if (!started) {
            LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_CENTER_VOICE, false)
          }
        }
    } else {
      val started = audioRecorder.startRecording { stopAndSendToGemini() }
      if (!started) {
        LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_CENTER_VOICE, false)
      }
    }
  }

  fun stopAndSendToGemini() {
    startHandoffJob?.cancel()
    startHandoffJob = null
    if (!audioRecorder.state.value.isRecording || isSendingFlow.value) {
      LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_CENTER_VOICE, false)
      return
    }
    sendJob?.cancel()
    sendJob =
      viewModelScope.launch {
        isSendingFlow.value = true
        errorFlow.value = null
        infoNoticeFlow.value = null

        val clipResult = audioRecorder.stopAndGetClip()
        LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_CENTER_VOICE, false)
        val clip =
          clipResult.getOrElse { err ->
            isSendingFlow.value = false
            errorFlow.value = err.message ?: "ضبط صدا ناموفق بود."
            return@launch
          }

        try {
          val settings = latestSettings.value
          val hasCustomGeminiProfile =
            latestProfiles.value.any { it.providerType == AiProviderType.GEMINI }
          val useBuiltInAudio =
            settings.aiEngineMode != AiEngineMode.CUSTOM_PROFILE || !hasCustomGeminiProfile
          val outcome =
            aiRepository.sendVoiceMessageToGemini(
              audioFilePath = clip.filePath,
              durationMs = clip.durationMs,
              smartMemoryEnabled = settings.smartMemoryEnabled,
              useBuiltInGemini = useBuiltInAudio,
              builtInModelId = settings.builtInGeminiModelId,
              existingConversationId = activeConversationIdFlow.value,
              spokenReplyMode = settings.autoSpeakVoiceReplies,
            )
          activeConversationIdFlow.value = outcome.conversationId
          lastUserLabelFlow.value = outcome.userMessageLabel
          lastReplyFlow.value = outcome.replyText
          lastModelFlow.value = outcome.modelUsed
          infoNoticeFlow.value = outcome.notice

          if (settings.autoSpeakVoiceReplies) {
            val profile = PersianVoiceProfiles.findById(settings.selectedVoiceProfileId)
            ttsManager.speak(
              text = outcome.replyText,
              profile = profile,
              speed = settings.ttsSpeed,
              volume = settings.ttsVolume,
            )
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (e: Exception) {
          errorFlow.value = e.message ?: "ارسال پیام صوتی به Gemini با خطا مواجه شد."
        } finally {
          isSendingFlow.value = false
        }
      }
  }

  fun cancelRecording() {
    startHandoffJob?.cancel()
    startHandoffJob = null
    audioRecorder.cancelRecording()
    audioRecorder.clearError()
    LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_CENTER_VOICE, false)
    errorFlow.value = null
  }

  fun speakLastReply() {
    val text = lastReplyFlow.value ?: return
    val settings = latestSettings.value
    val profile = PersianVoiceProfiles.findById(settings.selectedVoiceProfileId)
    ttsManager.speak(
      text = text,
      profile = profile,
      speed = settings.ttsSpeed,
      volume = settings.ttsVolume,
    )
  }

  fun stopPlayback() {
    ttsManager.stop()
  }

  fun startNewVoiceThread() {
    activeConversationIdFlow.value = null
    lastUserLabelFlow.value = null
    lastReplyFlow.value = null
    lastModelFlow.value = null
    infoNoticeFlow.value = null
    errorFlow.value = null
  }

  fun dismissOverlay() {
    startHandoffJob?.cancel()
    startHandoffJob = null
    sendJob?.cancel()
    sendJob = null
    isSendingFlow.value = false
    if (uiState.value.isRecording) {
      cancelRecording()
    } else {
      LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_CENTER_VOICE, false)
    }
    ttsManager.stop()
    audioRecorder.clearError()
    lastReplyFlow.value = null
    lastUserLabelFlow.value = null
    lastModelFlow.value = null
    infoNoticeFlow.value = null
    errorFlow.value = null
  }

  override fun onCleared() {
    startHandoffJob?.cancel()
    sendJob?.cancel()
    if (audioRecorder.state.value.isRecording) {
      audioRecorder.cancelRecording()
    }
    LiveConversationCoordinator.setMicOwnerActive(MIC_OWNER_CENTER_VOICE, false)
    super.onCleared()
  }

  companion object {
    private const val MIC_OWNER_CENTER_VOICE = "center_voice_record"
  }

  class Factory(
    private val audioRecorder: AudioRecordVoiceManager,
    private val aiRepository: AiRepository,
    private val settingsRepository: SettingsRepository,
    private val ttsManager: PersianTtsManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(CenterVoiceRecordViewModel::class.java)) {
        return CenterVoiceRecordViewModel(audioRecorder, aiRepository, settingsRepository, ttsManager)
          as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
