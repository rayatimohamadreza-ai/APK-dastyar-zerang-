package com.example

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.example.data.ZirakSettingsData
import com.example.security.configureAppCheck
import com.example.service.ZirakTtsService
import com.example.service.ZirakWakeWordService
import com.example.ui.navigation.ZirakNavHost
import com.example.ui.theme.ZirakTheme
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.SettingsUiState
import com.example.ui.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {

  private var wakeNavRequestId by mutableIntStateOf(0)
  private var wakeFollowUpCommand by mutableStateOf("")
  private var isTtsServiceBound = false

  private val ttsServiceConnection =
    object : ServiceConnection {
      override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        isTtsServiceBound = true
      }

      override fun onServiceDisconnected(name: ComponentName?) {
        isTtsServiceBound = false
      }
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations
    configureAppCheck(this, intent)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )

    handleWakeIntent(intent)

    val container = ZirakServiceLocator.get(applicationContext)
    val settingsRepository = container.settingsRepository
    val imageStorageManager = container.imageStorageManager
    val aiRepository = container.aiRepository
    val sttManager = container.sttManager
    val ttsManager = container.ttsManager
    val audioRecordVoiceManager = container.audioRecordVoiceManager

    setContent {
      val homeViewModel: HomeViewModel = viewModel()
      val settingsViewModel: SettingsViewModel =
        viewModel(factory = SettingsViewModel.Factory(settingsRepository))

      val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
      val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

      val currentSettings =
        when (val state = settingsState) {
          is SettingsUiState.Ready -> state.settings
          SettingsUiState.Loading -> ZirakSettingsData()
        }

      LaunchedEffect(currentSettings.preferredTtsEnginePackage) {
        if (currentSettings.preferredTtsEnginePackage.isNotBlank()) {
          ttsManager.initializeEngine(currentSettings.preferredTtsEnginePackage)
        }
      }

      ZirakTheme(accent = currentSettings.selectedAccent) {
        val navController = rememberNavController()
        ZirakNavHost(
          navController = navController,
          homeUiState = homeState,
          settingsData = currentSettings,
          aiRepository = aiRepository,
          settingsRepository = settingsRepository,
          imageStorageManager = imageStorageManager,
          sttManager = sttManager,
          ttsManager = ttsManager,
          audioRecordVoiceManager = audioRecordVoiceManager,
          onSelectAccent = settingsViewModel::selectAccent,
          onToggleLightAnimations = settingsViewModel::setLightAnimationsEnabled,
          onToggleSmartMemory = settingsViewModel::setSmartMemoryEnabled,
          onToggleAutoSelectModel = settingsViewModel::setAutoSelectModelEnabled,
          onSelectVoiceProfile = settingsViewModel::selectVoiceProfile,
          onSetTtsSpeed = settingsViewModel::setTtsSpeed,
          onSetTtsVolume = settingsViewModel::setTtsVolume,
          onSelectTtsEngine = settingsViewModel::selectTtsEngine,
          onSetAutoSpeak = settingsViewModel::setAutoSpeakVoiceReplies,
          onSetAutoSendTranscript = settingsViewModel::setAutoSendVoiceTranscript,
          onSaveCustomPromptTemplate = settingsViewModel::saveCustomPromptTemplate,
          onDeleteCustomPromptTemplate = settingsViewModel::deleteCustomPromptTemplate,
          wakeNavRequestId = wakeNavRequestId,
          wakeFollowUpCommand = wakeFollowUpCommand,
          onConsumeWakeRequest = {
            wakeNavRequestId = 0
            wakeFollowUpCommand = ""
          },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleWakeIntent(intent)
  }

  private fun handleWakeIntent(intent: Intent?) {
    if (intent?.getBooleanExtra(ZirakWakeWordService.EXTRA_OPEN_LIVE_TALK, false) == true) {
      wakeFollowUpCommand =
        intent.getStringExtra(ZirakWakeWordService.EXTRA_WAKE_FOLLOW_UP).orEmpty()
      wakeNavRequestId += 1
      intent.removeExtra(ZirakWakeWordService.EXTRA_OPEN_LIVE_TALK)
      intent.removeExtra(ZirakWakeWordService.EXTRA_WAKE_FOLLOW_UP)
    }
  }

  override fun onStart() {
    super.onStart()
    if (!isTtsServiceBound) {
      isTtsServiceBound = ZirakTtsService.bind(this, ttsServiceConnection)
    }
  }

  override fun onStop() {
    if (isTtsServiceBound) {
      runCatching { unbindService(ttsServiceConnection) }
      isTtsServiceBound = false
    }
    super.onStop()
  }

  override fun onDestroy() {
    if (isFinishing) {
      ZirakServiceLocator.get(applicationContext).stopTransientAudio()
    }
    super.onDestroy()
  }
}
