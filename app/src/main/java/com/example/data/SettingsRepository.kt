package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiEngineMode
import com.example.model.BuiltInGeminiCatalog
import com.example.model.KeylessPublicCatalog
import com.example.model.PersianResponseSpeedMode
import com.example.model.PersianVoiceProfiles
import com.example.model.WakeWordMode
import com.example.ui.theme.NeonAccent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zirakSettingsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "zirak_settings")

data class ZirakSettingsData(
  val selectedAccent: NeonAccent = NeonAccent.CYAN,
  val lightAnimationsEnabled: Boolean = true,
  val smartMemoryEnabled: Boolean = true,
  val autoSelectModelEnabled: Boolean = true,
  val selectedVoiceProfileId: String = PersianVoiceProfiles.all.first().id,
  val ttsSpeed: Float = 1.0f,
  val ttsVolume: Float = 1.0f,
  val preferredTtsEnginePackage: String = "",
  val autoSpeakVoiceReplies: Boolean = true,
  val autoSpeakTextChat: Boolean = false,
  val autoSendVoiceTranscript: Boolean = true,
  val wakeWordEnabled: Boolean = false,
  val wakeWordMode: WakeWordMode = WakeWordMode.BOTH,
  val liveSilenceTimeoutMs: Int = 1500,
  val bargeInEnabled: Boolean = true,
  val bargeInSensitivity: Float = 0.55f,
  val autoResumeAfterTts: Boolean = true,
  val customAppAliasesJson: String = "[]",
  val customPromptTemplatesJson: String = "[]",
  val useBuiltInGemini: Boolean = true,
  val builtInGeminiModelId: String = BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL,
  val builtInImageModelId: String = BuiltInGeminiCatalog.DEFAULT_IMAGE_MODEL,
  val aiEngineMode: AiEngineMode = AiEngineMode.BUILT_IN_GEMINI,
  val keylessChatModelId: String = KeylessPublicCatalog.DEFAULT_CHAT_MODEL,
  val keylessImageModelId: String = KeylessPublicCatalog.DEFAULT_IMAGE_MODEL,
  val builtInWebSearchEnabled: Boolean = true,
  val responseSpeedMode: PersianResponseSpeedMode = PersianResponseSpeedMode.BALANCED,
)

class SettingsRepository(private val context: Context) {

  private object Keys {
    val SELECTED_ACCENT = stringPreferencesKey("selected_accent")
    val LIGHT_ANIMATIONS = booleanPreferencesKey("light_animations_enabled")
    val SMART_MEMORY_ENABLED = booleanPreferencesKey("smart_memory_enabled")
    val AUTO_SELECT_MODEL = booleanPreferencesKey("auto_select_model_enabled")
    val VOICE_PROFILE_ID = stringPreferencesKey("voice_profile_id")
    val TTS_SPEED = floatPreferencesKey("tts_speed")
    val TTS_VOLUME = floatPreferencesKey("tts_volume")
    val TTS_ENGINE_PKG = stringPreferencesKey("tts_engine_package")
    val AUTO_SPEAK_REPLIES = booleanPreferencesKey("auto_speak_voice_replies")
    val AUTO_SPEAK_TEXT_CHAT = booleanPreferencesKey("auto_speak_text_chat")
    val AUTO_SEND_TRANSCRIPT = booleanPreferencesKey("auto_send_voice_transcript")
    val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
    val WAKE_WORD_MODE = stringPreferencesKey("wake_word_mode")
    val LIVE_SILENCE_TIMEOUT_MS =
      androidx.datastore.preferences.core.intPreferencesKey("live_silence_timeout_ms")
    val BARGE_IN_ENABLED = booleanPreferencesKey("barge_in_enabled")
    val BARGE_IN_SENSITIVITY = floatPreferencesKey("barge_in_sensitivity")
    val AUTO_RESUME_AFTER_TTS = booleanPreferencesKey("auto_resume_after_tts")
    val CUSTOM_APP_ALIASES_JSON = stringPreferencesKey("custom_app_aliases_json")
    val CUSTOM_PROMPT_TEMPLATES_JSON = stringPreferencesKey("custom_prompt_templates_json")
    val USE_BUILT_IN_GEMINI = booleanPreferencesKey("use_built_in_gemini")
    val BUILT_IN_GEMINI_MODEL_ID = stringPreferencesKey("built_in_gemini_model_id")
    val BUILT_IN_IMAGE_MODEL_ID = stringPreferencesKey("built_in_image_model_id")
    val AI_ENGINE_MODE = stringPreferencesKey("ai_engine_mode")
    val KEYLESS_CHAT_MODEL_ID = stringPreferencesKey("keyless_chat_model_id")
    val KEYLESS_IMAGE_MODEL_ID = stringPreferencesKey("keyless_image_model_id")
    val BUILT_IN_WEB_SEARCH_ENABLED = booleanPreferencesKey("built_in_web_search_enabled")
    val RESPONSE_SPEED_MODE = stringPreferencesKey("response_speed_mode")
  }

