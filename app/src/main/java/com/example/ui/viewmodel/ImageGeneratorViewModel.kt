package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.local.GeneratedImageEntity
import com.example.files.ImageStorageManager
import com.example.model.AiEngineMode
import com.example.model.AiModelInfo
import com.example.model.ApiProfileUi
import com.example.model.BuiltInGeminiCatalog
import com.example.model.ImageAspectRatio
import com.example.model.ImagePromptBuilder
import com.example.model.ImageProviderSupportInfo
import com.example.model.ImageStylePreset
import com.example.model.KeylessPublicCatalog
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImageGeneratorUiState(
  val engineMode: AiEngineMode = AiEngineMode.BUILT_IN_GEMINI,
  val builtInTextModelId: String = BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL,
  val keylessChatModelId: String = KeylessPublicCatalog.DEFAULT_CHAT_MODEL,
  val profiles: List<ApiProfileUi> = emptyList(),
  val selectedProfileId: Long? = null,
  val cachedModels: List<AiModelInfo> = emptyList(),
  val supportInfo: ImageProviderSupportInfo? = null,
  val selectedModelId: String = BuiltInGeminiCatalog.DEFAULT_IMAGE_MODEL,
  val customModelInput: String = "",
  val isFreeTierSelected: Boolean = false,
  val promptInput: String = "",
  val enhancedEnglishPrompt: String = "",
  val selectedStyle: ImageStylePreset = ImageStylePreset.REALISTIC,
  val selectedAspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE_1_1,
  val isEnhancingPrompt: Boolean = false,
  val isGenerating: Boolean = false,
  val recentImages: List<GeneratedImageEntity> = emptyList(),
  val activePreviewImage: GeneratedImageEntity? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val pendingLegacySafSavePath: String? = null,
) {
  val useBuiltInEngine: Boolean
    get() = engineMode == AiEngineMode.BUILT_IN_GEMINI

  val selectedProfile: ApiProfileUi?
    get() =
      if (engineMode != AiEngineMode.CUSTOM_PROFILE) null
      else
        profiles.firstOrNull { it.id == selectedProfileId }
          ?: profiles.firstOrNull { it.isDefault }
          ?: profiles.firstOrNull()

  val effectiveModelId: String
    get() = customModelInput.trim().ifBlank { selectedModelId.trim() }
}

