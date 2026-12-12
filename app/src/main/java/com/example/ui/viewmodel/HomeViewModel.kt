package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.example.model.AssistantSection
import com.example.model.ZirakSectionsCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HomeUiState(
  val sections: List<AssistantSection> = ZirakSectionsCatalog.allSections,
  val isOfflineReady: Boolean = true,
  val currentStageLabel: String = "نسخه ۱.۰",
)

class HomeViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(HomeUiState())
  val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
}