  val settingsFlow: Flow<ZirakSettingsData> =
    context.zirakSettingsDataStore.data.map { prefs ->
      val legacyBuiltIn = prefs[Keys.USE_BUILT_IN_GEMINI] ?: true
      val resolvedMode =
        prefs[Keys.AI_ENGINE_MODE]?.let { AiEngineMode.fromId(it) }
          ?: if (legacyBuiltIn) AiEngineMode.BUILT_IN_GEMINI else AiEngineMode.CUSTOM_PROFILE

      ZirakSettingsData(
        selectedAccent = NeonAccent.fromKey(prefs[Keys.SELECTED_ACCENT]),
        lightAnimationsEnabled = prefs[Keys.LIGHT_ANIMATIONS] ?: true,
        smartMemoryEnabled = prefs[Keys.SMART_MEMORY_ENABLED] ?: true,
        autoSelectModelEnabled = prefs[Keys.AUTO_SELECT_MODEL] ?: true,
        selectedVoiceProfileId =
          prefs[Keys.VOICE_PROFILE_ID] ?: PersianVoiceProfiles.all.first().id,
        ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.6f, 1.6f),
        ttsVolume = (prefs[Keys.TTS_VOLUME] ?: 1.0f).coerceIn(0.2f, 1.0f),
        preferredTtsEnginePackage = prefs[Keys.TTS_ENGINE_PKG].orEmpty(),
        autoSpeakVoiceReplies = prefs[Keys.AUTO_SPEAK_REPLIES] ?: true,
        autoSpeakTextChat = prefs[Keys.AUTO_SPEAK_TEXT_CHAT] ?: false,
        autoSendVoiceTranscript = prefs[Keys.AUTO_SEND_TRANSCRIPT] ?: true,
        wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
        wakeWordMode = WakeWordMode.fromKey(prefs[Keys.WAKE_WORD_MODE]),
        liveSilenceTimeoutMs = (prefs[Keys.LIVE_SILENCE_TIMEOUT_MS] ?: 1500).coerceIn(1000, 3000),
        bargeInEnabled = prefs[Keys.BARGE_IN_ENABLED] ?: true,
        bargeInSensitivity = (prefs[Keys.BARGE_IN_SENSITIVITY] ?: 0.55f).coerceIn(0.25f, 0.90f),
        autoResumeAfterTts = prefs[Keys.AUTO_RESUME_AFTER_TTS] ?: true,
        customAppAliasesJson = prefs[Keys.CUSTOM_APP_ALIASES_JSON] ?: "[]",
        customPromptTemplatesJson = prefs[Keys.CUSTOM_PROMPT_TEMPLATES_JSON] ?: "[]",
        useBuiltInGemini = resolvedMode == AiEngineMode.BUILT_IN_GEMINI,
        builtInGeminiModelId =
          BuiltInGeminiCatalog.normalizeTextModel(prefs[Keys.BUILT_IN_GEMINI_MODEL_ID]),
        builtInImageModelId =
          BuiltInGeminiCatalog.normalizeImageModel(prefs[Keys.BUILT_IN_IMAGE_MODEL_ID]),
        aiEngineMode = resolvedMode,
        keylessChatModelId =
          KeylessPublicCatalog.normalizeChatModel(prefs[Keys.KEYLESS_CHAT_MODEL_ID]),
        keylessImageModelId =
          KeylessPublicCatalog.normalizeImageModel(prefs[Keys.KEYLESS_IMAGE_MODEL_ID]),
        builtInWebSearchEnabled = prefs[Keys.BUILT_IN_WEB_SEARCH_ENABLED] ?: true,
        responseSpeedMode = PersianResponseSpeedMode.fromId(prefs[Keys.RESPONSE_SPEED_MODE]),
      )
    }

  suspend fun setNeonAccent(accent: NeonAccent) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.SELECTED_ACCENT] = accent.key }
  }

  suspend fun setLightAnimationsEnabled(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.LIGHT_ANIMATIONS] = enabled }
  }

  suspend fun setSmartMemoryEnabled(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.SMART_MEMORY_ENABLED] = enabled }
  }

  suspend fun setAutoSelectModelEnabled(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.AUTO_SELECT_MODEL] = enabled }
  }

  suspend fun setVoiceProfileId(profileId: String) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.VOICE_PROFILE_ID] = profileId }
  }

  suspend fun setTtsSpeed(speed: Float) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.TTS_SPEED] = speed.coerceIn(0.6f, 1.6f)
    }
  }

  suspend fun setTtsVolume(volume: Float) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.TTS_VOLUME] = volume.coerceIn(0.2f, 1.0f)
    }
  }

  suspend fun setPreferredTtsEnginePackage(packageName: String) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.TTS_ENGINE_PKG] = packageName }
  }

  suspend fun setAutoSpeakVoiceReplies(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.AUTO_SPEAK_REPLIES] = enabled }
  }

  suspend fun setAutoSpeakTextChat(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.AUTO_SPEAK_TEXT_CHAT] = enabled }
  }

  suspend fun setAutoSendVoiceTranscript(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.AUTO_SEND_TRANSCRIPT] = enabled }
  }

  suspend fun setWakeWordEnabled(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.WAKE_WORD_ENABLED] = enabled }
  }

  suspend fun setWakeWordMode(mode: WakeWordMode) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.WAKE_WORD_MODE] = mode.key }
  }

  suspend fun setLiveSilenceTimeoutMs(timeoutMs: Int) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.LIVE_SILENCE_TIMEOUT_MS] = timeoutMs.coerceIn(1000, 3000)
    }
  }

  suspend fun setBargeInEnabled(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.BARGE_IN_ENABLED] = enabled }
  }

  suspend fun setBargeInSensitivity(sensitivity: Float) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.BARGE_IN_SENSITIVITY] = sensitivity.coerceIn(0.25f, 0.90f)
    }
  }

  suspend fun setAutoResumeAfterTts(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.AUTO_RESUME_AFTER_TTS] = enabled }
  }

  suspend fun setCustomAppAliasesJson(json: String) {
    context.zirakSettingsDataStore.edit { prefs -> prefs[Keys.CUSTOM_APP_ALIASES_JSON] = json }
  }

  suspend fun setCustomPromptTemplatesJson(json: String) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.CUSTOM_PROMPT_TEMPLATES_JSON] = json
    }
  }

  suspend fun setUseBuiltInGemini(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.USE_BUILT_IN_GEMINI] = enabled
      prefs[Keys.AI_ENGINE_MODE] =
        if (enabled) AiEngineMode.BUILT_IN_GEMINI.id else AiEngineMode.CUSTOM_PROFILE.id
    }
  }

  suspend fun setAiEngineMode(mode: AiEngineMode) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.AI_ENGINE_MODE] = mode.id
      prefs[Keys.USE_BUILT_IN_GEMINI] = (mode == AiEngineMode.BUILT_IN_GEMINI)
    }
  }

  suspend fun setBuiltInGeminiModelId(modelId: String) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.BUILT_IN_GEMINI_MODEL_ID] = BuiltInGeminiCatalog.normalizeTextModel(modelId)
    }
  }

  suspend fun setBuiltInImageModelId(modelId: String) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.BUILT_IN_IMAGE_MODEL_ID] = BuiltInGeminiCatalog.normalizeImageModel(modelId)
    }
  }

  suspend fun setKeylessChatModelId(modelId: String) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.KEYLESS_CHAT_MODEL_ID] = KeylessPublicCatalog.normalizeChatModel(modelId)
    }
  }

  suspend fun setKeylessImageModelId(modelId: String) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.KEYLESS_IMAGE_MODEL_ID] = KeylessPublicCatalog.normalizeImageModel(modelId)
    }
  }

  suspend fun setBuiltInWebSearchEnabled(enabled: Boolean) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.BUILT_IN_WEB_SEARCH_ENABLED] = enabled
    }
  }

  suspend fun setResponseSpeedMode(mode: PersianResponseSpeedMode) {
    context.zirakSettingsDataStore.edit { prefs ->
      prefs[Keys.RESPONSE_SPEED_MODE] = mode.id
    }
  }
}