private data class ImageDraftState(
  val engineModeOverride: AiEngineMode? = null,
  val selectedProfileId: Long? = null,
  val selectedModelId: String = "",
  val customModelInput: String = "",
  val promptInput: String = "",
  val enhancedEnglishPrompt: String = "",
  val selectedStyle: ImageStylePreset = ImageStylePreset.REALISTIC,
  val selectedAspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE_1_1,
  val isEnhancingPrompt: Boolean = false,
  val isGenerating: Boolean = false,
  val activeImageId: Long? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
  val pendingLegacySafSavePath: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ImageGeneratorViewModel(
  private val aiRepository: AiRepository,
  private val settingsRepository: SettingsRepository,
  private val imageStorageManager: ImageStorageManager,
) : ViewModel() {

  private val draftFlow = MutableStateFlow(ImageDraftState())
  private var generationJob: Job? = null

  private val resolvedProfileFlow =
    combine(aiRepository.profilesFlow, draftFlow) { profiles, draft ->
      profiles.firstOrNull { it.id == draft.selectedProfileId }
        ?: profiles.firstOrNull { it.isDefault }
        ?: profiles.firstOrNull()
    }

  private val cachedModelsFlow =
    resolvedProfileFlow.flatMapLatest { profile ->
      if (profile == null) flowOf(emptyList()) else aiRepository.observeModelsForProfile(profile.id)
    }

  val uiState: StateFlow<ImageGeneratorUiState> =
    combine(
        aiRepository.profilesFlow,
        cachedModelsFlow,
        aiRepository.generatedImagesFlow,
        settingsRepository.settingsFlow,
        draftFlow,
      ) { profiles, cachedModels, images, settings, draft ->
        val requestedEngine = draft.engineModeOverride ?: settings.aiEngineMode
        val engineMode =
          if (requestedEngine == AiEngineMode.CUSTOM_PROFILE && profiles.isEmpty()) {
            AiEngineMode.KEYLESS_PUBLIC
          } else {
            requestedEngine
          }

        val activeProfile =
          if (engineMode != AiEngineMode.CUSTOM_PROFILE) null
          else
            profiles.firstOrNull { it.id == draft.selectedProfileId }
              ?: profiles.firstOrNull { it.isDefault }
              ?: profiles.firstOrNull()

        val supportInfo =
          when (engineMode) {
            AiEngineMode.BUILT_IN_GEMINI -> ImagePromptBuilder.builtInGeminiImageSupport()
            AiEngineMode.KEYLESS_PUBLIC -> ImagePromptBuilder.keylessPublicImageSupport()
            AiEngineMode.CUSTOM_PROFILE ->
              activeProfile?.let {
                ImagePromptBuilder.inspectProviderSupport(it.providerType, cachedModels)
              }
          }

        val resolvedModel =
          when {
            draft.selectedModelId.isNotBlank() &&
              supportInfo?.suggestedModels?.any { it.modelId == draft.selectedModelId } == true ->
              draft.selectedModelId
            engineMode == AiEngineMode.BUILT_IN_GEMINI -> settings.builtInImageModelId
            engineMode == AiEngineMode.KEYLESS_PUBLIC -> settings.keylessImageModelId
            else -> supportInfo?.suggestedModels?.firstOrNull()?.modelId.orEmpty()
          }

        val effectiveModel = draft.customModelInput.trim().ifBlank { resolvedModel }
        val matchedSuggested =
          supportInfo?.suggestedModels?.firstOrNull { it.modelId == effectiveModel }
        val isFreeTier =
          when (engineMode) {
            AiEngineMode.KEYLESS_PUBLIC -> true
            AiEngineMode.BUILT_IN_GEMINI -> false
            AiEngineMode.CUSTOM_PROFILE ->
              matchedSuggested?.isFreeTier ?: effectiveModel.endsWith(":free", ignoreCase = true)
          }

        val preview =
          images.firstOrNull { it.id == draft.activeImageId } ?: images.firstOrNull()

        ImageGeneratorUiState(
          engineMode = engineMode,
          builtInTextModelId = settings.builtInGeminiModelId,
          keylessChatModelId = settings.keylessChatModelId,
          profiles = profiles,
          selectedProfileId = activeProfile?.id,
          cachedModels = cachedModels,
          supportInfo = supportInfo,
          selectedModelId = resolvedModel,
          customModelInput = draft.customModelInput,
          isFreeTierSelected = isFreeTier,
          promptInput = draft.promptInput,
          enhancedEnglishPrompt = draft.enhancedEnglishPrompt,
          selectedStyle = draft.selectedStyle,
          selectedAspectRatio = draft.selectedAspectRatio,
          isEnhancingPrompt = draft.isEnhancingPrompt,
          isGenerating = draft.isGenerating,
          recentImages = images,
          activePreviewImage = preview,
          statusMessage = draft.statusMessage,
          errorMessage = draft.errorMessage,
          pendingLegacySafSavePath = draft.pendingLegacySafSavePath,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ImageGeneratorUiState(),
      )

  fun selectBuiltInEngine() {
    draftFlow.update {
      it.copy(
        engineModeOverride = AiEngineMode.BUILT_IN_GEMINI,
        selectedModelId = BuiltInGeminiCatalog.DEFAULT_IMAGE_MODEL,
        customModelInput = "",
        errorMessage = null,
        statusMessage = null,
      )
    }
  }

  fun selectKeylessEngine() {
    draftFlow.update {
      it.copy(
        engineModeOverride = AiEngineMode.KEYLESS_PUBLIC,
        selectedModelId = KeylessPublicCatalog.DEFAULT_IMAGE_MODEL,
        customModelInput = "",
        errorMessage = null,
        statusMessage = null,
      )
    }
  }

  fun selectProfile(profileId: Long) {
    draftFlow.update {
      it.copy(
        engineModeOverride = AiEngineMode.CUSTOM_PROFILE,
        selectedProfileId = profileId,
        selectedModelId = "",
        customModelInput = "",
        errorMessage = null,
        statusMessage = null,
      )
    }
  }

  fun selectModel(modelId: String) {
    draftFlow.update {
      it.copy(selectedModelId = modelId, customModelInput = "", errorMessage = null)
    }
    when (uiState.value.engineMode) {
      AiEngineMode.BUILT_IN_GEMINI ->
        viewModelScope.launch { settingsRepository.setBuiltInImageModelId(modelId) }
      AiEngineMode.KEYLESS_PUBLIC ->
        viewModelScope.launch { settingsRepository.setKeylessImageModelId(modelId) }
      AiEngineMode.CUSTOM_PROFILE -> Unit
    }
  }

  fun updateCustomModel(modelId: String) {
    draftFlow.update { it.copy(customModelInput = modelId, errorMessage = null) }
  }

  fun updatePromptInput(text: String) {
    draftFlow.update { it.copy(promptInput = text, errorMessage = null) }
  }

  fun updateEnhancedPrompt(text: String) {
    draftFlow.update { it.copy(enhancedEnglishPrompt = text, errorMessage = null) }
  }

  fun selectStyle(style: ImageStylePreset) {
    draftFlow.update { it.copy(selectedStyle = style) }
  }

  fun selectAspectRatio(ratio: ImageAspectRatio) {
    draftFlow.update { it.copy(selectedAspectRatio = ratio) }
  }

  fun selectPreviewImage(imageId: Long) {
    draftFlow.update { it.copy(activeImageId = imageId) }
  }

  fun clearMessages() {
    draftFlow.update { it.copy(statusMessage = null, errorMessage = null) }
  }

  fun applyOfflinePromptTemplate() {
    val state = uiState.value
    if (state.promptInput.isBlank()) {
      draftFlow.update { it.copy(errorMessage = "ابتدا ایده یا توضیح تصویر را بنویسید.") }
      return
    }
    val built =
      ImagePromptBuilder.buildOfflinePromptTemplate(
        userPrompt = state.promptInput,
        style = state.selectedStyle,
        aspectRatio = state.selectedAspectRatio,
      )
    draftFlow.update {
      it.copy(
        enhancedEnglishPrompt = built,
        statusMessage = "قالب پرامپت آفلاین با سبک ${state.selectedStyle.labelFa} آماده شد.",
        errorMessage = null,
      )
    }
  }

  fun enhancePromptWithAi() {
    val state = uiState.value
    if (state.promptInput.isBlank()) {
      draftFlow.update { it.copy(errorMessage = "ابتدا ایده تصویر را به فارسی یا انگلیسی بنویسید.") }
      return
    }
    if (state.engineMode == AiEngineMode.CUSTOM_PROFILE && state.profiles.isEmpty()) {
      applyOfflinePromptTemplate()
      return
    }
    viewModelScope.launch {
      draftFlow.update { it.copy(isEnhancingPrompt = true, errorMessage = null, statusMessage = null) }
      try {
        val (enhanced, usedModel) =
          when (state.engineMode) {
            AiEngineMode.BUILT_IN_GEMINI ->
              try {
                aiRepository.enhanceImagePromptWithBuiltInGemini(
                  userPrompt = state.promptInput,
                  style = state.selectedStyle,
                  modelId = state.builtInTextModelId,
                )
              } catch (ce: CancellationException) {
                throw ce
              } catch (e: Exception) {
                if (AiRepository.isBuiltInQuotaOrBillingError(e)) {
                  aiRepository.enhanceImagePromptWithKeyless(
                    userPrompt = state.promptInput,
                    style = state.selectedStyle,
                    modelId = state.keylessChatModelId,
                  )
                } else {
                  throw e
                }
              }
            AiEngineMode.KEYLESS_PUBLIC ->
              aiRepository.enhanceImagePromptWithKeyless(
                userPrompt = state.promptInput,
                style = state.selectedStyle,
                modelId = state.keylessChatModelId,
              )
            AiEngineMode.CUSTOM_PROFILE ->
              aiRepository.enhanceImagePromptToEnglish(
                userPrompt = state.promptInput,
                style = state.selectedStyle,
                preferredProfileId = state.selectedProfileId,
              )
          }
        draftFlow.update {
          it.copy(
            enhancedEnglishPrompt = enhanced,
            isEnhancingPrompt = false,
            statusMessage = "پرامپت تصویرسازی به انگلیسی دقیق تبدیل شد ($usedModel).",
          )
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (e: Exception) {
        draftFlow.update {
          it.copy(
            isEnhancingPrompt = false,
            errorMessage = e.localizedMessage ?: "خطا در بهینه‌سازی پرامپت با هوش مصنوعی.",
          )
        }
      }
    }
  }

  fun generateImage() {
    val state = uiState.value
    val profile = state.selectedProfile
    if (state.engineMode == AiEngineMode.CUSTOM_PROFILE && profile == null) {
      draftFlow.update {
        it.copy(
          errorMessage =
            "ابتدا «مدل رایگان بدون کلید (FLUX)» یا «Gemini داخلی» را انتخاب کنید یا در تنظیمات API یک پروفایل ثبت نمایید."
        )
      }
      return
    }
    if (state.supportInfo?.supportsImageGeneration != true) {
      draftFlow.update {
        it.copy(
          errorMessage =
            state.supportInfo?.disclosureFa ?: "سرویس‌دهنده انتخابی از ساخت تصویر پشتیبانی نمی‌کند."
        )
      }
      return
    }
    if (state.promptInput.isBlank() && state.enhancedEnglishPrompt.isBlank()) {
      draftFlow.update { it.copy(errorMessage = "لطفاً توصیف تصویر مورد نظر را وارد کنید.") }
      return
    }
    val modelId = state.effectiveModelId
    if (modelId.isBlank()) {
      draftFlow.update { it.copy(errorMessage = "یک مدل تصویرساز انتخاب یا وارد کنید.") }
      return
    }

    val finalPrompt =
      ImagePromptBuilder.buildFinalPrompt(
        userPrompt = state.promptInput,
        enhancedEnglishPrompt = state.enhancedEnglishPrompt,
        style = state.selectedStyle,
        aspectRatio = state.selectedAspectRatio,
      )

    generationJob?.cancel()
    generationJob =
      viewModelScope.launch {
        draftFlow.update {
          it.copy(isGenerating = true, errorMessage = null, statusMessage = null)
        }
        try {
          var autoSwitchedToFree = false
          val created =
            when (state.engineMode) {
              AiEngineMode.BUILT_IN_GEMINI ->
                try {
                  aiRepository.generateAndArchiveBuiltInGeminiImage(
                    modelId = modelId,
                    originalPrompt = state.promptInput.ifBlank { finalPrompt },
                    finalPrompt = finalPrompt,
                    style = state.selectedStyle,
                    aspectRatio = state.selectedAspectRatio,
                  )
                } catch (ce: CancellationException) {
                  throw ce
                } catch (e: Exception) {
                  if (AiRepository.isBuiltInQuotaOrBillingError(e)) {
                    autoSwitchedToFree = true
                    aiRepository.generateAndArchiveKeylessImage(
                      modelId = KeylessPublicCatalog.DEFAULT_IMAGE_MODEL,
                      originalPrompt = state.promptInput.ifBlank { finalPrompt },
                      finalPrompt = finalPrompt,
                      style = state.selectedStyle,
                      aspectRatio = state.selectedAspectRatio,
                    )
                  } else {
                    throw e
                  }
                }
              AiEngineMode.KEYLESS_PUBLIC ->
                aiRepository.generateAndArchiveKeylessImage(
                  modelId = modelId,
                  originalPrompt = state.promptInput.ifBlank { finalPrompt },
                  finalPrompt = finalPrompt,
                  style = state.selectedStyle,
                  aspectRatio = state.selectedAspectRatio,
                )
              AiEngineMode.CUSTOM_PROFILE ->
                aiRepository.generateAndArchiveImage(
                  profileId = profile!!.id,
                  modelId = modelId,
                  originalPrompt = state.promptInput.ifBlank { finalPrompt },
                  finalPrompt = finalPrompt,
                  style = state.selectedStyle,
                  aspectRatio = state.selectedAspectRatio,
                  isFreeTierModel = state.isFreeTierSelected,
                )
            }
          draftFlow.update {
            it.copy(
              isGenerating = false,
              activeImageId = created.id,
              statusMessage =
                if (autoSwitchedToFree) {
                  "تصویر به‌صورت خودکار با مدل رایگان بدون کلید (FLUX) ساخته و در آرشیو ذخیره شد."
                } else {
                  "تصویر با موفقیت ساخته شد و در آرشیو تاریخچه ذخیره گردید."
                },
            )
          }
        } catch (_: CancellationException) {
          draftFlow.update {
            it.copy(isGenerating = false, statusMessage = "ساخت تصویر توسط شما متوقف شد.")
          }
        } catch (e: Exception) {
          draftFlow.update {
            it.copy(
              isGenerating = false,
              errorMessage = e.localizedMessage ?: "خطا در تولید تصویر از سرور.",
            )
          }
        }
      }
  }

  fun cancelGeneration() {
    generationJob?.cancel()
  }

  fun saveImageToGallery(image: GeneratedImageEntity) {
    viewModelScope.launch {
      val result = imageStorageManager.saveToPublicGallery(image.localFilePath)
      result
        .onSuccess { msg -> draftFlow.update { it.copy(statusMessage = msg, errorMessage = null) } }
        .onFailure { err ->
          if (err is UnsupportedOperationException && err.message == "LEGACY_API_USE_SAF") {
            draftFlow.update { it.copy(pendingLegacySafSavePath = image.localFilePath) }
          } else {
            draftFlow.update {
              it.copy(errorMessage = err.localizedMessage ?: "ذخیره در گالری ناموفق بود.")
            }
          }
        }
    }
  }

  fun completeLegacySafSave(destinationUri: Uri?) {
    val path = draftFlow.value.pendingLegacySafSavePath
    draftFlow.update { it.copy(pendingLegacySafSavePath = null) }
    if (path == null || destinationUri == null) return
    viewModelScope.launch {
      imageStorageManager
        .copyImageToDocumentUri(path, destinationUri)
        .onSuccess { msg -> draftFlow.update { it.copy(statusMessage = msg, errorMessage = null) } }
        .onFailure { err ->
          draftFlow.update {
            it.copy(errorMessage = err.localizedMessage ?: "ذخیره تصویر ناموفق بود.")
          }
        }
    }
  }

  fun shareImage(image: GeneratedImageEntity) {
    imageStorageManager.shareImage(image.localFilePath, image.originalPrompt).onFailure { err ->
      draftFlow.update {
        it.copy(errorMessage = err.localizedMessage ?: "باز کردن پنجره اشتراک‌گذاری ناموفق بود.")
      }
    }
  }

  fun deleteImage(image: GeneratedImageEntity) {
    viewModelScope.launch {
      aiRepository.deleteGeneratedImage(image)
      draftFlow.update {
        it.copy(
          activeImageId = if (it.activeImageId == image.id) null else it.activeImageId,
          statusMessage = "تصویر از آرشیو حذف شد.",
        )
      }
    }
  }

  class Factory(
    private val aiRepository: AiRepository,
    private val settingsRepository: SettingsRepository,
    private val imageStorageManager: ImageStorageManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(ImageGeneratorViewModel::class.java)) {
        return ImageGeneratorViewModel(aiRepository, settingsRepository, imageStorageManager) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
