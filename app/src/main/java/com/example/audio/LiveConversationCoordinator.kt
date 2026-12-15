package com.example.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates exclusive microphone access between foreground audio consumers (LiveConversation,
 * PersianSttManager, AudioRecordVoiceManager) and background/standby ZirakWakeWordService so
 * MIUI/Android SpeechRecognizer & AudioRecord never collide.
 */
object LiveConversationCoordinator {
  private val lock = Any()
  private val activeMicOwners = mutableSetOf<String>()

  private val _isLiveSessionActive = MutableStateFlow(false)
  val isLiveSessionActive: StateFlow<Boolean> = _isLiveSessionActive.asStateFlow()

  private val _shouldPauseWakeWord = MutableStateFlow(false)
  val shouldPauseWakeWord: StateFlow<Boolean> = _shouldPauseWakeWord.asStateFlow()

  fun setLiveSessionActive(active: Boolean) {
    synchronized(lock) {
      _isLiveSessionActive.value = active
      if (active) {
        activeMicOwners.add(OWNER_LIVE_SESSION)
      } else {
        activeMicOwners.remove(OWNER_LIVE_SESSION)
      }
      _shouldPauseWakeWord.value = _isLiveSessionActive.value || activeMicOwners.isNotEmpty()
    }
  }

  fun setMicOwnerActive(ownerId: String, active: Boolean) {
    val cleanId = ownerId.trim()
    if (cleanId.isEmpty()) return
    synchronized(lock) {
      if (active) {
        activeMicOwners.add(cleanId)
      } else {
        activeMicOwners.remove(cleanId)
      }
      _shouldPauseWakeWord.value = _isLiveSessionActive.value || activeMicOwners.isNotEmpty()
    }
  }

  fun isWakeWordPaused(): Boolean = _shouldPauseWakeWord.value

  internal fun resetForTest() {
    synchronized(lock) {
      activeMicOwners.clear()
      _isLiveSessionActive.value = false
      _shouldPauseWakeWord.value = false
    }
  }

  private const val OWNER_LIVE_SESSION = "live_conversation"
}
