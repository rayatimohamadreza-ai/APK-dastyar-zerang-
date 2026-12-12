package com.example

import android.content.Context
import com.example.audio.AudioRecordVoiceManager
import com.example.audio.PersianSttManager
import com.example.audio.PersianTtsManager
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.local.ZirakDatabase
import com.example.data.remote.AiProviderClient
import com.example.data.remote.FirebaseAiLogicClient
import com.example.files.ImageStorageManager
import com.example.security.KeystoreCryptoManager

/**
 * Application-scoped dependency container so ViewModels surviving configuration changes
 * never hold references to destroyed Activity-scoped audio, TTS, STT, or repository instances.
 */
class ZirakServiceLocator private constructor(appContext: Context) {

  val settingsRepository = SettingsRepository(appContext)
  val database: ZirakDatabase = ZirakDatabase.getInstance(appContext)
  val imageStorageManager = ImageStorageManager(appContext)
  val firebaseAiClient = FirebaseAiLogicClient(appContext)
  val aiRepository =
    AiRepository(
      profileDao = database.apiProfileDao(),
      cachedModelDao = database.cachedModelDao(),
      conversationDao = database.conversationDao(),
      memoryFactDao = database.memoryFactDao(),
      generatedImageDao = database.generatedImageDao(),
      backupDao = database.backupDao(),
      cryptoManager = KeystoreCryptoManager(),
      client = AiProviderClient(appContext),
      firebaseAiClient = firebaseAiClient,
      imageStorageManager = imageStorageManager,
    )

  val sttManager = PersianSttManager(appContext)
  val ttsManager = PersianTtsManager(appContext, firebaseAiClient)
  val audioRecordVoiceManager = AudioRecordVoiceManager(appContext)

  fun stopTransientAudio() {
    audioRecordVoiceManager.cancelRecording()
    sttManager.cancelListening()
    ttsManager.stop()
  }

  companion object {
    @Volatile private var instance: ZirakServiceLocator? = null

    fun get(context: Context): ZirakServiceLocator =
      instance
        ?: synchronized(this) {
          instance ?: ZirakServiceLocator(context.applicationContext).also { instance = it }
        }
  }
}
