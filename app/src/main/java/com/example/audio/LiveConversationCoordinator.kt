package com.example.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates exclusive microphone access between foreground LiveConversation and
 * background/standby ZirakWakeWordService so Xiaomi/MIUI SpeechRecognizer never conflicts.
 */
object LiveConversationCoordinator {
  private val _isLiveSessionActive = MutableStateFlow(false)
  val isLiveSessionActive: StateFlow<Boolean> = _isLiveSessionActive.asStateFlow()

  fun setLiveSessionActive(active: Boolean) {
    _isLiveSessionActive.value = active
  }
}
