package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.PersianTtsManager
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationSessionSummary
import com.example.files.ImageStorageManager
import com.example.model.AiEngineMode
import com.example.model.AiModelInfo
import com.example.model.ApiProfileUi
import com.example.model.BuiltInGeminiCatalog
import com.example.model.ChatGroundingPayload
import com.example.model.KeylessPublicCatalog
import com.example.model.PersianPromptLibraryCatalog
import com.example.model.PersianResponseSpeedMode
import com.example.model.PersianVoiceProfiles
import com.example.model.PromptCategory
import com.example.model.PromptTemplateItem
import com.example.model.TtsPlaybackStatus
import com.example.service.ZirakTtsService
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

data class AttachedFileUi(
  val localUriString: String,
  val mimeType: String,
  val displayName: String,
  val sizeBytes: Long,
) {
  val isImage: Boolean
    get() = ImageStorageManager.isImageAttachment(mimeType, displayName)

  val isPdf: Boolean
    get() = ImageStorageManager.isPdfAttachment(mimeType, displayName)
}

data class TextChatUiState(
  val conversationId: Long? = null,
  val messages: List<ChatMessageEntity> = emptyList(),
  val pastSessions: List<ConversationSessionSummary> = emptyList(),
  val profiles: List<ApiProfileUi> = emptyList(),
  val activeProfile: ApiProfileUi? = null,
  val availableModels: List<AiModelInfo> = emptyList(),
  val settings: ZirakSettingsData = ZirakSettingsData(),
  val customPromptTemplates: List<PromptTemplateItem> = emptyList(),
  val attachedFile: AttachedFileUi? = null,
  val isGenerating: Boolean = false,
  val streamingReplyText: String = "",
  val streamingModelLabel: String = "",
  val streamingGroundingJson: String? = null,
  val fallbackNotice: String? = null,
  val pendingMemorySuggestion: String? = null,
  val transientStatus: String? = null,
  val ttsPlaybackStatus: TtsPlaybackStatus = TtsPlaybackStatus.IDLE,
  val activeSpeakingMessageId: Long? = null,
  val activeVoiceSpeakerName: String = PersianVoiceProfiles.all.first().speakerNameFa,
  val activeTtsSourceLabel: String = "",
  val ttsUnavailableFeedback: String? = null,
) {
  val attachedImageUri: String?
    get() = attachedFile?.localUriString
}

