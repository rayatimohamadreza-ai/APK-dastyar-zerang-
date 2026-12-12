package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.data.local.ConversationSessionSummary
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.MemoryFactEntity
import com.example.files.ImageStorageManager
import com.example.security.EncryptedBackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryUiState(
  val conversations: List<ConversationSessionSummary> = emptyList(),
  val memoryFacts: List<MemoryFactEntity> = emptyList(),
  val generatedImages: List<GeneratedImageEntity> = emptyList(),
  val searchQuery: String = "",
  val smartMemoryEnabled: Boolean = true,
  val imageStatusMessage: String? = null,
  val pendingLegacySafSavePath: String? = null,
  val isBackupProcessing: Boolean = false,
  val backupStatusMessage: String? = null,
  val backupStatusIsError: Boolean = false,
) {
  val filteredConversations: List<ConversationSessionSummary>
    get() = conversations

  val filteredGeneratedImages: List<GeneratedImageEntity>
    get() {
      val q = searchQuery.trim()
      if (q.isEmpty()) return generatedImages
      return generatedImages.filter {
        it.originalPrompt.contains(q, ignoreCase = true) ||
          it.enhancedPrompt.contains(q, ignoreCase = true) ||
          it.modelUsed.contains(q, ignoreCase = true)
      }
    }
}

