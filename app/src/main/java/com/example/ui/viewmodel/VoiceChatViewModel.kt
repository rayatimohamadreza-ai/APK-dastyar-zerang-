package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsDiagnostics
import com.example.model.TtsPlaybackStatus
import com.example.model.VoiceProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VoiceChatUiState(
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
  val ttsUnavailableFeedback: String? = null,
  val editableTranscript: String = "",
  val isGeneratingReply: Boolean = false,
  val fallbackNotice: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceChatViewModel(
  private val aiRepository: AiRepository,
  private val settingsRepository: SettingsRepository,
  private val sttManager: PersianSttManager,
  private val ttsManager: PersianTtsManager,
) : ViewModel() {

  private val conversationIdFlow = MutableStateFlow<Long?>(null)
  private val editableTranscriptFlow = MutableStateFlow("")
  private val isGeneratingFlow = MutableStateFlow(false)
  private val fallbackNoticeFlow = MutableStateFlow<String?>(null)

  private var activeJob: Job? = null

  private val messagesFlow =
    conversationIdFlow.flatMapLatest { id ->
      if (id == null) flowOf(emptyList()) else aiRepository.observeMessages(id)
    }

  val uiState: StateFlow<VoiceChatUiState> =
    combine(
        conversationIdFlow,
        messagesFlow,
        aiRepository.profilesFlow,
        settingsRepository.settingsFlow,
        sttManager.state,
        ttsManager.diagnostics,
        ttsManager.playbackStatus,
        ttsManager.unavailableFeedback,
        editableTranscriptFlow,
        isGeneratingFlow,
        fallbackNoticeFlow,
      ) { values ->
        val convId = values[0] as Long?
        @Suppress("UNCHECKED_CAST")
        val msgs = values[1] as List<ChatMessageEntity>
        @Suppress("UNCHECKED_CAST")
        val profiles = values[2] as List<ApiProfileUi>
        val settings = values[3] as ZirakSettingsData
        val stt = values[4] as SttUiState
        val diag = values[5] as TtsDiagnostics
        val playback = values[6] as TtsPlaybackStatus
        val ttsFeedback = values[7] as String?
        val draft = values[8] as String
        val generating = values[9] as Boolean
        val fallback = values[10] as String?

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

        VoiceChatUiState(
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
          ttsUnavailableFeedback = ttsFeedback,
          editableTranscript = draft,
          isGeneratingReply = generating,
          fallbackNotice = fallback,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VoiceChatUiState(),
      )

  fun refreshSttAvailability() {
    sttManager.refreshAvailability()
  }

  fun updateEditableTranscript(text: String) {
    editableTranscriptFlow.value = text
  }

  fun startVoiceRecording() {
    ttsManager.stop()
    sttManager.clearError()
    val silenceMs = uiState.value.settings.liveSilenceTimeoutMs.toLong()
    sttManager.startListening(completeSilenceLengthMs = silenceMs) { recognizedText ->
      editableTranscriptFlow.value = recognizedText
      if (uiState.value.settings.autoSendVoiceTranscript) {
        sendRecognizedText(recognizedText)
      }
    }
  }

  fun stopVoiceRecording() {
    sttManager.stopListening()
  }

  fun sendRecognizedText(rawText: String = editableTranscriptFlow.value) {
    val text = rawText.trim()
    val current = uiState.value
    if (text.isBlank() || current.isGeneratingReply) return

    editableTranscriptFlow.value = ""
    activeJob?.cancel()
    activeJob =
      viewModelScope.launch {
        isGeneratingFlow.value = true
        fallbackNoticeFlow.value = null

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
          current.conversationId
            ?: aiRepository.createConversation(
              initialTitle = "صوتی: ${text.take(36)}",
              profileId = if (engineMode == AiEngineMode.CUSTOM_PROFILE) profile?.id else null,
              modelId =
                when (engineMode) {
                  AiEngineMode.BUILT_IN_GEMINI -> builtInModel
                  AiEngineMode.KEYLESS_PUBLIC -> keylessModel
                  AiEngineMode.CUSTOM_PROFILE -> profile?.selectedModelId.orEmpty()
                },
              sessionType = "VOICE",
            )
        conversationIdFlow.value = convId

        aiRepository.addUserMessage(convId, text, imageUri = null)

        try {
          val outcome =
            when (engineMode) {
              AiEngineMode.BUILT_IN_GEMINI ->
                aiRepository.sendBuiltInGeminiCompletion(
                  conversationId = convId,
                  modelId = builtInModel,
                  smartMemoryEnabled = current.settings.smartMemoryEnabled,
                  enableWebSearch = current.settings.builtInWebSearchEnabled,
                  speedMode = current.settings.responseSpeedMode,
                  spokenReplyMode = current.settings.autoSpeakVoiceReplies,
                )
              AiEngineMode.KEYLESS_PUBLIC ->
                aiRepository.sendKeylessCompletion(
                  conversationId = convId,
                  modelId = keylessModel,
                  smartMemoryEnabled = current.settings.smartMemoryEnabled,
                  spokenReplyMode = current.settings.autoSpeakVoiceReplies,
                )
              AiEngineMode.CUSTOM_PROFILE ->
                aiRepository.sendChatCompletion(
                  conversationId = convId,
                  activeProfileId = profile!!.id,
                  autoSelectModel = current.settings.autoSelectModelEnabled,
                  smartMemoryEnabled = current.settings.smartMemoryEnabled,
                  userText = text,
                  hasImageAttachment = false,
                )
            }
          aiRepository.saveAssistantMessage(
            conversationId = convId,
            content = outcome.replyText,
            modelUsed = outcome.modelUsed,
            isError = false,
          )
          fallbackNoticeFlow.value = outcome.fallbackNotice

          if (current.settings.autoSpeakVoiceReplies) {
            ttsManager.speak(
              text = outcome.replyText,
              profile = current.selectedVoiceProfile,
              speed = current.settings.ttsSpeed,
              volume = current.settings.ttsVolume,
            )
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (e: Exception) {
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
        } finally {
          isGeneratingFlow.value = false
        }
      }
  }

  fun stopGenerating() {
    activeJob?.cancel()
    activeJob = null
    isGeneratingFlow.value = false
  }

  fun speakText(text: String) {
    val current = uiState.value
    ttsManager.speak(
      text = text,
      profile = current.selectedVoiceProfile,
      speed = current.settings.ttsSpeed,
      volume = current.settings.ttsVolume,
    )
  }

  fun pausePlayback() = ttsManager.pause()

  fun resumePlayback() = ttsManager.resume()

  fun stopPlayback() = ttsManager.stop()

  fun clearTtsFeedback() = ttsManager.clearUnavailableFeedback()

  fun clearSttError() = sttManager.clearError()

  fun startNewVoiceConversation() {
    ttsManager.stop()
    conversationIdFlow.value = null
    editableTranscriptFlow.value = ""
    fallbackNoticeFlow.value = null
  }

  override fun onCleared() {
    activeJob?.cancel()
    sttManager.cancelListening()
    ttsManager.stop()
    super.onCleared()
  }

  class Factory(
    private val aiRepository: AiRepository,
    private val settingsRepository: SettingsRepository,
    private val sttManager: PersianSttManager,
    private val ttsManager: PersianTtsManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(VoiceChatViewModel::class.java)) {
        return VoiceChatViewModel(aiRepository, settingsRepository, sttManager, ttsManager) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
