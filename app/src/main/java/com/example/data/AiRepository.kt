package com.example.data

import com.example.data.local.ApiProfileDao
import com.example.data.local.ApiProfileEntity
import com.example.data.local.BackupDao
import com.example.data.local.CachedModelDao
import com.example.data.local.CachedModelEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationDao
import com.example.data.local.ConversationEntity
import com.example.data.local.ConversationSessionSummary
import com.example.data.local.GeneratedImageDao
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.MemoryFactDao
import com.example.data.local.MemoryFactEntity
import com.example.data.remote.AiProviderClient
import com.example.data.remote.ChatHistoryTurn
import com.example.data.remote.FirebaseAiLogicClient
import com.example.data.remote.PromptMessagePayload
import com.example.files.ImageStorageManager
import com.example.model.AiEngineMode
import com.example.model.AiModelInfo
import com.example.model.AiProviderType
import com.example.model.ApiProfileUi
import com.example.model.BuiltInGeminiCatalog
import com.example.model.ConnectionTestResult
import com.example.model.ImageAspectRatio
import com.example.model.ImageStylePreset
import com.example.model.KeylessPublicCatalog
import com.example.model.ModelCategory
import android.util.Base64
import com.example.security.BackupConversation
import com.example.security.BackupMemoryFact
import com.example.security.BackupMessage
import com.example.security.BackupRestoreSummary
import com.example.security.KeystoreCryptoManager
import com.example.security.ZirakBackupPayload
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class ChatCompletionOutcome(
  val replyText: String,
  val modelUsed: String,
  val fallbackNotice: String? = null,
)

data class VoiceMessageOutcome(
  val conversationId: Long,
  val userMessageLabel: String,
  val replyText: String,
  val modelUsed: String,
  val notice: String? = null,
)

