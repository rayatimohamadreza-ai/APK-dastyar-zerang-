package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.model.PersianPromptLibraryCatalog
import com.example.model.PromptCategory
import com.example.model.PromptTemplateItem
import com.example.model.WakeWordMode
import com.example.ui.theme.NeonAccent
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SettingsUiState {
  data object Loading : SettingsUiState

  data class Ready(val settings: ZirakSettingsData) : SettingsUiState
}

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

  val uiState: StateFlow<SettingsUiState> =
    repository.settingsFlow
      .map<ZirakSettingsData, SettingsUiState> { SettingsUiState.Ready(it) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState.Loading,
      )

  fun selectAccent(accent: NeonAccent) {
    viewModelScope.launch { repository.setNeonAccent(accent) }
  }

  fun setLightAnimationsEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setLightAnimationsEnabled(enabled) }
  }

  fun setSmartMemoryEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setSmartMemoryEnabled(enabled) }
  }

  fun setAutoSelectModelEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoSelectModelEnabled(enabled) }
  }

  fun setUseBuiltInGemini(enabled: Boolean) {
    viewModelScope.launch { repository.setUseBuiltInGemini(enabled) }
  }

  fun setBuiltInGeminiModelId(modelId: String) {
    viewModelScope.launch { repository.setBuiltInGeminiModelId(modelId) }
  }

  fun selectVoiceProfile(profileId: String) {
    viewModelScope.launch { repository.setVoiceProfileId(profileId) }
  }

  fun setTtsSpeed(speed: Float) {
    viewModelScope.launch { repository.setTtsSpeed(speed) }
  }

  fun setTtsVolume(volume: Float) {
    viewModelScope.launch { repository.setTtsVolume(volume) }
  }

  fun selectTtsEngine(packageName: String) {
    viewModelScope.launch { repository.setPreferredTtsEnginePackage(packageName) }
  }

  fun setAutoSpeakVoiceReplies(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoSpeakVoiceReplies(enabled) }
  }

  fun setAutoSendVoiceTranscript(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoSendVoiceTranscript(enabled) }
  }

  fun setWakeWordEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setWakeWordEnabled(enabled) }
  }

  fun setWakeWordMode(mode: WakeWordMode) {
    viewModelScope.launch { repository.setWakeWordMode(mode) }
  }

  fun setLiveSilenceTimeoutMs(timeoutMs: Int) {
    viewModelScope.launch { repository.setLiveSilenceTimeoutMs(timeoutMs) }
  }

  fun setBargeInEnabled(enabled: Boolean) {
    viewModelScope.launch { repository.setBargeInEnabled(enabled) }
  }

  fun setBargeInSensitivity(sensitivity: Float) {
    viewModelScope.launch { repository.setBargeInSensitivity(sensitivity) }
  }

  fun setAutoResumeAfterTts(enabled: Boolean) {
    viewModelScope.launch { repository.setAutoResumeAfterTts(enabled) }
  }

  fun saveCustomPromptTemplate(title: String, category: PromptCategory, templateText: String) {
    val cleanTitle = title.trim()
    val cleanText = templateText.trim()
    if (cleanTitle.isEmpty() || cleanText.isEmpty()) return
    val currentSettings = (uiState.value as? SettingsUiState.Ready)?.settings ?: return
    val current =
      PersianPromptLibraryCatalog.decodeCustomTemplates(currentSettings.customPromptTemplatesJson)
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
      repository.setCustomPromptTemplatesJson(
        PersianPromptLibraryCatalog.encodeCustomTemplates(updated)
      )
    }
  }

  fun deleteCustomPromptTemplate(templateId: String) {
    val currentSettings = (uiState.value as? SettingsUiState.Ready)?.settings ?: return
    val updated =
      PersianPromptLibraryCatalog.decodeCustomTemplates(currentSettings.customPromptTemplatesJson)
        .filterNot { it.id == templateId }
    viewModelScope.launch {
      repository.setCustomPromptTemplatesJson(
        PersianPromptLibraryCatalog.encodeCustomTemplates(updated)
      )
    }
  }

  class Factory(private val repository: SettingsRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
        return SettingsViewModel(repository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
