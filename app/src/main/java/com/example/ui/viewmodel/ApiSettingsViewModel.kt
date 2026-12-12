package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.model.AiEngineMode
import com.example.model.AiModelInfo
import com.example.model.AiProviderType
import com.example.model.ApiProfileUi
import com.example.model.BuiltInGeminiCatalog
import com.example.model.ConnectionTestResult
import com.example.model.KeylessPublicCatalog
import com.example.model.ModelCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ModelFilter(val labelFa: String) {
  ALL("همه"),
  FREE_ONLY("فقط رایگان"),
  CHAT("گفت‌وگو"),
  REASONING("استدلال"),
  CODING("برنامه‌نویسی"),
  VISION("تصویر"),
}

data class ApiSettingsUiState(
  val aiEngineMode: AiEngineMode = AiEngineMode.BUILT_IN_GEMINI,
  val useBuiltInGemini: Boolean = true,
  val builtInGeminiModelId: String = BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL,
  val keylessChatModelId: String = KeylessPublicCatalog.DEFAULT_CHAT_MODEL,
  val profiles: List<ApiProfileUi> = emptyList(),
  val inspectedProfileId: Long? = null,
  val modelsForInspectedProfile: List<AiModelInfo> = emptyList(),
  val selectedFilter: ModelFilter = ModelFilter.ALL,
  val modelSearchQuery: String = "",
  val isTestingConnection: Boolean = false,
  val testResult: ConnectionTestResult? = null,
  val editorError: String? = null,
) {
  val filteredModels: List<AiModelInfo>
    get() =
      modelsForInspectedProfile.filter { model ->
        val matchesFilter =
          when (selectedFilter) {
            ModelFilter.ALL -> true
            ModelFilter.FREE_ONLY -> model.isFree
            ModelFilter.CHAT -> model.category == ModelCategory.CHAT
            ModelFilter.REASONING -> model.category == ModelCategory.REASONING
            ModelFilter.CODING -> model.category == ModelCategory.CODING
            ModelFilter.VISION -> model.supportsVision || model.category == ModelCategory.VISION
          }
        val q = modelSearchQuery.trim()
        val matchesQuery =
          q.isEmpty() ||
            model.modelId.contains(q, ignoreCase = true) ||
            model.displayName.contains(q, ignoreCase = true)
        matchesFilter && matchesQuery
      }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ApiSettingsViewModel(
  private val repository: AiRepository,
  private val settingsRepository: SettingsRepository,
) : ViewModel() {

  private val inspectedProfileIdFlow = MutableStateFlow<Long?>(null)
  private val filterFlow = MutableStateFlow(ModelFilter.ALL)
  private val searchFlow = MutableStateFlow("")
  private val isTestingFlow = MutableStateFlow(false)
  private val testResultFlow = MutableStateFlow<ConnectionTestResult?>(null)
  private val editorErrorFlow = MutableStateFlow<String?>(null)

  private val modelsFlow =
    combine(repository.profilesFlow, inspectedProfileIdFlow) { profiles, selectedId ->
        selectedId ?: profiles.firstOrNull { it.isDefault }?.id ?: profiles.firstOrNull()?.id
      }
      .flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeModelsForProfile(id)
      }

  val uiState: StateFlow<ApiSettingsUiState> =
    combine(
        settingsRepository.settingsFlow,
        repository.profilesFlow,
        inspectedProfileIdFlow,
        modelsFlow,
        filterFlow,
        searchFlow,
        isTestingFlow,
        testResultFlow,
        editorErrorFlow,
      ) { values ->
        val settings = values[0] as ZirakSettingsData
        @Suppress("UNCHECKED_CAST")
        val profiles = values[1] as List<ApiProfileUi>
        val inspectedId = values[2] as Long?
        @Suppress("UNCHECKED_CAST")
        val models = values[3] as List<AiModelInfo>
        val filter = values[4] as ModelFilter
        val query = values[5] as String
        val testing = values[6] as Boolean
        val testRes = values[7] as ConnectionTestResult?
        val err = values[8] as String?

        val resolvedId =
          inspectedId?.takeIf { id -> profiles.any { it.id == id } }
            ?: profiles.firstOrNull { it.isDefault }?.id
            ?: profiles.firstOrNull()?.id

        ApiSettingsUiState(
          aiEngineMode = settings.aiEngineMode,
          useBuiltInGemini = settings.useBuiltInGemini,
          builtInGeminiModelId = settings.builtInGeminiModelId,
          keylessChatModelId = settings.keylessChatModelId,
          profiles = profiles,
          inspectedProfileId = resolvedId,
          modelsForInspectedProfile = models,
          selectedFilter = filter,
          modelSearchQuery = query,
          isTestingConnection = testing,
          testResult = testRes,
          editorError = err,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ApiSettingsUiState(),
      )

  fun setAiEngineMode(mode: AiEngineMode) {
    viewModelScope.launch { settingsRepository.setAiEngineMode(mode) }
  }

  fun setUseBuiltInGemini(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(
        if (enabled) AiEngineMode.BUILT_IN_GEMINI else AiEngineMode.CUSTOM_PROFILE
      )
    }
  }

  fun selectBuiltInGeminiModel(modelId: String) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.BUILT_IN_GEMINI)
      settingsRepository.setBuiltInGeminiModelId(modelId)
    }
  }

  fun selectKeylessChatModel(modelId: String) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.KEYLESS_PUBLIC)
      settingsRepository.setKeylessChatModelId(modelId)
    }
  }

  fun inspectProfile(profileId: Long) {
    inspectedProfileIdFlow.value = profileId
    testResultFlow.value = null
  }

  fun setModelFilter(filter: ModelFilter) {
    filterFlow.value = filter
  }

  fun setModelSearchQuery(query: String) {
    searchFlow.value = query
  }

  fun clearMessages() {
    testResultFlow.value = null
    editorErrorFlow.value = null
  }

  fun saveProfile(
    editingProfileId: Long?,
    name: String,
    providerType: AiProviderType,
    rawApiKey: String,
    baseUrl: String,
    selectedModelId: String,
    isDefault: Boolean,
    autoFallbackEnabled: Boolean,
    onSaved: (Long) -> Unit,
  ) {
    viewModelScope.launch {
      try {
        editorErrorFlow.value = null
        val savedId =
          repository.saveProfile(
            editingProfileId = editingProfileId,
            name = name,
            providerType = providerType,
            rawApiKey = rawApiKey,
            baseUrl = baseUrl,
            selectedModelId = selectedModelId,
            isDefault = isDefault,
            autoFallbackEnabled = autoFallbackEnabled,
          )
        if (isDefault) {
          settingsRepository.setAiEngineMode(AiEngineMode.CUSTOM_PROFILE)
        }
        inspectedProfileIdFlow.value = savedId
        onSaved(savedId)
        if (rawApiKey.isNotBlank()) {
          testAndFetchModels(savedId)
        }
      } catch (e: Exception) {
        editorErrorFlow.value = e.message ?: "خطا در ذخیره پروفایل."
      }
    }
  }

  fun testAndFetchModels(profileId: Long) {
    viewModelScope.launch {
      isTestingFlow.value = true
      testResultFlow.value = null
      val result = repository.testAndFetchModels(profileId)
      testResultFlow.value = result
      isTestingFlow.value = false
    }
  }

  fun setDefaultProfile(profileId: Long) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.CUSTOM_PROFILE)
      repository.setDefaultProfile(profileId)
    }
  }

  fun selectModel(profileId: Long, modelId: String) {
    viewModelScope.launch {
      settingsRepository.setAiEngineMode(AiEngineMode.CUSTOM_PROFILE)
      repository.selectModelForProfile(profileId, modelId)
    }
  }

  fun deleteProfile(profileId: Long) {
    viewModelScope.launch {
      repository.deleteProfile(profileId)
      if (inspectedProfileIdFlow.value == profileId) {
        inspectedProfileIdFlow.value = null
      }
    }
  }

  class Factory(
    private val repository: AiRepository,
    private val settingsRepository: SettingsRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(ApiSettingsViewModel::class.java)) {
        return ApiSettingsViewModel(repository, settingsRepository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