class AiRepository(
  private val profileDao: ApiProfileDao,
  private val cachedModelDao: CachedModelDao,
  private val conversationDao: ConversationDao,
  private val memoryFactDao: MemoryFactDao,
  private val generatedImageDao: GeneratedImageDao,
  private val backupDao: BackupDao,
  private val cryptoManager: KeystoreCryptoManager,
  private val client: AiProviderClient,
  private val firebaseAiClient: FirebaseAiLogicClient,
  private val imageStorageManager: ImageStorageManager,
) {

  val profilesFlow: Flow<List<ApiProfileUi>> =
    profileDao.observeProfiles().map { list ->
      list.map { entity ->
        ApiProfileUi(
          id = entity.id,
          name = entity.name,
          providerType = AiProviderType.fromId(entity.providerId),
          maskedKey = entity.maskedApiKey,
          baseUrl = entity.baseUrl,
          selectedModelId = entity.selectedModelId,
          isDefault = entity.isDefault,
          autoFallbackEnabled = entity.autoFallbackEnabled,
        )
      }
    }

  val conversationsFlow: Flow<List<ConversationEntity>> = conversationDao.observeConversations()

  val conversationSummariesFlow: Flow<List<ConversationSessionSummary>> =
    conversationDao.observeConversationSummaries("")

  fun observeConversationSummaries(searchQuery: String = ""): Flow<List<ConversationSessionSummary>> =
    conversationDao.observeConversationSummaries(searchQuery.trim())

  val memoryFactsFlow: Flow<List<MemoryFactEntity>> = memoryFactDao.observeAllFacts()

  val generatedImagesFlow: Flow<List<GeneratedImageEntity>> =
    generatedImageDao.observeGeneratedImages()

  fun observeModelsForProfile(profileId: Long): Flow<List<AiModelInfo>> =
    cachedModelDao.observeModelsForProfile(profileId).map { list ->
      list.map { e ->
        AiModelInfo(
          modelId = e.modelId,
          displayName = e.displayName,
          category = ModelCategory.fromId(e.categoryId),
          isFree = e.isFree,
          quotaNote = e.quotaNote,
          supportsVision = e.supportsVision,
          contextLength = e.contextLength,
        )
      }
    }

  fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>> =
    conversationDao.observeMessages(conversationId)

  suspend fun saveProfile(
    editingProfileId: Long?,
    name: String,
    providerType: AiProviderType,
    rawApiKey: String,
    baseUrl: String,
    selectedModelId: String,
    isDefault: Boolean,
    autoFallbackEnabled: Boolean,
  ): Long {
    val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { providerType.defaultBaseUrl }
    val existing = editingProfileId?.let { profileDao.getProfileById(it) }

    val encryptedKey: String
    val maskedKey: String
    if (rawApiKey.isNotBlank()) {
      encryptedKey = cryptoManager.encrypt(rawApiKey.trim())
      maskedKey = KeystoreCryptoManager.maskKey(rawApiKey.trim())
    } else if (existing != null) {
      encryptedKey = existing.encryptedApiKey
      maskedKey = existing.maskedApiKey
    } else {
      throw IllegalArgumentException("لطفاً کلید API را وارد کنید.")
    }

    val existingProfiles = profileDao.getProfilesOnce()
    val shouldBeDefault = isDefault || existingProfiles.isEmpty()
    if (shouldBeDefault) {
      profileDao.clearDefaultFlags()
    }

    val entity =
      ApiProfileEntity(
        id = editingProfileId ?: 0L,
        name = name.trim().ifBlank { providerType.displayName },
        providerId = providerType.id,
        encryptedApiKey = encryptedKey,
        maskedApiKey = maskedKey,
        baseUrl = cleanBase,
        selectedModelId = selectedModelId.trim(),
        isDefault = shouldBeDefault,
        autoFallbackEnabled = autoFallbackEnabled,
      )

    return if (editingProfileId != null && existing != null) {
      profileDao.updateProfile(entity)
      editingProfileId
    } else {
      profileDao.insertProfile(entity)
    }
  }

  suspend fun setDefaultProfile(profileId: Long) {
    profileDao.setDefaultProfile(profileId)
  }

  suspend fun selectModelForProfile(profileId: Long, modelId: String) {
    profileDao.updateSelectedModel(profileId, modelId)
  }

  suspend fun deleteProfile(profileId: Long) {
    profileDao.deleteProfileById(profileId)
    val remaining = profileDao.getProfilesOnce()
    if (remaining.isNotEmpty() && remaining.none { it.isDefault }) {
      profileDao.setDefaultProfile(remaining.first().id)
    }
  }

  suspend fun testAndFetchModels(profileId: Long): ConnectionTestResult {
    val profile =
      profileDao.getProfileById(profileId)
        ?: return ConnectionTestResult(success = false, messageFa = "پروفایل یافت نشد.")
    val decryptedKey = cryptoManager.decrypt(profile.encryptedApiKey)
    val provider = AiProviderType.fromId(profile.providerId)

    val (result, models) = client.fetchModels(provider, decryptedKey, profile.baseUrl)
    if (result.success && models.isNotEmpty()) {
      val entities =
        models.map { m ->
          CachedModelEntity(
            profileId = profileId,
            modelId = m.modelId,
            displayName = m.displayName,
            categoryId = m.category.id,
            isFree = m.isFree,
            quotaNote = m.quotaNote,
            supportsVision = m.supportsVision,
            contextLength = m.contextLength,
          )
        }
      cachedModelDao.replaceModelsForProfile(profileId, entities)

      if (profile.selectedModelId.isBlank()) {
        val preferred = models.firstOrNull { it.isFree } ?: models.first()
        profileDao.updateSelectedModel(profileId, preferred.modelId)
      }
    }
    return result
  }

  suspend fun testUnsavedConnection(
    provider: AiProviderType,
    rawApiKey: String,
    baseUrl: String,
  ): Pair<ConnectionTestResult, List<AiModelInfo>> {
    val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { provider.defaultBaseUrl }
    return client.fetchModels(provider, rawApiKey.trim(), cleanBase)
  }

  suspend fun createConversation(
    initialTitle: String,
    profileId: Long?,
    modelId: String,
    sessionType: String = "TEXT",
  ): Long {
    val now = System.currentTimeMillis()
    return conversationDao.insertConversation(
      ConversationEntity(
        title = initialTitle.take(48).ifBlank { "گفت‌وگوی جدید" },
        profileId = profileId,
        modelId = modelId,
        sessionType = sessionType,
        createdAt = now,
        updatedAt = now,
      )
    )
  }

  suspend fun setConversationPinned(conversationId: Long, isPinned: Boolean) {
    conversationDao.updateConversationPinned(conversationId, isPinned)
  }

  suspend fun renameConversation(conversationId: Long, newTitle: String) {
    val clean = newTitle.trim().take(60)
    if (clean.isNotEmpty()) {
      conversationDao.renameConversation(conversationId, clean)
    }
  }

  suspend fun deleteConversation(conversationId: Long) {
    conversationDao.deleteConversationById(conversationId)
  }

  suspend fun addUserMessage(
    conversationId: Long,
    content: String,
    imageUri: String?,
    attachmentMimeType: String? = null,
    attachmentDisplayName: String? = null,
  ) {
    val now = System.currentTimeMillis()
    val existingMsgs = conversationDao.getMessagesOnce(conversationId)
    if (existingMsgs.isEmpty()) {
      val titleSource =
        content.ifBlank {
          attachmentDisplayName?.take(46) ?: "گفت‌وگوی چندرسانه‌ای"
        }
      conversationDao.updateConversationMeta(
        id = conversationId,
        title = titleSource.take(46),
        updatedAt = now,
      )
    } else {
      val conv = conversationDao.getConversationById(conversationId)
      if (conv != null) {
        conversationDao.updateConversationMeta(conversationId, conv.title, now)
      }
    }

    conversationDao.insertMessage(
      ChatMessageEntity(
        conversationId = conversationId,
        role = "USER",
        content = content,
        imageUri = imageUri,
        attachmentMimeType = attachmentMimeType,
        attachmentDisplayName = attachmentDisplayName,
        timestamp = now,
      )
    )
  }

  suspend fun saveAssistantMessage(
    conversationId: Long,
    content: String,
    modelUsed: String,
    isError: Boolean = false,
  ): Long {
    val now = System.currentTimeMillis()
    val insertedId =
      conversationDao.insertMessage(
        ChatMessageEntity(
          conversationId = conversationId,
          role = "ASSISTANT",
          content = content,
          modelUsed = modelUsed,
          isError = isError,
          timestamp = now,
        )
      )
    val conv = conversationDao.getConversationById(conversationId)
    if (conv != null) {
      conversationDao.updateConversationMeta(conversationId, conv.title, now)
    }
    return insertedId
  }

  suspend fun sendChatCompletion(
    conversationId: Long,
    activeProfileId: Long?,
    autoSelectModel: Boolean,
    smartMemoryEnabled: Boolean,
    userText: String,
    hasImageAttachment: Boolean,
  ): ChatCompletionOutcome {
    val allProfiles = profileDao.getProfilesOnce()
    if (allProfiles.isEmpty()) {
      throw IllegalStateException("هنوز پروفایل هوش مصنوعی ثبت نشده است. از بخش تنظیمات API یک پروفایل بسازید.")
    }

    val primaryProfile =
      allProfiles.firstOrNull { it.id == activeProfileId }
        ?: allProfiles.firstOrNull { it.isDefault }
        ?: allProfiles.first()

    val orderedProfiles =
      if (primaryProfile.autoFallbackEnabled) {
        listOf(primaryProfile) + allProfiles.filter { it.id != primaryProfile.id }
      } else {
        listOf(primaryProfile)
      }

    val memoryFacts = if (smartMemoryEnabled) memoryFactDao.getEnabledFactsOnce() else emptyList()
    val systemPrompt = buildPersianSystemPrompt(memoryFacts)

    val history = conversationDao.getMessagesOnce(conversationId).filter { !it.isError }.takeLast(14)
    val lastUserMsg = history.lastOrNull { it.role == "USER" }
    val hasLatestPdf =
      lastUserMsg?.imageUri != null &&
        ImageStorageManager.isPdfAttachment(lastUserMsg.attachmentMimeType, lastUserMsg.attachmentDisplayName)
    if (hasLatestPdf) {
      throw IllegalStateException(
        "تحلیل مستقیم فایل PDF در حال حاضر با «Gemini داخلی (بدون کلید)» انجام می‌شود. لطفاً موتور را روی Gemini داخلی تغییر دهید."
      )
    }

    var latestHasBinaryImage = hasImageAttachment
    val payloads =
      history.map { msg ->
        var encodedImage: String? = null
        var finalContent = msg.content
        if (msg.imageUri != null && msg.role == "USER") {
          when {
            ImageStorageManager.isTextDocumentAttachment(msg.attachmentMimeType, msg.attachmentDisplayName) -> {
              val snippet =
                imageStorageManager.readTextAttachmentSnippet(
                  msg.imageUri,
                  msg.attachmentMimeType,
                  msg.attachmentDisplayName,
                )
              if (!snippet.isNullOrBlank()) {
                val docName = msg.attachmentDisplayName ?: "سند متنی"
                finalContent =
                  buildString {
                    if (finalContent.isNotBlank()) {
                      appendLine(finalContent)
                      appendLine()
                    }
                    append("محتوای فایل پیوست ($docName):\n$snippet")
                  }
              }
              if (msg.id == lastUserMsg?.id) latestHasBinaryImage = false
            }
            ImageStorageManager.isPdfAttachment(msg.attachmentMimeType, msg.attachmentDisplayName) -> {
              if (msg.id == lastUserMsg?.id) latestHasBinaryImage = false
            }
            else -> {
              encodedImage = client.encodeImageUriToBase64(msg.imageUri)
            }
          }
        }
        PromptMessagePayload(
          role = msg.role,
          content = finalContent,
          imageBase64 = encodedImage,
        )
      }

    var lastError: Throwable? = null
    orderedProfiles.forEachIndexed { index, profile ->
      val provider = AiProviderType.fromId(profile.providerId)
      val cachedModels = cachedModelDao.getModelsForProfileOnce(profile.id)
      val chosenModel =
        resolveModelForProfile(
          profile = profile,
          cachedModels = cachedModels,
          autoSelect = autoSelectModel,
          hasImage = latestHasBinaryImage,
          userPrompt = userText,
        )

      if (chosenModel.isBlank()) {
        lastError = IllegalStateException("برای پروفایل ${profile.name} مدلی انتخاب نشده است.")
        return@forEachIndexed
      }

      if (latestHasBinaryImage && cachedModels.isNotEmpty()) {
        val modelMeta = cachedModels.firstOrNull { it.modelId == chosenModel }
        if (modelMeta != null && !modelMeta.supportsVision) {
          lastError =
            IllegalStateException("مدل انتخاب‌شده ($chosenModel) از ارسال تصویر پشتیبانی نمی‌کند.")
          return@forEachIndexed
        }
      }

      try {
        val apiKey = cryptoManager.decrypt(profile.encryptedApiKey)
        val completion =
          client.generateCompletion(
            provider = provider,
            apiKey = apiKey,
            baseUrl = profile.baseUrl,
            modelId = chosenModel,
            systemPrompt = systemPrompt,
            messages = payloads,
          )
        val fallbackNote =
          if (index > 0) {
            "پاسخ با مدل جایگزین (${provider.displayName} • ${completion.modelUsed}) دریافت شد."
          } else {
            null
          }
        return ChatCompletionOutcome(
          replyText = completion.content,
          modelUsed = "${provider.displayName}: ${completion.modelUsed}",
          fallbackNotice = fallbackNote,
        )
      } catch (e: Exception) {
        lastError = e
        if (!primaryProfile.autoFallbackEnabled) throw e
      }
    }

    throw (lastError ?: IllegalStateException("خطا در دریافت پاسخ از مدل‌های هوش مصنوعی."))
  }

  suspend fun streamBuiltInGeminiChat(
    conversationId: Long,
    modelId: String,
    smartMemoryEnabled: Boolean,
  ): Flow<String> {
    val memoryFacts = if (smartMemoryEnabled) memoryFactDao.getEnabledFactsOnce() else emptyList()
    val systemPrompt = buildPersianSystemPrompt(memoryFacts)
    val turns =
      conversationDao.getMessagesOnce(conversationId).filter { !it.isError }.takeLast(14).map { msg ->
        ChatHistoryTurn(
          role = msg.role,
          text = msg.content,
          imageUri = msg.imageUri,
          attachmentMimeType = msg.attachmentMimeType,
          attachmentDisplayName = msg.attachmentDisplayName,
        )
      }
    return firebaseAiClient.generateChatStream(
      modelId = BuiltInGeminiCatalog.normalizeTextModel(modelId),
      systemPrompt = systemPrompt,
      history = turns,
    )
  }

  suspend fun sendBuiltInGeminiCompletion(
    conversationId: Long,
    modelId: String,
    smartMemoryEnabled: Boolean,
  ): ChatCompletionOutcome {
    val memoryFacts = if (smartMemoryEnabled) memoryFactDao.getEnabledFactsOnce() else emptyList()
    val systemPrompt = buildPersianSystemPrompt(memoryFacts)
    val turns =
      conversationDao.getMessagesOnce(conversationId).filter { !it.isError }.takeLast(14).map { msg ->
        ChatHistoryTurn(
          role = msg.role,
          text = msg.content,
          imageUri = msg.imageUri,
          attachmentMimeType = msg.attachmentMimeType,
          attachmentDisplayName = msg.attachmentDisplayName,
        )
      }
    val safeModel = BuiltInGeminiCatalog.normalizeTextModel(modelId)
    val completion =
      firebaseAiClient.generateText(
        modelId = safeModel,
        systemPrompt = systemPrompt,
        history = turns,
      )
    return ChatCompletionOutcome(
      replyText = completion.content,
      modelUsed = "Gemini داخلی: ${completion.modelUsed}",
    )
  }

  suspend fun sendKeylessCompletion(
    conversationId: Long,
    modelId: String,
    smartMemoryEnabled: Boolean,
  ): ChatCompletionOutcome {
    val memoryFacts = if (smartMemoryEnabled) memoryFactDao.getEnabledFactsOnce() else emptyList()
    val systemPrompt = buildPersianSystemPrompt(memoryFacts)
    val history = conversationDao.getMessagesOnce(conversationId).filter { !it.isError }.takeLast(14)
    val lastUserMsg = history.lastOrNull { it.role == "USER" }
    if (
      lastUserMsg?.imageUri != null &&
        ImageStorageManager.isPdfAttachment(lastUserMsg.attachmentMimeType, lastUserMsg.attachmentDisplayName)
    ) {
      throw IllegalStateException(
        "فایل PDF را می‌توانید با انتخاب «Gemini داخلی (رایگان)» تحلیل کنید. مدل‌های رایگان بدون کلید از متن، کد و تصویر پشتیبانی می‌کنند."
      )
    }

    val payloads =
      history.map { msg ->
        var encodedImage: String? = null
        var finalContent = msg.content
        if (msg.imageUri != null && msg.role == "USER") {
          when {
            ImageStorageManager.isTextDocumentAttachment(msg.attachmentMimeType, msg.attachmentDisplayName) -> {
              val snippet =
                imageStorageManager.readTextAttachmentSnippet(
                  msg.imageUri,
                  msg.attachmentMimeType,
                  msg.attachmentDisplayName,
                )
              if (!snippet.isNullOrBlank()) {
                val docName = msg.attachmentDisplayName ?: "سند متنی"
                finalContent =
                  buildString {
                    if (finalContent.isNotBlank()) {
                      appendLine(finalContent)
                      appendLine()
                    }
                    append("محتوای فایل پیوست ($docName):\n$snippet")
                  }
              }
            }
            ImageStorageManager.isImageAttachment(msg.attachmentMimeType, msg.attachmentDisplayName) -> {
              encodedImage = client.encodeImageUriToBase64(msg.imageUri)
            }
          }
        }
        PromptMessagePayload(
          role = msg.role,
          content = finalContent,
          imageBase64 = encodedImage,
        )
      }

    val safeModel = KeylessPublicCatalog.normalizeChatModel(modelId)
    val completion =
      client.generateKeylessCompletion(
        modelId = safeModel,
        systemPrompt = systemPrompt,
        messages = payloads,
      )
    val displayName = KeylessPublicCatalog.findChatModel(safeModel).displayName
    return ChatCompletionOutcome(
      replyText = completion.content,
      modelUsed = "$displayName (بدون کلید)",
    )
  }

  suspend fun summarizePromptOnce(
    settings: ZirakSettingsData,
    activeProfileId: Long?,
    prompt: String,
  ): ChatCompletionOutcome {
    val memoryFacts =
      if (settings.smartMemoryEnabled) memoryFactDao.getEnabledFactsOnce() else emptyList()
    val systemPrompt = buildPersianSystemPrompt(memoryFacts)
    return when (settings.aiEngineMode) {
      AiEngineMode.BUILT_IN_GEMINI -> {
        val safeModel = BuiltInGeminiCatalog.normalizeTextModel(settings.builtInGeminiModelId)
        val completion =
          firebaseAiClient.generateText(
            modelId = safeModel,
            systemPrompt = systemPrompt,
            history = listOf(ChatHistoryTurn(role = "USER", text = prompt)),
          )
        ChatCompletionOutcome(
          replyText = completion.content,
          modelUsed = "Gemini داخلی: ${completion.modelUsed}",
        )
      }
      AiEngineMode.KEYLESS_PUBLIC -> {
        val safeModel = KeylessPublicCatalog.normalizeChatModel(settings.keylessChatModelId)
        val completion =
          client.generateKeylessCompletion(
            modelId = safeModel,
            systemPrompt = systemPrompt,
            messages = listOf(PromptMessagePayload(role = "USER", content = prompt)),
          )
        ChatCompletionOutcome(
          replyText = completion.content,
          modelUsed = "رایگان عمومی: ${completion.modelUsed}",
        )
      }
      AiEngineMode.CUSTOM_PROFILE -> {
        val allProfiles = profileDao.getProfilesOnce()
        if (allProfiles.isEmpty()) {
          throw IllegalStateException("پروفایل API شخصی فعالی یافت نشد.")
        }
        val primary =
          allProfiles.firstOrNull { it.id == activeProfileId }
            ?: allProfiles.firstOrNull { it.isDefault }
            ?: allProfiles.first()
        val provider = AiProviderType.fromId(primary.providerId)
        val cached = cachedModelDao.getModelsForProfileOnce(primary.id)
        val modelId =
          primary.selectedModelId.ifBlank {
            cached.firstOrNull { it.isFree }?.modelId ?: cached.firstOrNull()?.modelId.orEmpty()
          }
        if (modelId.isBlank()) {
          throw IllegalStateException("برای پروفایل ${primary.name} مدلی انتخاب نشده است.")
        }
        val apiKey = cryptoManager.decrypt(primary.encryptedApiKey)
        val completion =
          client.generateCompletion(
            provider = provider,
            apiKey = apiKey,
            baseUrl = primary.baseUrl,
            modelId = modelId,
            systemPrompt = systemPrompt,
            messages = listOf(PromptMessagePayload(role = "USER", content = prompt)),
          )
        ChatCompletionOutcome(
          replyText = completion.content,
          modelUsed = "${provider.displayName}: ${completion.modelUsed}",
        )
      }
    }
  }

  suspend fun sendVoiceMessageToGemini(
    audioFilePath: String,
    durationMs: Long,
    smartMemoryEnabled: Boolean,
    useBuiltInGemini: Boolean = true,
    builtInModelId: String = BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL,
    activeProfileId: Long? = null,
    existingConversationId: Long? = null,
  ): VoiceMessageOutcome {
    val file = File(audioFilePath)
    try {
      if (!file.exists() || file.length() <= 44L) {
        throw IllegalStateException("فایل صدای ضبط‌شده معتبر نیست.")
      }
      if (file.length() > 15L * 1024L * 1024L) {
        throw IllegalStateException("حجم پیام صوتی بیش از حد مجاز (۱۵ مگابایت) است.")
      }

      val seconds = (durationMs / 1000L).coerceAtLeast(1L)
      val formattedDuration = String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L)
      val userLabel = "پیام صوتی ضبط‌شده ($formattedDuration)"
      val voiceInstruction =
        "به پیام صوتی کاربر با دقت گوش بده، درخواست او را دقیق متوجه شو و پاسخ کامل و مفید به فارسی بده."

      val memoryFacts = if (smartMemoryEnabled) memoryFactDao.getEnabledFactsOnce() else emptyList()
      val systemPrompt = buildPersianSystemPrompt(memoryFacts)
      val history =
        existingConversationId?.let { id ->
          conversationDao.getMessagesOnce(id).filter { !it.isError }.takeLast(10)
        } ?: emptyList()

      if (useBuiltInGemini) {
        val rawBytes = withContext(Dispatchers.IO) { file.readBytes() }
        val turns =
          history.map { msg -> ChatHistoryTurn(role = msg.role, text = msg.content) }
        val safeModel = BuiltInGeminiCatalog.normalizeTextModel(builtInModelId)
        val completion =
          firebaseAiClient.generateAudioReply(
            modelId = safeModel,
            systemPrompt = systemPrompt,
            history = turns,
            wavBytes = rawBytes,
            instructionPrompt = voiceInstruction,
          )

        val convId =
          existingConversationId
            ?: createConversation(
              initialTitle = userLabel,
              profileId = null,
              modelId = completion.modelUsed,
              sessionType = "VOICE",
            )
        addUserMessage(convId, userLabel, imageUri = null)

        val modelTag = "Gemini داخلی: ${completion.modelUsed}"
        saveAssistantMessage(
          conversationId = convId,
          content = completion.content,
          modelUsed = modelTag,
          isError = false,
        )

        return VoiceMessageOutcome(
          conversationId = convId,
          userMessageLabel = userLabel,
          replyText = completion.content,
          modelUsed = modelTag,
          notice = null,
        )
      }

      val allProfiles = profileDao.getProfilesOnce()
      if (allProfiles.isEmpty()) {
        throw IllegalStateException(
          "هنوز پروفایل سفارشی ثبت نشده است. می‌توانید «Gemini داخلی» را فعال کنید یا یک کلید Google Gemini اضافه نمایید."
        )
      }

      val geminiProfile =
        allProfiles.firstOrNull {
          it.id == activeProfileId && AiProviderType.fromId(it.providerId) == AiProviderType.GEMINI
        }
          ?: allProfiles.firstOrNull {
            AiProviderType.fromId(it.providerId) == AiProviderType.GEMINI && it.isDefault
          }
          ?: allProfiles.firstOrNull { AiProviderType.fromId(it.providerId) == AiProviderType.GEMINI }
          ?: throw IllegalStateException(
            "برای ارسال مستقیم پیام صوتی با کلید سفارشی، یک پروفایل Google Gemini در تنظیمات API اضافه کنید یا از Gemini داخلی استفاده نمایید."
          )

      val cachedModels = cachedModelDao.getModelsForProfileOnce(geminiProfile.id)
      val chosenModel =
        geminiProfile.selectedModelId.ifBlank {
          cachedModels.firstOrNull { it.modelId.contains("flash", ignoreCase = true) }?.modelId
            ?: cachedModels.firstOrNull()?.modelId
            ?: BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL
        }

      val audioBase64 =
        withContext(Dispatchers.IO) {
          val bytes = file.readBytes()
          Base64.encodeToString(bytes, Base64.NO_WRAP)
        }

      val payloads =
        history.map { msg ->
          PromptMessagePayload(role = msg.role, content = msg.content)
        } +
          PromptMessagePayload(
            role = "USER",
            content = voiceInstruction,
            audioBase64 = audioBase64,
            audioMimeType = "audio/wav",
          )

      val apiKey = cryptoManager.decrypt(geminiProfile.encryptedApiKey)
      val completion =
        client.generateCompletion(
          provider = AiProviderType.GEMINI,
          apiKey = apiKey,
          baseUrl = geminiProfile.baseUrl,
          modelId = chosenModel,
          systemPrompt = systemPrompt,
          messages = payloads,
        )

      val convId =
        existingConversationId
          ?: createConversation(
            initialTitle = userLabel,
            profileId = geminiProfile.id,
            modelId = chosenModel,
            sessionType = "VOICE",
          )
      addUserMessage(convId, userLabel, imageUri = null)

      val modelTag = "Google Gemini: ${completion.modelUsed}"
      saveAssistantMessage(
        conversationId = convId,
        content = completion.content,
        modelUsed = modelTag,
        isError = false,
      )

      val switchedNotice =
        if (activeProfileId != null && geminiProfile.id != activeProfileId) {
          "ارسال پیام صوتی مستقیم با ${geminiProfile.name} (${completion.modelUsed}) انجام شد."
        } else {
          null
        }

      return VoiceMessageOutcome(
        conversationId = convId,
        userMessageLabel = userLabel,
        replyText = completion.content,
        modelUsed = modelTag,
        notice = switchedNotice,
      )
    } finally {
      withContext(Dispatchers.IO) { runCatching { file.delete() } }
    }
  }

  private fun resolveModelForProfile(
    profile: ApiProfileEntity,
    cachedModels: List<CachedModelEntity>,
    autoSelect: Boolean,
    hasImage: Boolean,
    userPrompt: String,
  ): String {
    if (!autoSelect || cachedModels.isEmpty()) {
      return profile.selectedModelId.ifBlank { cachedModels.firstOrNull()?.modelId.orEmpty() }
    }

    if (hasImage) {
      val visionModels = cachedModels.filter { it.supportsVision }
      if (visionModels.isNotEmpty()) {
        val selectedMatches = visionModels.firstOrNull { it.modelId == profile.selectedModelId }
        return selectedMatches?.modelId
          ?: visionModels.firstOrNull { it.isFree }?.modelId
          ?: visionModels.first().modelId
      }
    }

    val desiredCategory = detectPromptCategory(userPrompt)
    if (desiredCategory != ModelCategory.CHAT) {
      val matched = cachedModels.filter { it.categoryId == desiredCategory.id }
      if (matched.isNotEmpty()) {
        return matched.firstOrNull { it.isFree }?.modelId ?: matched.first().modelId
      }
    }

    return profile.selectedModelId.ifBlank {
      cachedModels.firstOrNull { it.isFree }?.modelId ?: cachedModels.first().modelId
    }
  }

  // Memory management (all explicit user actions)
  suspend fun addMemoryFact(content: String, category: String = "ترجیح کاربر") {
    val clean = content.trim()
    if (clean.isBlank()) return
    val now = System.currentTimeMillis()
    memoryFactDao.insertFact(
      MemoryFactEntity(content = clean, category = category, isEnabled = true, createdAt = now, updatedAt = now)
    )
  }

  suspend fun updateMemoryFact(fact: MemoryFactEntity) {
    memoryFactDao.updateFact(fact.copy(updatedAt = System.currentTimeMillis()))
  }

  suspend fun deleteMemoryFact(factId: Long) {
    memoryFactDao.deleteFactById(factId)
  }

  suspend fun enhanceImagePromptToEnglish(
    userPrompt: String,
    style: ImageStylePreset,
    preferredProfileId: Long?,
  ): Pair<String, String> {
    val allProfiles = profileDao.getProfilesOnce()
    if (allProfiles.isEmpty()) {
      throw IllegalStateException("پروفایل API فعالی برای بهینه‌سازی هوشمند پرامپت ثبت نشده است.")
    }

    val primary =
      allProfiles.firstOrNull { it.id == preferredProfileId }
        ?: allProfiles.firstOrNull { it.isDefault }
        ?: allProfiles.first()
    val ordered =
      if (primary.autoFallbackEnabled) {
        listOf(primary) + allProfiles.filter { it.id != primary.id }
      } else {
        listOf(primary)
      }

    var lastError: Throwable? = null
    for (profile in ordered) {
      val provider = AiProviderType.fromId(profile.providerId)
      val cached = cachedModelDao.getModelsForProfileOnce(profile.id)
      val chatModel =
        profile.selectedModelId.ifBlank {
          cached.firstOrNull { it.isFree }?.modelId ?: cached.firstOrNull()?.modelId.orEmpty()
        }
      if (chatModel.isBlank()) continue

      try {
        val apiKey = cryptoManager.decrypt(profile.encryptedApiKey)
        val systemPrompt =
          "You are an expert AI image prompt engineer. Translate and expand the user's Persian or English idea into ONE vivid, detailed English image-generation prompt matching the requested visual style. Return ONLY the final English prompt text with no quotes, markdown, or extra commentary."
        val userPayload =
          PromptMessagePayload(
            role = "USER",
            content =
              "Idea: ${userPrompt.trim()}\nRequested style: ${style.labelFa} (${style.promptModifierEn})",
          )
        val result =
          client.generateCompletion(
            provider = provider,
            apiKey = apiKey,
            baseUrl = profile.baseUrl,
            modelId = chatModel,
            systemPrompt = systemPrompt,
            messages = listOf(userPayload),
          )
        val cleaned = result.content.trim().trim('"', '\'', '`')
        return cleaned to "${provider.displayName}: ${result.modelUsed}"
      } catch (e: Exception) {
        lastError = e
        if (!primary.autoFallbackEnabled) throw e
      }
    }

    throw (lastError ?: IllegalStateException("مدل متنی مناسبی برای بهینه‌سازی پرامپت یافت نشد."))
  }

  suspend fun enhanceImagePromptWithBuiltInGemini(
    userPrompt: String,
    style: ImageStylePreset,
    modelId: String = BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL,
  ): Pair<String, String> {
    val systemPrompt =
      "You are an expert AI image prompt engineer. Translate and expand the user's Persian or English idea into ONE vivid, detailed English image-generation prompt matching the requested visual style. Return ONLY the final English prompt text with no quotes, markdown, or extra commentary."
    val result =
      firebaseAiClient.generateText(
        modelId = BuiltInGeminiCatalog.normalizeTextModel(modelId),
        systemPrompt = systemPrompt,
        history =
          listOf(
            ChatHistoryTurn(
              role = "USER",
              text =
                "Idea: ${userPrompt.trim()}\nRequested style: ${style.labelFa} (${style.promptModifierEn})",
            )
          ),
      )
    val cleaned = result.content.trim().trim('"', '\'', '`')
    return cleaned to "Gemini داخلی: ${result.modelUsed}"
  }

  suspend fun enhanceImagePromptWithKeyless(
    userPrompt: String,
    style: ImageStylePreset,
    modelId: String = KeylessPublicCatalog.DEFAULT_CHAT_MODEL,
  ): Pair<String, String> {
    val systemPrompt =
      "You are an expert AI image prompt engineer. Translate and expand the user's Persian or English idea into ONE vivid, detailed English image-generation prompt matching the requested visual style. Return ONLY the final English prompt text with no quotes, markdown, or extra commentary."
    val result =
      client.generateKeylessCompletion(
        modelId = KeylessPublicCatalog.normalizeChatModel(modelId),
        systemPrompt = systemPrompt,
        messages =
          listOf(
            PromptMessagePayload(
              role = "USER",
              content =
                "Idea: ${userPrompt.trim()}\nRequested style: ${style.labelFa} (${style.promptModifierEn})",
            )
          ),
      )
    val cleaned = result.content.trim().trim('"', '\'', '`')
    return cleaned to "رایگان عمومی: ${result.modelUsed}"
  }

  suspend fun generateAndArchiveKeylessImage(
    modelId: String,
    originalPrompt: String,
    finalPrompt: String,
    style: ImageStylePreset,
    aspectRatio: ImageAspectRatio,
  ): GeneratedImageEntity {
    val result =
      client.generateKeylessImage(
        modelId = modelId,
        prompt = finalPrompt,
        aspectRatio = aspectRatio,
      )
    val savedPath =
      imageStorageManager.saveGeneratedBytes(result.imageBytes).getOrElse { throw it }

    val entity =
      GeneratedImageEntity(
        originalPrompt = originalPrompt.trim(),
        enhancedPrompt = finalPrompt,
        styleId = style.id,
        aspectRatioId = aspectRatio.ratioLabel,
        providerName = "مدل رایگان عمومی (بدون کلید)",
        modelUsed = result.modelUsed,
        isFreeTierModel = true,
        localFilePath = savedPath,
        createdAt = System.currentTimeMillis(),
      )
    val insertedId = generatedImageDao.insertGeneratedImage(entity)
    return entity.copy(id = insertedId)
  }

  suspend fun generateAndArchiveBuiltInGeminiImage(
    modelId: String,
    originalPrompt: String,
    finalPrompt: String,
    style: ImageStylePreset,
    aspectRatio: ImageAspectRatio,
  ): GeneratedImageEntity {
    val result =
      firebaseAiClient.generateImageBytes(
        modelId = modelId,
        prompt = finalPrompt,
        aspectRatio = aspectRatio,
      )
    val savedPath =
      imageStorageManager.saveGeneratedBytes(result.imageBytes).getOrElse { throw it }

    val entity =
      GeneratedImageEntity(
        originalPrompt = originalPrompt.trim(),
        enhancedPrompt = result.revisedPrompt?.ifBlank { finalPrompt } ?: finalPrompt,
        styleId = style.id,
        aspectRatioId = aspectRatio.ratioLabel,
        providerName = "Gemini داخلی (Firebase AI)",
        modelUsed = result.modelUsed,
        isFreeTierModel = false,
        localFilePath = savedPath,
        createdAt = System.currentTimeMillis(),
      )
    val insertedId = generatedImageDao.insertGeneratedImage(entity)
    return entity.copy(id = insertedId)
  }

  suspend fun generateAndArchiveImage(
    profileId: Long,
    modelId: String,
    originalPrompt: String,
    finalPrompt: String,
    style: ImageStylePreset,
    aspectRatio: ImageAspectRatio,
    isFreeTierModel: Boolean,
  ): GeneratedImageEntity {
    val profile =
      profileDao.getProfileById(profileId)
        ?: throw IllegalStateException("پروفایل انتخاب‌شده یافت نشد.")
    val provider = AiProviderType.fromId(profile.providerId)
    val apiKey = cryptoManager.decrypt(profile.encryptedApiKey)

    val result =
      client.generateImage(
        provider = provider,
        apiKey = apiKey,
        baseUrl = profile.baseUrl,
        modelId = modelId,
        prompt = finalPrompt,
        aspectRatio = aspectRatio,
      )

    val savedPath =
      imageStorageManager.saveGeneratedBytes(result.imageBytes).getOrElse { throw it }

    val entity =
      GeneratedImageEntity(
        originalPrompt = originalPrompt.trim(),
        enhancedPrompt = result.revisedPrompt?.ifBlank { finalPrompt } ?: finalPrompt,
        styleId = style.id,
        aspectRatioId = aspectRatio.ratioLabel,
        providerName = provider.displayName,
        modelUsed = result.modelUsed,
        isFreeTierModel = isFreeTierModel,
        localFilePath = savedPath,
        createdAt = System.currentTimeMillis(),
      )
    val insertedId = generatedImageDao.insertGeneratedImage(entity)
    return entity.copy(id = insertedId)
  }

  suspend fun deleteGeneratedImage(image: GeneratedImageEntity) {
    imageStorageManager.deletePrivateImage(image.localFilePath)
    generatedImageDao.deleteGeneratedImageById(image.id)
  }

  suspend fun buildBackupPayload(appVersion: String): ZirakBackupPayload {
    val conversations = backupDao.getAllConversationsForBackup()
    val messagesByConv = backupDao.getAllMessagesForBackup().groupBy { it.conversationId }
    val facts = backupDao.getAllMemoryFactsForBackup()

    return ZirakBackupPayload(
      schemaVersion = 1,
      exportedAtMillis = System.currentTimeMillis(),
      appVersion = appVersion,
      conversations =
        conversations.map { conv ->
          val msgs = messagesByConv[conv.id].orEmpty()
          BackupConversation(
            title = conv.title,
            modelId = conv.modelId,
            createdAt = conv.createdAt,
            updatedAt = conv.updatedAt,
            messages =
              msgs.map { msg ->
                BackupMessage(
                  role = msg.role,
                  content = msg.content,
                  modelUsed = msg.modelUsed,
                  isError = msg.isError,
                  timestamp = msg.timestamp,
                )
              },
          )
        },
      memoryFacts =
        facts.map { fact ->
          BackupMemoryFact(
            content = fact.content,
            category = fact.category,
            isEnabled = fact.isEnabled,
            createdAt = fact.createdAt,
            updatedAt = fact.updatedAt,
          )
        },
    )
  }

  suspend fun restoreBackupPayload(
    payload: ZirakBackupPayload,
    replaceExisting: Boolean,
  ): BackupRestoreSummary {
    val mappedConversations =
      payload.conversations.map { conv ->
        val convEntity =
          ConversationEntity(
            title = conv.title.take(48).ifBlank { "گفت‌وگوی بازیابی‌شده" },
            profileId = null,
            modelId = conv.modelId,
            createdAt = conv.createdAt,
            updatedAt = conv.updatedAt,
          )
        val msgEntities =
          conv.messages.map { msg ->
            ChatMessageEntity(
              conversationId = 0L,
              role = if (msg.role == "USER") "USER" else "ASSISTANT",
              content = msg.content,
              imageUri = null,
              modelUsed = msg.modelUsed,
              isError = msg.isError,
              timestamp = msg.timestamp,
            )
          }
        convEntity to msgEntities
      }

    val mappedFacts =
      payload.memoryFacts.map { fact ->
        MemoryFactEntity(
          content = fact.content,
          category = fact.category.ifBlank { "ترجیح کاربر" },
          isEnabled = fact.isEnabled,
          createdAt = fact.createdAt,
          updatedAt = fact.updatedAt,
        )
      }

    val (convs, msgs, facts) =
      backupDao.restoreSnapshot(
        replaceExisting = replaceExisting,
        conversationsWithMessages = mappedConversations,
        memoryFacts = mappedFacts,
      )
    return BackupRestoreSummary(
      conversationsRestored = convs,
      messagesRestored = msgs,
      memoryFactsRestored = facts,
      replacedExisting = replaceExisting,
    )
  }

  companion object {
    fun detectPromptCategory(prompt: String): ModelCategory {
      val lower = prompt.lowercase()
      return when {
        "کد" in lower ||
          "برنامه" in lower ||
          "kotlin" in lower ||
          "python" in lower ||
          "java" in lower ||
          "خطا" in lower ||
          "دیباگ" in lower ||
          "sql" in lower -> ModelCategory.CODING
        "استدلال" in lower ||
          "تحلیل" in lower ||
          "منطق" in lower ||
          "ریاضی" in lower ||
          "محاسبه" in lower ||
          "چرا" in lower -> ModelCategory.REASONING
        else -> ModelCategory.CHAT
      }
    }

    fun detectMemoryCandidate(userPrompt: String): String? {
      val trimmed = userPrompt.trim()
      if (trimmed.length < 8 || trimmed.length > 180) return null
      val markers =
        listOf(
          "اسم من",
          "نام من",
          "من برنامه‌نویس",
          "من برنامه نویس",
          "شغل من",
          "من دانشجو",
          "علاقه دارم",
          "دوست دارم",
          "همیشه کوتاه",
          "همیشه به زبان",
          "به خاطر بسپار",
          "یادت باشه",
        )
      return if (markers.any { it in trimmed }) trimmed else null
    }

    private fun buildPersianSystemPrompt(facts: List<MemoryFactEntity>): String {
      val base =
        "تو «دستیار زرنگ» هستی؛ یک دستیار هوشمند فارسی‌زبان، دقیق، مودب و کاربردی. همیشه به زبان فارسی روان پاسخ بده مگر کاربر زبان دیگری بخواهد."
      if (facts.isEmpty()) return base
      val memoryBlock = facts.joinToString("\n") { "- ${it.content}" }
      return "$base\n\nترجیحات و اطلاعات تاییدشده کاربر (حافظه هوشمند):\n$memoryBlock"
    }
  }
}