@OptIn(ExperimentalCoroutinesApi::class)
class TextChatViewModel(
  private val aiRepository: AiRepository,
  private val settingsRepository: SettingsRepository,
  private val imageStorageManager: ImageStorageManager,
  private val ttsManager: PersianTtsManager,
  initialConversationId: Long?,
) : ViewModel() {

  private val conversationIdFlow = MutableStateFlow(initialConversationId)
  private val selectedProfileIdFlow = MutableStateFlow<Long?>(null)
  private val attachedFileFlow = MutableStateFlow<AttachedFileUi?>(null)
  private val isGeneratingFlow = MutableStateFlow(false)
  private val streamingReplyTextFlow = MutableStateFlow("")
  private val streamingModelLabelFlow = MutableStateFlow("")
  private val streamingGroundingJsonFlow = MutableStateFlow<String?>(null)
  private val fallbackNoticeFlow = MutableStateFlow<String?>(null)
  private val pendingMemoryFlow = MutableStateFlow<String?>(null)
  private val transientStatusFlow = MutableStateFlow<String?>(null)

  private var activeGenerationJob: Job? = null

  private val messagesFlow =
    conversationIdFlow.flatMapLatest { id ->
      if (id == null) flowOf(emptyList()) else aiRepository.observeMessages(id)
    }

  private val activeProfileModelsFlow =
    combine(aiRepository.profilesFlow, selectedProfileIdFlow) { profiles, chosenId ->
        chosenId?.takeIf { id -> profiles.any { it.id == id } }
          ?: profiles.firstOrNull { it.isDefault }?.id
          ?: profiles.firstOrNull()?.id
      }
      .flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else aiRepository.observeModelsForProfile(id)
      }

  private val streamingStateFlow =
    combine(
      isGeneratingFlow,
      streamingReplyTextFlow,
      streamingModelLabelFlow,
      streamingGroundingJsonFlow,
    ) { generating, streamText, streamModel, streamGrounding ->
      StreamingUiSnapshot(
        isGenerating = generating,
        replyText = streamText,
        modelLabel = streamModel,
        groundingJson = streamGrounding,
      )
    }

  private val ttsUiFlow =
    combine(
      ttsManager.playbackStatus,
      ttsManager.activeUtteranceTag,
      ttsManager.diagnostics,
      ttsManager.unavailableFeedback,
    ) { status, tag, diag, feedback ->
      TtsUiSnapshot(
        status = status,
        activeMessageId = ZirakTtsService.parseMessageIdFromTag(tag),
        sourceLabel = diag.activePlaybackSource.labelFa,
        feedback = feedback,
      )
    }

  val uiState: StateFlow<TextChatUiState> =
    combine(
        conversationIdFlow,
        messagesFlow,
        aiRepository.conversationSummariesFlow,
        aiRepository.profilesFlow,
        selectedProfileIdFlow,
        activeProfileModelsFlow,
        settingsRepository.settingsFlow,
        attachedFileFlow,
        streamingStateFlow,
        fallbackNoticeFlow,
        pendingMemoryFlow,
        transientStatusFlow,
        ttsUiFlow,
      ) { values ->
        val convId = values[0] as Long?
        @Suppress("UNCHECKED_CAST")
        val msgs = values[1] as List<ChatMessageEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[2] as List<ConversationSessionSummary>
        @Suppress("UNCHECKED_CAST")
        val profiles = values[3] as List<ApiProfileUi>
        val chosenProfileId = values[4] as Long?
        @Suppress("UNCHECKED_CAST")
        val models = values[5] as List<AiModelInfo>
        val settings = values[6] as ZirakSettingsData
        val attached = values[7] as AttachedFileUi?
        val streamSnap = values[8] as StreamingUiSnapshot
        val fallbackNote = values[9] as String?
        val memorySuggestion = values[10] as String?
        val statusMsg = values[11] as String?
        val ttsSnap = values[12] as TtsUiSnapshot

        val activeProfile =
          profiles.firstOrNull { it.id == chosenProfileId }
            ?: profiles.firstOrNull { it.isDefault }
            ?: profiles.firstOrNull()

        val customTemplates =
          PersianPromptLibraryCatalog.decodeCustomTemplates(settings.customPromptTemplatesJson)

        val voiceProfile = PersianVoiceProfiles.findById(settings.selectedVoiceProfileId)

        TextChatUiState(
          conversationId = convId,
          messages = msgs,
          pastSessions = sessions,
          profiles = profiles,
          activeProfile = activeProfile,
          availableModels = models,
          settings = settings,
          customPromptTemplates = customTemplates,
          attachedFile = attached,
          isGenerating = streamSnap.isGenerating,
          streamingReplyText = streamSnap.replyText,
          streamingModelLabel = streamSnap.modelLabel,
          streamingGroundingJson = streamSnap.groundingJson,
          fallbackNotice = fallbackNote,
          pendingMemorySuggestion = memorySuggestion,
          transientStatus = statusMsg,
          ttsPlaybackStatus = ttsSnap.status,
          activeSpeakingMessageId = ttsSnap.activeMessageId,
          activeVoiceSpeakerName = voiceProfile.speakerNameFa,
          activeTtsSourceLabel = ttsSnap.sourceLabel,
          ttsUnavailableFeedback = ttsSnap.feedback,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TextChatUiState(conversationId = initialConversationId),
      )

  private data class StreamingUiSnapshot(
    val isGenerating: Boolean,
    val replyText: String,
    val modelLabel: String,
    val groundingJson: String?,
  )

  private data class TtsUiSnapshot(
    val status: TtsPlaybackStatus,
    val activeMessageId: Long?,
    val sourceLabel: String,
    val feedback: String?,
  )

  fun openConversation(id: Long?) {
    if (activeGenerationJob?.isActive == true) {
      activeGenerationJob?.cancel()
    }
    conversationIdFlow.value = id
    attachedFileFlow.value = null
    fallbackNoticeFlow.value = null
    pendingMemoryFlow.value = null
  }

  fun startNewConversation() {
    openConversation(null)
  }

  fun togglePinConversation(id: Long, currentlyPinned: Boolean) {
    viewModelScope.launch { aiRepository.setConversationPinned(id, !currentlyPinned) }
  }

  fun deleteConversation(id: Long) {
    viewModelScope.launch {
      if (conversationIdFlow.value == id) {
        openConversation(null)
      }
      aiRepository.deleteConversation(id)
      transientStatusFlow.value = "گفت‌وگو از تاریخچه حذف شد."
    }
  }

  fun attachImage(uri: Uri?) {
    if (uri == null) {
      attachedFileFlow.value = null
      return
    }
    attachDocument(uri, suggestedMime = "image/jpeg")
  }

  fun attachDocument(uri: Uri?, suggestedMime: String? = null) {
    if (uri == null) {
      attachedFileFlow.value = null
      return
    }
    viewModelScope.launch {
      imageStorageManager
        .importAttachmentFromUri(uri, preferredMimeType = suggestedMime)
        .onSuccess { persisted ->
          attachedFileFlow.value =
            AttachedFileUi(
              localUriString = persisted.localUriString,
              mimeType = persisted.mimeType,
              displayName = persisted.displayName,
              sizeBytes = persisted.sizeBytes,
            )
          transientStatusFlow.value = "فایل «${persisted.displayName}» پیوست شد."
        }
        .onFailure { err ->
          transientStatusFlow.value = err.message ?: "خطا در خواندن فایل انتخاب‌شده."
        }
    }
  }

  fun clearAttachment() {
    attachedFileFlow.value = null
  }

  fun openMessageAttachment(message: ChatMessageEntity) {
    val uri = message.imageUri ?: return
    imageStorageManager.openAttachmentExternally(uri, message.attachmentMimeType).onFailure { err ->
      transientStatusFlow.value = err.message ?: "برنامه‌ای برای باز کردن این فایل یافت نشد."
    }
  }

  fun shareMessage(message: ChatMessageEntity) {
    imageStorageManager
      .shareAttachmentAndText(
        uriString = message.imageUri,
        mimeType = message.attachmentMimeType,
        text = message.content,
        chooserTitle = "اشتراک‌گذاری پیام",
      )
      .onFailure { err ->
        transientStatusFlow.value = err.message ?: "اشتراک‌گذاری پیام ناموفق بود."
      }
  }

  fun shareEntireConversation() {
    val state = uiState.value
    val activeTitle =
      state.pastSessions.firstOrNull { it.id == state.conversationId }?.title ?: "گفت‌وگوی فعلی"
    val modelLabel =
      when (state.settings.aiEngineMode) {
        AiEngineMode.BUILT_IN_GEMINI -> "Gemini داخلی • ${state.settings.builtInGeminiModelId}"
        AiEngineMode.KEYLESS_PUBLIC ->
          KeylessPublicCatalog.findChatModel(state.settings.keylessChatModelId).displayName
        AiEngineMode.CUSTOM_PROFILE ->
          state.activeProfile?.selectedModelId ?: "مدل شخصی"
      }
    imageStorageManager
      .shareFullConversationTranscript(activeTitle, modelLabel, state.messages)
      .onFailure { err ->
        transientStatusFlow.value = err.message ?: "اشتراک‌گذاری گفت‌وگو ناموفق بود."
      }
  }

  fun selectBuiltInGemini(modelId: String) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.BUILT_IN_GEMINI)
      settingsRepository.setBuiltInGeminiModelId(modelId)
      transientStatusFlow.value = "مدل Gemini داخلی ($modelId) فعال شد."
    }
  }

  fun toggleBuiltInWebSearch() {
    val next = !uiState.value.settings.builtInWebSearchEnabled
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.BUILT_IN_GEMINI)
      settingsRepository.setBuiltInWebSearchEnabled(next)
      transientStatusFlow.value =
        if (next) {
          "جستجوی آنلاین گوگل در پاسخ‌ها فعال شد."
        } else {
          "جستجوی آنلاین گوگل موقتاً خاموش شد."
        }
    }
  }

  fun selectResponseSpeedMode(mode: PersianResponseSpeedMode) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.BUILT_IN_GEMINI)
      settingsRepository.setResponseSpeedMode(mode)
      transientStatusFlow.value = "حالت پاسخ‌گویی «${mode.labelFa}» فعال شد."
    }
  }

  fun selectKeylessModel(modelId: String) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.KEYLESS_PUBLIC)
      settingsRepository.setKeylessChatModelId(modelId)
      val spec = KeylessPublicCatalog.findChatModel(modelId)
      transientStatusFlow.value = "${spec.displayName} (بدون کلید) فعال شد."
    }
  }

  fun selectProfile(profileId: Long) {
    selectedProfileIdFlow.value = profileId
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.CUSTOM_PROFILE)
      aiRepository.setDefaultProfile(profileId)
    }
  }

  fun selectModel(profileId: Long, modelId: String) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.CUSTOM_PROFILE)
      aiRepository.selectModelForProfile(profileId, modelId)
    }
  }

  fun dismissMemorySuggestion() {
    pendingMemoryFlow.value = null
  }

  fun approveMemorySuggestion() {
    val fact = pendingMemoryFlow.value ?: return
    pendingMemoryFlow.value = null
    viewModelScope.launch {
      aiRepository.addMemoryFact(fact)
      transientStatusFlow.value = "در حافظه هوشمند ذخیره شد."
    }
  }

  fun saveMessageToMemory(content: String) {
    viewModelScope.launch {
      aiRepository.addMemoryFact(content.take(220), category = "ذخیره از گفت‌وگو")
      transientStatusFlow.value = "متن انتخاب‌شده در حافظه هوشمند ثبت شد."
    }
  }

  fun clearTransientStatus() {
    transientStatusFlow.value = null
  }

  fun clearTtsFeedback() {
    ttsManager.clearUnavailableFeedback()
  }

  fun toggleAutoSpeakTextChat() {
    val nextValue = !uiState.value.settings.autoSpeakTextChat
    viewModelScope.launch {
      settingsRepository.setAutoSpeakTextChat(nextValue)
      transientStatusFlow.value =
        if (nextValue) {
          "خواندن خودکار پاسخ‌های چت متنی فعال شد."
        } else {
          "خواندن خودکار پاسخ‌های چت متنی غیرفعال شد."
        }
    }
  }

  fun speakMessage(message: ChatMessageEntity) {
    if (message.content.isBlank()) return
    val currentStatus = uiState.value.ttsPlaybackStatus
    val isSameActive =
      uiState.value.activeSpeakingMessageId == message.id &&
        (currentStatus == TtsPlaybackStatus.SPEAKING || currentStatus == TtsPlaybackStatus.LOADING)
    if (isSameActive) {
      ttsManager.stop()
      return
    }
    speakTextInternal(message.content, message.id)
  }

  fun pauseSpeaking() {
    ttsManager.pause()
  }

  fun resumeSpeaking() {
    ttsManager.resume()
  }

  fun stopSpeaking() {
    ttsManager.stop()
  }

  private fun speakTextInternal(text: String, messageId: Long?) {
    if (text.isBlank()) return
    val settings = uiState.value.settings
    val profile = PersianVoiceProfiles.findById(settings.selectedVoiceProfileId)
    val tag = messageId?.takeIf { it > 0L }?.let { ZirakTtsService.utteranceTagForMessage(it) }
    ttsManager.speak(
      text = text,
      profile = profile,
      speed = settings.ttsSpeed,
      volume = settings.ttsVolume,
      utteranceTag = tag,
    )
  }

  fun saveCustomPromptTemplate(title: String, category: PromptCategory, templateText: String) {
    val cleanTitle = title.trim()
    val cleanText = templateText.trim()
    if (cleanTitle.isEmpty() || cleanText.isEmpty()) return
    val current = uiState.value.customPromptTemplates
    val newItem =
      PromptTemplateItem(
        id = "custom_${System.currentTimeMillis()}",
        titleFa = cleanTitle,
        subtitleFa = "الگوی شخصی ذخیره‌شده در گوشی",
        categoryId = category.id,
        templateText = cleanText,
        isCustom = true,
      )
    val updated = listOf(newItem) + current
    viewModelScope.launch {
      settingsRepository.setCustomPromptTemplatesJson(
        PersianPromptLibraryCatalog.encodeCustomTemplates(updated)
      )
      transientStatusFlow.value = "الگوی «$cleanTitle» در کتابخانه پرامپت ذخیره شد."
    }
  }

  fun deleteCustomPromptTemplate(templateId: String) {
    val updated = uiState.value.customPromptTemplates.filterNot { it.id == templateId }
    viewModelScope.launch {
      settingsRepository.setCustomPromptTemplatesJson(
        PersianPromptLibraryCatalog.encodeCustomTemplates(updated)
      )
      transientStatusFlow.value = "الگوی شخصی حذف شد."
    }
  }

  fun stopGenerating() {
    activeGenerationJob?.cancel()
    activeGenerationJob = null
    isGeneratingFlow.value = false
    streamingReplyTextFlow.value = ""
    streamingModelLabelFlow.value = ""
    streamingGroundingJsonFlow.value = null
    transientStatusFlow.value = "پاسخ‌گویی متوقف شد."
  }

  fun sendMessage(rawText: String) {
    val currentState = uiState.value
    val text = rawText.trim()
    val attached = currentState.attachedFile
    if ((text.isBlank() && attached == null) || currentState.isGenerating) return

    activeGenerationJob?.cancel()
    activeGenerationJob =
      viewModelScope.launch {
        isGeneratingFlow.value = true
        streamingReplyTextFlow.value = ""
        streamingGroundingJsonFlow.value = null
        fallbackNoticeFlow.value = null

        val profile = currentState.activeProfile
        val engineMode =
          if (currentState.settings.aiEngineMode == AiEngineMode.CUSTOM_PROFILE && profile == null) {
            AiEngineMode.BUILT_IN_GEMINI
          } else {
            currentState.settings.aiEngineMode
          }

        val speedMode = currentState.settings.responseSpeedMode
        val webSearchEnabled = currentState.settings.builtInWebSearchEnabled
        val builtInModel =
          if (speedMode == PersianResponseSpeedMode.FAST) {
            BuiltInGeminiCatalog.LITE_TEXT_MODEL
          } else {
            currentState.settings.builtInGeminiModelId
          }
        val keylessModel = currentState.settings.keylessChatModelId
        val modelTag =
          when (engineMode) {
            AiEngineMode.BUILT_IN_GEMINI -> "Gemini داخلی: $builtInModel"
            AiEngineMode.KEYLESS_PUBLIC ->
              "${KeylessPublicCatalog.findChatModel(keylessModel).displayName} (بدون کلید)"
            AiEngineMode.CUSTOM_PROFILE ->
              profile?.selectedModelId?.ifBlank { profile.providerType.displayName } ?: "مدل شخصی"
          }
        streamingModelLabelFlow.value = modelTag

        val convId =
          currentState.conversationId
            ?: aiRepository.createConversation(
              initialTitle = text.ifBlank { attached?.displayName ?: "گفت‌وگوی چندرسانه‌ای" },
              profileId = if (engineMode == AiEngineMode.CUSTOM_PROFILE) profile?.id else null,
              modelId =
                when (engineMode) {
                  AiEngineMode.BUILT_IN_GEMINI -> builtInModel
                  AiEngineMode.KEYLESS_PUBLIC -> keylessModel
                  AiEngineMode.CUSTOM_PROFILE -> profile?.selectedModelId.orEmpty()
                },
            )
        conversationIdFlow.value = convId
        attachedFileFlow.value = null

        aiRepository.addUserMessage(
          conversationId = convId,
          content = text,
          imageUri = attached?.localUriString,
          attachmentMimeType = attached?.mimeType,
          attachmentDisplayName = attached?.displayName,
        )

        if (currentState.settings.smartMemoryEnabled && text.isNotBlank()) {
          val candidate = AiRepository.detectMemoryCandidate(text)
          if (candidate != null) {
            pendingMemoryFlow.value = candidate
          }
        }

        try {
          var savedAssistantId: Long? = null
          var savedAssistantReply = ""
          when (engineMode) {
            AiEngineMode.BUILT_IN_GEMINI -> {
              var latestAccumulated = ""
              var latestModelUsed = builtInModel
              var latestGroundingJson: String? = null
              var usedFallback = false

              aiRepository
                .streamBuiltInGeminiChatWithGrounding(
                  conversationId = convId,
                  modelId = builtInModel,
                  smartMemoryEnabled = currentState.settings.smartMemoryEnabled,
                  enableWebSearch = webSearchEnabled,
                  speedMode = speedMode,
                )
                .collect { event ->
                  latestAccumulated = event.accumulatedText
                  latestModelUsed = event.modelUsed
                  usedFallback = usedFallback || event.usedFallbackModel
                  latestGroundingJson = ChatGroundingPayload.encode(event.grounding)
                  streamingReplyTextFlow.value = latestAccumulated
                  streamingGroundingJsonFlow.value = latestGroundingJson
                  streamingModelLabelFlow.value = formatBuiltInStreamModelLabel(latestModelUsed)
                }

              val finalModelTag = formatBuiltInStreamModelLabel(latestModelUsed)
              streamingReplyTextFlow.value = ""
              streamingGroundingJsonFlow.value = null
              savedAssistantReply = latestAccumulated
              savedAssistantId =
                aiRepository.saveAssistantMessage(
                  conversationId = convId,
                  content = latestAccumulated,
                  modelUsed = finalModelTag,
                  isError = false,
                  groundingJson = latestGroundingJson,
                )
              if (usedFallback) {
                fallbackNoticeFlow.value =
                  "پاسخ سریع با مدل پشتیبان ($latestModelUsed) دریافت شد."
              }
            }
            AiEngineMode.KEYLESS_PUBLIC -> {
              val outcome =
                aiRepository.sendKeylessCompletion(
                  conversationId = convId,
                  modelId = keylessModel,
                  smartMemoryEnabled = currentState.settings.smartMemoryEnabled,
                )
              savedAssistantReply = outcome.replyText
              savedAssistantId =
                aiRepository.saveAssistantMessage(
                  conversationId = convId,
                  content = outcome.replyText,
                  modelUsed = outcome.modelUsed,
                  isError = false,
                )
            }
            AiEngineMode.CUSTOM_PROFILE -> {
              val outcome =
                aiRepository.sendChatCompletion(
                  conversationId = convId,
                  activeProfileId = profile!!.id,
                  autoSelectModel = currentState.settings.autoSelectModelEnabled,
                  smartMemoryEnabled = currentState.settings.smartMemoryEnabled,
                  userText = text,
                  hasImageAttachment = attached?.isImage == true,
                )
              savedAssistantReply = outcome.replyText
              savedAssistantId =
                aiRepository.saveAssistantMessage(
                  conversationId = convId,
                  content = outcome.replyText,
                  modelUsed = outcome.modelUsed,
                  isError = false,
                )
              fallbackNoticeFlow.value = outcome.fallbackNotice
            }
          }

          if (uiState.value.settings.autoSpeakTextChat && savedAssistantReply.isNotBlank()) {
            speakTextInternal(savedAssistantReply, savedAssistantId)
          }
        } catch (ce: CancellationException) {
          streamingReplyTextFlow.value = ""
          streamingGroundingJsonFlow.value = null
          throw ce
        } catch (e: Exception) {
          streamingReplyTextFlow.value = ""
          streamingGroundingJsonFlow.value = null
          aiRepository.saveAssistantMessage(
            conversationId = convId,
            content = e.message ?: "خطا در دریافت پاسخ از مدل هوش مصنوعی.",
            modelUsed = modelTag,
            isError = true,
          )
        } finally {
          streamingReplyTextFlow.value = ""
          streamingModelLabelFlow.value = ""
          streamingGroundingJsonFlow.value = null
          isGeneratingFlow.value = false
        }
      }
  }

  class Factory(
    private val aiRepository: AiRepository,
    private val settingsRepository: SettingsRepository,
    private val imageStorageManager: ImageStorageManager,
    private val ttsManager: PersianTtsManager,
    private val initialConversationId: Long?,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(TextChatViewModel::class.java)) {
        return TextChatViewModel(
          aiRepository = aiRepository,
          settingsRepository = settingsRepository,
          imageStorageManager = imageStorageManager,
          ttsManager = ttsManager,
          initialConversationId = initialConversationId,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }

  companion object {
    fun formatBuiltInStreamModelLabel(modelUsed: String): String {
      val clean = modelUsed.trim()
      if (clean.isEmpty()) return "Gemini داخلی"
      return if (BuiltInGeminiCatalog.textModels.any { it.modelId == clean }) {
        "Gemini داخلی: $clean"
      } else {
        clean
      }
    }
  }
}
