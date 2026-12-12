package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioRecordUiState
import com.example.audio.AudioRecordVoiceManager
import com.example.audio.PersianTtsManager
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.model.AiEngineMode
import com.example.model.AiProviderType
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsPlaybackStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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

  private val latestSettings: StateFlow<ZirakSettingsData> =
    settingsRepository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = ZirakSettingsData(),
    )

  val uiState: StateFlow<CenterVoiceFabUiState> =
    combine(
        audioRecorder.state,
        aiRepository.profilesFlow,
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
        val profiles = values[1] as List<com.example.model.ApiProfileUi>
        val settings = values[2] as ZirakSettingsData
        val sending = values[3] as Boolean
        val convId = values[4] as Long?
        val userLabel = values[5] as String?
        val reply = values[6] as String?
        val model = values[7] as String?
        val notice = values[8] as String?
        val localError = values[9] as String?
        val playback = values[10] as TtsPlaybackStatus

        CenterVoiceFabUiState(
          isRecording = rec.isRecording,
          isSendingToGemini = sending,
          amplitude = rec.amplitude,
          elapsedSeconds = rec.elapsedSeconds,
          hasGeminiProfile =
            settings.aiEngineMode != AiEngineMode.CUSTOM_PROFILE ||
              profiles.any { it.providerType == AiProviderType.GEMINI },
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
        initialValue = CenterVoiceFabUiState(),
      )

  fun hasMicPermission(): Boolean = audioRecorder.hasRecordAudioPermission()

  fun startRecording() {
    if (isSendingFlow.value) return
    ttsManager.stop()
    audioRecorder.clearError()
    errorFlow.value = null
    infoNoticeFlow.value = null
    audioRecorder.startRecording {
      // Automatically stop and send if the 60s cap is reached
      stopAndSendToGemini()
    }
  }

  fun stopAndSendToGemini() {
    if (!audioRecorder.state.value.isRecording || isSendingFlow.value) return
    sendJob?.cancel()
    sendJob =
      viewModelScope.launch {
        isSendingFlow.value = true
        errorFlow.value = null
        infoNoticeFlow.value = null

        val clipResult = audioRecorder.stopAndGetClip()
        val clip =
          clipResult.getOrElse { err ->
            isSendingFlow.value = false
            errorFlow.value = err.message ?: "ضبط صدا ناموفق بود."
            return@launch
          }

        try {
          val settings = latestSettings.value
          val useBuiltInAudio = settings.aiEngineMode != AiEngineMode.CUSTOM_PROFILE
          val outcome =
            aiRepository.sendVoiceMessageToGemini(
              audioFilePath = clip.filePath,
              durationMs = clip.durationMs,
              smartMemoryEnabled = settings.smartMemoryEnabled,
              useBuiltInGemini = useBuiltInAudio,
              builtInModelId = settings.builtInGeminiModelId,
              existingConversationId = activeConversationIdFlow.value,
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
    audioRecorder.cancelRecording()
    audioRecorder.clearError()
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
    sendJob?.cancel()
    sendJob = null
    isSendingFlow.value = false
    if (uiState.value.isRecording) {
      cancelRecording()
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
    sendJob?.cancel()
    if (audioRecorder.state.value.isRecording) {
      audioRecorder.cancelRecording()
    }
    super.onCleared()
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