private data class HistoryTransientState(
  val searchQuery: String = "",
  val imageStatusMessage: String? = null,
  val pendingLegacySafSavePath: String? = null,
  val isBackupProcessing: Boolean = false,
  val backupStatusMessage: String? = null,
  val backupStatusIsError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
  private val application: Application,
  private val aiRepository: AiRepository,
  private val settingsRepository: SettingsRepository,
  private val imageStorageManager: ImageStorageManager,
) : ViewModel() {

  private val transientFlow = MutableStateFlow(HistoryTransientState())

  private val conversationSummariesFlow =
    transientFlow
      .map { it.searchQuery }
      .distinctUntilChanged()
      .flatMapLatest { query -> aiRepository.observeConversationSummaries(query) }

  val uiState: StateFlow<HistoryUiState> =
    combine(
        conversationSummariesFlow,
        aiRepository.memoryFactsFlow,
        aiRepository.generatedImagesFlow,
        transientFlow,
        settingsRepository.settingsFlow,
      ) { conversations, facts, images, transient, settings: ZirakSettingsData ->
        HistoryUiState(
          conversations = conversations,
          memoryFacts = facts,
          generatedImages = images,
          searchQuery = transient.searchQuery,
          smartMemoryEnabled = settings.smartMemoryEnabled,
          imageStatusMessage = transient.imageStatusMessage,
          pendingLegacySafSavePath = transient.pendingLegacySafSavePath,
          isBackupProcessing = transient.isBackupProcessing,
          backupStatusMessage = transient.backupStatusMessage,
          backupStatusIsError = transient.backupStatusIsError,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(),
      )

  fun setSearchQuery(query: String) {
    transientFlow.update { it.copy(searchQuery = query) }
  }

  fun togglePinConversation(id: Long, currentlyPinned: Boolean) {
    viewModelScope.launch { aiRepository.setConversationPinned(id, !currentlyPinned) }
  }

  fun renameConversation(id: Long, newTitle: String) {
    viewModelScope.launch { aiRepository.renameConversation(id, newTitle) }
  }

  fun deleteConversation(id: Long) {
    viewModelScope.launch { aiRepository.deleteConversation(id) }
  }

  fun toggleSmartMemory(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setSmartMemoryEnabled(enabled) }
  }

  fun addMemoryFact(content: String, category: String) {
    viewModelScope.launch { aiRepository.addMemoryFact(content, category) }
  }

  fun updateMemoryFact(fact: MemoryFactEntity) {
    viewModelScope.launch { aiRepository.updateMemoryFact(fact) }
  }

  fun deleteMemoryFact(id: Long) {
    viewModelScope.launch { aiRepository.deleteMemoryFact(id) }
  }

  fun exportEncryptedBackup(destinationUri: Uri, passphrase: String) {
    viewModelScope.launch {
      transientFlow.update {
        it.copy(isBackupProcessing = true, backupStatusMessage = null, backupStatusIsError = false)
      }
      val outcome =
        withContext(Dispatchers.IO) {
          runCatching {
            val payload = aiRepository.buildBackupPayload(BuildConfig.VERSION_NAME)
            val encryptedBytes =
              EncryptedBackupManager.encryptPayload(payload, passphrase).getOrThrow()
            val outStream =
              application.contentResolver.openOutputStream(destinationUri)
                ?: throw IllegalStateException("دسترسی به مسیر ذخیره‌سازی فایل ممکن نشد.")
            outStream.use { it.write(encryptedBytes) }
            val totalMessages = payload.conversations.sumOf { it.messages.size }
            "پشتیبان رمزنگاری‌شده با موفقیت ذخیره شد (${payload.conversations.size} گفت‌وگو، $totalMessages پیام و ${payload.memoryFacts.size} حافظه)."
          }
        }
      outcome
        .onSuccess { msg ->
          transientFlow.update {
            it.copy(
              isBackupProcessing = false,
              backupStatusMessage = msg,
              backupStatusIsError = false,
            )
          }
        }
        .onFailure { err ->
          transientFlow.update {
            it.copy(
              isBackupProcessing = false,
              backupStatusMessage = err.localizedMessage ?: "خطا در ساخت فایل پشتیبان.",
              backupStatusIsError = true,
            )
          }
        }
    }
  }

  fun importEncryptedBackup(sourceUri: Uri, passphrase: String, replaceExisting: Boolean) {
    viewModelScope.launch {
      transientFlow.update {
        it.copy(isBackupProcessing = true, backupStatusMessage = null, backupStatusIsError = false)
      }
      val outcome =
        withContext(Dispatchers.IO) {
          runCatching {
            val inputStream =
              application.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("خواندن فایل پشتیبان ممکن نشد.")
            val rawBytes = inputStream.use { stream ->
              val buffer = stream.readBytes()
              if (buffer.size > MAX_BACKUP_FILE_BYTES) {
                throw IllegalArgumentException("حجم فایل پشتیبان بیش از حد مجاز است.")
              }
              buffer
            }
            val payload = EncryptedBackupManager.decryptPayload(rawBytes, passphrase).getOrThrow()
            aiRepository.restoreBackupPayload(payload, replaceExisting = replaceExisting)
          }
        }
      outcome
        .onSuccess { summary ->
          val modeFa = if (summary.replacedExisting) "جایگزین" else "ادغام"
          transientFlow.update {
            it.copy(
              isBackupProcessing = false,
              backupStatusMessage =
                "بازیابی ($modeFa) انجام شد: ${summary.conversationsRestored} گفت‌وگو، ${summary.messagesRestored} پیام و ${summary.memoryFactsRestored} مورد حافظه اضافه شدند.",
              backupStatusIsError = false,
            )
          }
        }
        .onFailure { err ->
          transientFlow.update {
            it.copy(
              isBackupProcessing = false,
              backupStatusMessage = err.localizedMessage ?: "بازیابی فایل پشتیبان ناموفق بود.",
              backupStatusIsError = true,
            )
          }
        }
    }
  }

  fun clearBackupStatus() {
    transientFlow.update { it.copy(backupStatusMessage = null, backupStatusIsError = false) }
  }

  fun saveImageToGallery(image: GeneratedImageEntity) {
    viewModelScope.launch {
      imageStorageManager
        .saveToPublicGallery(image.localFilePath)
        .onSuccess { msg -> transientFlow.update { it.copy(imageStatusMessage = msg) } }
        .onFailure { err ->
          if (err is UnsupportedOperationException && err.message == "LEGACY_API_USE_SAF") {
            transientFlow.update { it.copy(pendingLegacySafSavePath = image.localFilePath) }
          } else {
            transientFlow.update {
              it.copy(imageStatusMessage = err.localizedMessage ?: "ذخیره در گالری ناموفق بود.")
            }
          }
        }
    }
  }

  fun completeLegacySafSave(destinationUri: Uri?) {
    val path = transientFlow.value.pendingLegacySafSavePath
    transientFlow.update { it.copy(pendingLegacySafSavePath = null) }
    if (path == null || destinationUri == null) return
    viewModelScope.launch {
      imageStorageManager
        .copyImageToDocumentUri(path, destinationUri)
        .onSuccess { msg -> transientFlow.update { it.copy(imageStatusMessage = msg) } }
        .onFailure { err ->
          transientFlow.update {
            it.copy(imageStatusMessage = err.localizedMessage ?: "ذخیره تصویر ناموفق بود.")
          }
        }
    }
  }

  fun shareGeneratedImage(image: GeneratedImageEntity) {
    imageStorageManager.shareImage(image.localFilePath, image.originalPrompt).onFailure { err ->
      transientFlow.update {
        it.copy(imageStatusMessage = err.localizedMessage ?: "اشتراک‌گذاری ناموفق بود.")
      }
    }
  }

  fun deleteGeneratedImage(image: GeneratedImageEntity) {
    viewModelScope.launch {
      aiRepository.deleteGeneratedImage(image)
      transientFlow.update { it.copy(imageStatusMessage = "تصویر از آرشیو حذف شد.") }
    }
  }

  fun clearImageStatus() {
    transientFlow.update { it.copy(imageStatusMessage = null) }
  }

  class Factory(
    private val application: Application,
    private val aiRepository: AiRepository,
    private val settingsRepository: SettingsRepository,
    private val imageStorageManager: ImageStorageManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(HistoryViewModel::class.java)) {
        return HistoryViewModel(application, aiRepository, settingsRepository, imageStorageManager)
          as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }

  companion object {
    private const val MAX_BACKUP_FILE_BYTES = 25 * 1024 * 1024
  }
}
