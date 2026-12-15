package com.example.ui.navigation

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.example.audio.AudioRecordVoiceManager
import com.example.audio.PersianSttManager
import com.example.audio.PersianTtsManager
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.model.ApiSettingsRoute
import com.example.model.AssistantSectionId
import com.example.model.FeatureStageRoute
import com.example.model.HistoryRoute
import com.example.model.HomeRoute
import com.example.model.SettingsRoute
import com.example.model.TextChatRoute
import com.example.model.TtsDiagnosticsRoute
import com.example.model.VoiceChatRoute
import com.example.model.VoiceSettingsRoute
import com.example.model.VoiceVisualizerRoute
import com.example.model.ZirakSectionsCatalog
import com.example.ui.components.BottomNavTab
import com.example.ui.components.ZirakAtmosphericBackground
import com.example.ui.components.ZirakNeonBottomBar
import com.example.ui.screens.ApiSettingsScreen
import com.example.ui.screens.FeatureStageScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TextChatScreen
import com.example.ui.screens.VoiceChatScreen
import com.example.ui.screens.VoiceSettingsScreen
import com.example.ui.screens.VoiceVisualizerScreen
import com.example.ui.theme.NeonAccent
import com.example.ui.viewmodel.ApiSettingsViewModel
import com.example.ui.viewmodel.HistoryViewModel
import com.example.ui.viewmodel.HomeUiState
import android.app.Application
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.files.ImageStorageManager
import com.example.model.ImageGeneratorRoute
import com.example.model.LiveTalkRoute
import com.example.model.PersianPromptLibraryCatalog
import com.example.model.PersianVoiceProfiles
import com.example.model.PhoneCommandsRoute
import com.example.model.PromptCategory
import com.example.model.PromptTemplatesRoute
import com.example.model.WakeWordTriggerEvent
import com.example.service.WakeWordServiceBus
import com.example.service.ZirakTtsServiceBus
import com.example.ui.components.CenterVoiceRecorderOverlay
import com.example.ui.components.PromptTemplatesScreen
import com.example.ui.components.VoiceModelMenuSheet
import com.example.ui.screens.ImageGeneratorScreen
import com.example.ui.screens.LiveTalkScreen
import com.example.ui.screens.PhoneCommandsScreen
import com.example.ui.screens.TtsDiagnosticsScreen
import com.example.ui.viewmodel.CenterVoiceRecordViewModel
import com.example.ui.viewmodel.ImageGeneratorViewModel
import com.example.ui.viewmodel.LiveTalkViewModel
import com.example.ui.viewmodel.PhoneCommandsViewModel
import com.example.ui.viewmodel.TextChatViewModel
import com.example.ui.viewmodel.VoiceChatViewModel

@Composable
fun ZirakNavHost(
  navController: NavHostController,
  homeUiState: HomeUiState,
  settingsData: ZirakSettingsData,
  aiRepository: AiRepository,
  settingsRepository: SettingsRepository,
  imageStorageManager: ImageStorageManager,
  sttManager: PersianSttManager,
  ttsManager: PersianTtsManager,
  audioRecordVoiceManager: AudioRecordVoiceManager,
  onSelectAccent: (NeonAccent) -> Unit,
  onToggleLightAnimations: (Boolean) -> Unit,
  onToggleSmartMemory: (Boolean) -> Unit,
  onToggleAutoSelectModel: (Boolean) -> Unit,
  onSelectVoiceProfile: (String) -> Unit,
  onSetTtsSpeed: (Float) -> Unit,
  onSetTtsVolume: (Float) -> Unit,
  onSelectTtsEngine: (String) -> Unit,
  onSetAutoSpeak: (Boolean) -> Unit,
  onSetAutoSendTranscript: (Boolean) -> Unit,
  onSaveCustomPromptTemplate: (title: String, category: PromptCategory, templateText: String) -> Unit = { _, _, _ -> },
  onDeleteCustomPromptTemplate: (String) -> Unit = {},
  wakeNavRequestId: Int = 0,
  wakeFollowUpCommand: String = "",
  onConsumeWakeRequest: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination

  val activeTab: BottomNavTab =
    when {
      currentDestination?.hasRoute<SettingsRoute>() == true -> BottomNavTab.SETTINGS
      currentDestination?.hasRoute<TextChatRoute>() == true -> BottomNavTab.TEXT_CHAT
      currentDestination?.hasRoute<VoiceChatRoute>() == true ||
        currentDestination?.hasRoute<VoiceVisualizerRoute>() == true -> BottomNavTab.VOICE_FAB
      currentDestination?.hasRoute<HistoryRoute>() == true -> BottomNavTab.HISTORY
      else -> BottomNavTab.HOME
    }

  val showBottomBar =
    currentDestination == null ||
      currentDestination.hasRoute<HomeRoute>() ||
      currentDestination.hasRoute<SettingsRoute>() ||
      currentDestination.hasRoute<PromptTemplatesRoute>() ||
      currentDestination.hasRoute<TextChatRoute>() ||
      currentDestination.hasRoute<VoiceChatRoute>() ||
      currentDestination.hasRoute<VoiceVisualizerRoute>() ||
      currentDestination.hasRoute<HistoryRoute>()

  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  val context = LocalContext.current
  var showVoiceModelMenu by remember { mutableStateOf(false) }
  var showMicPermissionRationale by remember { mutableStateOf(false) }
  val ttsDiagnostics by ttsManager.diagnostics.collectAsStateWithLifecycle()
  val ttsPlaybackStatus by ttsManager.playbackStatus.collectAsStateWithLifecycle()
  val ttsPreviewingProfileId by ttsManager.previewingProfileId.collectAsStateWithLifecycle()
  val ttsUnavailableFeedback by ttsManager.unavailableFeedback.collectAsStateWithLifecycle()
  val ttsTelemetry by ttsManager.telemetry.collectAsStateWithLifecycle()
  val ttsDiagnosticEvents by ttsManager.diagnosticEvents.collectAsStateWithLifecycle()
  val ttsSelfTestReport by ttsManager.selfTestReport.collectAsStateWithLifecycle()
  val ttsServiceState by ZirakTtsServiceBus.state.collectAsStateWithLifecycle()

  val centerVoiceViewModel: CenterVoiceRecordViewModel =
    viewModel(
      factory =
        CenterVoiceRecordViewModel.Factory(
          audioRecorder = audioRecordVoiceManager,
          aiRepository = aiRepository,
          settingsRepository = settingsRepository,
          ttsManager = ttsManager,
        )
    )
  val centerVoiceState by centerVoiceViewModel.uiState.collectAsStateWithLifecycle()

  val centerMicPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        showMicPermissionRationale = false
        centerVoiceViewModel.startRecording()
      } else {
        showMicPermissionRationale = true
      }
    }

  fun prepareVoiceTransition(cancelStt: Boolean = true, cancelCenterRecording: Boolean = true) {
    if (cancelStt && sttManager.state.value.isListening) {
      sttManager.cancelListening()
    }
    if (cancelCenterRecording && centerVoiceState.isRecording) {
      centerVoiceViewModel.cancelRecording()
    }
  }

  LaunchedEffect(wakeNavRequestId) {
    if (wakeNavRequestId > 0) {
      prepareVoiceTransition()
      navController.navigate(LiveTalkRoute) {
        popUpTo<HomeRoute> { inclusive = false }
        launchSingleTop = true
      }
    }
  }

  ZirakAtmosphericBackground(accentColor = primary, secondaryColor = secondary) {
    Scaffold(
      modifier = modifier.fillMaxSize(),
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        AnimatedVisibility(
          visible = showBottomBar,
          enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
          exit = fadeOut(tween(150)) + slideOutVertically { it / 2 },
        ) {
          ZirakNeonBottomBar(
            activeTab = activeTab,
            accentColor = primary,
            secondaryColor = secondary,
            animateGlow = settingsData.lightAnimationsEnabled,
            isRecording = centerVoiceState.isRecording,
            isRecordingBusy = centerVoiceState.isSendingToGemini,
            recordingAmplitude = centerVoiceState.amplitude,
            onVoiceFabClick = {
              when {
                centerVoiceState.isRecording -> centerVoiceViewModel.stopAndSendToGemini()
                centerVoiceState.isSendingToGemini -> Unit
                centerVoiceViewModel.hasMicPermission() -> {
                  prepareVoiceTransition(cancelStt = true, cancelCenterRecording = false)
                  showMicPermissionRationale = false
                  centerVoiceViewModel.startRecording()
                }
                else -> {
                  prepareVoiceTransition(cancelStt = true, cancelCenterRecording = false)
                  centerMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
              }
            },
            onSelectTab = { tab ->
              when (tab) {
                BottomNavTab.HOME -> {
                  navController.navigate(HomeRoute) {
                    popUpTo<HomeRoute> { inclusive = false }
                    launchSingleTop = true
                  }
                }
                BottomNavTab.TEXT_CHAT -> {
                  navController.navigate(TextChatRoute()) {
                    popUpTo<HomeRoute> { inclusive = false }
                    launchSingleTop = true
                  }
                }
                BottomNavTab.VOICE_FAB -> {
                  prepareVoiceTransition()
                  navController.navigate(VoiceVisualizerRoute) {
                    popUpTo<HomeRoute> { inclusive = false }
                    launchSingleTop = true
                  }
                }
                BottomNavTab.HISTORY -> {
                  navController.navigate(HistoryRoute) {
                    popUpTo<HomeRoute> { inclusive = false }
                    launchSingleTop = true
                  }
                }
                BottomNavTab.SETTINGS -> {
                  navController.navigate(SettingsRoute) {
                    popUpTo<HomeRoute> { inclusive = false }
                    launchSingleTop = true
                  }
                }
              }
            },
          )
        }
      },
    ) { outerPadding ->
      val bottomBarPadding = outerPadding.calculateBottomPadding()

      Box(modifier = Modifier.fillMaxSize()) {

      NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { fadeIn(animationSpec = tween(220)) },
        exitTransition = { fadeOut(animationSpec = tween(180)) },
        popEnterTransition = { fadeIn(animationSpec = tween(220)) },
        popExitTransition = { fadeOut(animationSpec = tween(180)) },
      ) {
        composable<HomeRoute> {
          HomeScreen(
            uiState = homeUiState,
            selectedAccent = settingsData.selectedAccent,
            lightAnimationsEnabled = settingsData.lightAnimationsEnabled,
            bottomBarPadding = bottomBarPadding,
            onSectionClick = { section ->
              when (section.id) {
                AssistantSectionId.TEXT_CHAT ->
                  navController.navigate(TextChatRoute()) { launchSingleTop = true }
                AssistantSectionId.VOICE_CHAT -> {
                  prepareVoiceTransition()
                  navController.navigate(VoiceChatRoute) { launchSingleTop = true }
                }
                AssistantSectionId.LIVE_TALK -> {
                  prepareVoiceTransition()
                  navController.navigate(LiveTalkRoute) { launchSingleTop = true }
                }
                AssistantSectionId.IMAGE_GENERATOR ->
                  navController.navigate(ImageGeneratorRoute) { launchSingleTop = true }
                AssistantSectionId.PHONE_COMMANDS -> {
                  prepareVoiceTransition()
                  navController.navigate(PhoneCommandsRoute) { launchSingleTop = true }
                }
                AssistantSectionId.HISTORY ->
                  navController.navigate(HistoryRoute) { launchSingleTop = true }
                AssistantSectionId.SETTINGS ->
                  navController.navigate(SettingsRoute) { launchSingleTop = true }
              }
            },
            onSelectAccent = onSelectAccent,
            onToggleLightAnimations = onToggleLightAnimations,
            onSettingsClick = {
              navController.navigate(SettingsRoute) { launchSingleTop = true }
            },
          )
        }

        composable<TextChatRoute> { backStack ->
          val route = backStack.toRoute<TextChatRoute>()
          val chatViewModel: TextChatViewModel =
            viewModel(
              factory =
                TextChatViewModel.Factory(
                  aiRepository = aiRepository,
                  settingsRepository = settingsRepository,
                  imageStorageManager = imageStorageManager,
                  ttsManager = ttsManager,
                  initialConversationId = route.conversationId,
                )
            )
          val chatState by chatViewModel.uiState.collectAsStateWithLifecycle()

          TextChatScreen(
            uiState = chatState,
            bottomBarPadding = bottomBarPadding,
            initialPrompt = route.initialPrompt,
            onBackClick = { navController.navigateUp() },
            onOpenApiSettings = {
              navController.navigate(ApiSettingsRoute) { launchSingleTop = true }
            },
            onNewChat = chatViewModel::startNewConversation,
            onSendMessage = chatViewModel::sendMessage,
            onStopGenerating = chatViewModel::stopGenerating,
            onAttachImageUri = chatViewModel::attachImage,
            onAttachDocumentUri = chatViewModel::attachDocument,
            onClearAttachment = chatViewModel::clearAttachment,
            onOpenMessageAttachment = chatViewModel::openMessageAttachment,
            onShareMessage = chatViewModel::shareMessage,
            onShareConversation = chatViewModel::shareEntireConversation,
            onSelectBuiltInGemini = chatViewModel::selectBuiltInGemini,
            onToggleWebSearch = chatViewModel::toggleBuiltInWebSearch,
            onSelectSpeedMode = chatViewModel::selectResponseSpeedMode,
            onSelectKeylessModel = chatViewModel::selectKeylessModel,
            onSelectProfile = chatViewModel::selectProfile,
            onSelectModel = chatViewModel::selectModel,
            onApproveMemory = chatViewModel::approveMemorySuggestion,
            onDismissMemory = chatViewModel::dismissMemorySuggestion,
            onSaveMessageToMemory = chatViewModel::saveMessageToMemory,
            onSaveCustomPromptTemplate = chatViewModel::saveCustomPromptTemplate,
            onDeleteCustomPromptTemplate = chatViewModel::deleteCustomPromptTemplate,
            onSelectConversation = chatViewModel::openConversation,
            onTogglePinConversation = chatViewModel::togglePinConversation,
            onDeleteConversation = chatViewModel::deleteConversation,
            onOpenFullHistory = {
              navController.navigate(HistoryRoute) { launchSingleTop = true }
            },
            onClearTransientStatus = chatViewModel::clearTransientStatus,
            onSpeakMessage = chatViewModel::speakMessage,
            onPauseSpeaking = chatViewModel::pauseSpeaking,
            onResumeSpeaking = chatViewModel::resumeSpeaking,
            onStopSpeaking = chatViewModel::stopSpeaking,
            onToggleAutoSpeak = chatViewModel::toggleAutoSpeakTextChat,
            onOpenVoiceSettings = {
              navController.navigate(VoiceSettingsRoute) { launchSingleTop = true }
            },
            onClearTtsFeedback = chatViewModel::clearTtsFeedback,
          )
        }

        composable<VoiceChatRoute> {
          val voiceViewModel: VoiceChatViewModel =
            viewModel(
              factory =
                VoiceChatViewModel.Factory(
                  aiRepository = aiRepository,
                  settingsRepository = settingsRepository,
                  sttManager = sttManager,
                  ttsManager = ttsManager,
                )
            )
          val voiceState by voiceViewModel.uiState.collectAsStateWithLifecycle()

          VoiceChatScreen(
            uiState = voiceState,
            bottomBarPadding = bottomBarPadding,
            onBackClick = { navController.navigateUp() },
            onOpenVisualizer = {
              navController.navigate(VoiceVisualizerRoute) { launchSingleTop = true }
            },
            onOpenVoiceModelMenu = { showVoiceModelMenu = true },
            onOpenVoiceSettings = {
              navController.navigate(VoiceSettingsRoute) { launchSingleTop = true }
            },
            onOpenApiSettings = {
              navController.navigate(ApiSettingsRoute) { launchSingleTop = true }
            },
            onStartRecording = voiceViewModel::startVoiceRecording,
            onStopRecording = voiceViewModel::stopVoiceRecording,
            onUpdateTranscript = voiceViewModel::updateEditableTranscript,
            onSendTranscript = { voiceViewModel.sendRecognizedText(it) },
            onStopGenerating = voiceViewModel::stopGenerating,
            onSpeakText = voiceViewModel::speakText,
            onPausePlayback = voiceViewModel::pausePlayback,
            onResumePlayback = voiceViewModel::resumePlayback,
            onStopPlayback = voiceViewModel::stopPlayback,
            onNewVoiceChat = voiceViewModel::startNewVoiceConversation,
            onClearSttError = voiceViewModel::clearSttError,
            onClearTtsFeedback = voiceViewModel::clearTtsFeedback,
            onRefreshStt = voiceViewModel::refreshSttAvailability,
          )
        }

        composable<VoiceVisualizerRoute> {
          val voiceViewModel: VoiceChatViewModel =
            viewModel(
              factory =
                VoiceChatViewModel.Factory(
                  aiRepository = aiRepository,
                  settingsRepository = settingsRepository,
                  sttManager = sttManager,
                  ttsManager = ttsManager,
                )
            )
          val voiceState by voiceViewModel.uiState.collectAsStateWithLifecycle()

          VoiceVisualizerScreen(
            uiState = voiceState,
            bottomBarPadding = bottomBarPadding,
            onBackClick = { navController.navigateUp() },
            onOpenClassicVoiceChat = {
              prepareVoiceTransition()
              navController.navigate(VoiceChatRoute) { launchSingleTop = true }
            },
            onOpenLiveTalk = {
              prepareVoiceTransition()
              navController.navigate(LiveTalkRoute) { launchSingleTop = true }
            },
            onOpenVoiceModelMenu = { showVoiceModelMenu = true },
            onOpenVoiceSettings = {
              navController.navigate(VoiceSettingsRoute) { launchSingleTop = true }
            },
            onOpenApiSettings = {
              navController.navigate(ApiSettingsRoute) { launchSingleTop = true }
            },
            onStartRecording = voiceViewModel::startVoiceRecording,
            onStopRecording = voiceViewModel::stopVoiceRecording,
            onUpdateTranscript = voiceViewModel::updateEditableTranscript,
            onSendTranscript = { voiceViewModel.sendRecognizedText(it) },
            onStopGenerating = voiceViewModel::stopGenerating,
            onSpeakText = voiceViewModel::speakText,
            onPausePlayback = voiceViewModel::pausePlayback,
            onResumePlayback = voiceViewModel::resumePlayback,
            onStopPlayback = voiceViewModel::stopPlayback,
            onNewVoiceChat = voiceViewModel::startNewVoiceConversation,
            onClearSttError = voiceViewModel::clearSttError,
            onClearTtsFeedback = voiceViewModel::clearTtsFeedback,
            onRefreshStt = voiceViewModel::refreshSttAvailability,
          )
        }

        composable<LiveTalkRoute> {
          val app = LocalContext.current.applicationContext as Application
          val liveViewModel: LiveTalkViewModel =
            viewModel(
              factory =
                LiveTalkViewModel.Factory(
                  application = app,
                  aiRepository = aiRepository,
                  settingsRepository = settingsRepository,
                  sttManager = sttManager,
                  ttsManager = ttsManager,
                )
            )
          val liveState by liveViewModel.uiState.collectAsStateWithLifecycle()

          var lastHandledWakeAtMs by remember { mutableLongStateOf(0L) }

          LaunchedEffect(wakeNavRequestId) {
            if (wakeNavRequestId > 0) {
              val now = System.currentTimeMillis()
              if (now - lastHandledWakeAtMs > 1800L) {
                lastHandledWakeAtMs = now
                liveViewModel.startLiveSession(initialFollowUpCommand = wakeFollowUpCommand)
              }
              onConsumeWakeRequest()
            }
          }

          LaunchedEffect(Unit) {
            WakeWordServiceBus.triggerEvents.collect { event: WakeWordTriggerEvent ->
              val now = System.currentTimeMillis()
              if (now - lastHandledWakeAtMs > 1800L) {
                lastHandledWakeAtMs = now
                liveViewModel.startLiveSession(initialFollowUpCommand = event.followUpCommand)
              }
            }
          }

          LiveTalkScreen(
            uiState = liveState,
            bottomBarPadding = bottomBarPadding,
            onBackClick = {
              liveViewModel.stopLiveSession()
              navController.navigateUp()
            },
            onOpenVoiceModelMenu = { showVoiceModelMenu = true },
            onOpenVoiceSettings = {
              navController.navigate(VoiceSettingsRoute) { launchSingleTop = true }
            },
            onOpenApiSettings = {
              navController.navigate(ApiSettingsRoute) { launchSingleTop = true }
            },
            onStartLiveSession = { liveViewModel.startLiveSession() },
            onPauseLiveSession = liveViewModel::pauseLiveSession,
            onResumeLiveSession = liveViewModel::resumeLiveSession,
            onStopLiveSession = liveViewModel::stopLiveSession,
            onInterruptAndListen = liveViewModel::interruptAndListenNow,
            onNewLiveConversation = liveViewModel::startNewLiveConversation,
            onSelectWakeMode = liveViewModel::setWakeWordMode,
            onSetWakeWordPreference = liveViewModel::setWakeWordPreference,
            onToggleBargeIn = liveViewModel::setBargeInEnabled,
            onBargeInSensitivityChange = liveViewModel::setBargeInSensitivity,
            onSilenceTimeoutChange = liveViewModel::setLiveSilenceTimeoutMs,
            onToggleAutoResumeAfterTts = liveViewModel::setAutoResumeAfterTts,
            onClearError = liveViewModel::clearError,
          )
        }

        composable<PhoneCommandsRoute> {
          val app = LocalContext.current.applicationContext as Application
          val phoneViewModel: PhoneCommandsViewModel =
            viewModel(
              factory =
                PhoneCommandsViewModel.Factory(
                  application = app,
                  settingsRepository = settingsRepository,
                  sttManager = sttManager,
                )
            )
          val phoneState by phoneViewModel.uiState.collectAsStateWithLifecycle()

          PhoneCommandsScreen(
            uiState = phoneState,
            bottomBarPadding = bottomBarPadding,
            onBackClick = { navController.navigateUp() },
            onRefreshDeviceStatus = phoneViewModel::refreshAppsAndDeviceStatus,
            onSelectTab = phoneViewModel::selectTab,
            onCommandInputChange = phoneViewModel::updateCommandInput,
            onStartVoiceCommand = phoneViewModel::startVoiceCommand,
            onStopVoiceCommand = phoneViewModel::stopVoiceCommand,
            onMicPermissionDenied = phoneViewModel::reportMicPermissionDenied,
            onClearSttError = phoneViewModel::clearSttError,
            onExecuteCommand = phoneViewModel::executeNaturalPersianCommand,
            onUpdateSmsDraft = phoneViewModel::updateSmsDraft,
            onPickedContactUri = phoneViewModel::applyPickedContactUri,
            onRequestSmsConfirmation = phoneViewModel::requestSmsConfirmation,
            onDismissSmsConfirmation = phoneViewModel::dismissSmsConfirmation,
            onConfirmAndOpenSmsApp = phoneViewModel::confirmAndOpenSmsApp,
            onUpdateAlarm = phoneViewModel::updateAlarmConfig,
            onSetAlarm = { phoneViewModel.triggerSetAlarm() },
            onOpenClock = phoneViewModel::openClockAlarms,
            onMediaAction = phoneViewModel::triggerMediaAction,
            onAppSearchChange = phoneViewModel::updateAppSearchQuery,
            onLaunchApp = phoneViewModel::launchApp,
            onAddCustomAlias = phoneViewModel::addCustomAlias,
            onRemoveCustomAlias = phoneViewModel::removeCustomAlias,
            onClearBanner = phoneViewModel::clearBanner,
          )
        }

        composable<ImageGeneratorRoute> {
          val imageGenViewModel: ImageGeneratorViewModel =
            viewModel(
              factory =
                ImageGeneratorViewModel.Factory(
                  aiRepository = aiRepository,
                  settingsRepository = settingsRepository,
                  imageStorageManager = imageStorageManager,
                )
            )
          val imageGenState by imageGenViewModel.uiState.collectAsStateWithLifecycle()
          val customTemplates =
            remember(settingsData.customPromptTemplatesJson) {
              PersianPromptLibraryCatalog.decodeCustomTemplates(settingsData.customPromptTemplatesJson)
            }

          ImageGeneratorScreen(
            uiState = imageGenState,
            customPromptTemplates = customTemplates,
            bottomBarPadding = bottomBarPadding,
            onBackClick = { navController.navigateUp() },
            onOpenApiSettings = {
              navController.navigate(ApiSettingsRoute) { launchSingleTop = true }
            },
            onOpenHistory = {
              navController.navigate(HistoryRoute) { launchSingleTop = true }
            },
            onSelectBuiltInEngine = imageGenViewModel::selectBuiltInEngine,
            onSelectKeylessEngine = imageGenViewModel::selectKeylessEngine,
            onSelectProfile = imageGenViewModel::selectProfile,
            onSelectModel = imageGenViewModel::selectModel,
            onUpdateCustomModel = imageGenViewModel::updateCustomModel,
            onPromptInputChange = imageGenViewModel::updatePromptInput,
            onEnhancedPromptChange = imageGenViewModel::updateEnhancedPrompt,
            onSelectStyle = imageGenViewModel::selectStyle,
            onSelectAspectRatio = imageGenViewModel::selectAspectRatio,
            onEnhancePromptAi = imageGenViewModel::enhancePromptWithAi,
            onApplyOfflineTemplate = imageGenViewModel::applyOfflinePromptTemplate,
            onGenerateImage = imageGenViewModel::generateImage,
            onCancelGeneration = imageGenViewModel::cancelGeneration,
            onSelectPreviewImage = imageGenViewModel::selectPreviewImage,
            onSaveToGallery = imageGenViewModel::saveImageToGallery,
            onCompleteLegacySafSave = imageGenViewModel::completeLegacySafSave,
            onShareImage = imageGenViewModel::shareImage,
            onDeleteImage = imageGenViewModel::deleteImage,
            onSaveCustomPromptTemplate = onSaveCustomPromptTemplate,
            onDeleteCustomPromptTemplate = onDeleteCustomPromptTemplate,
            onClearMessages = imageGenViewModel::clearMessages,
          )
        }

        composable<VoiceSettingsRoute> {
          DisposableEffect(Unit) {
            onDispose { ttsManager.stop() }
          }

          VoiceSettingsScreen(
            settings = settingsData,
            diagnostics = ttsDiagnostics,
            playbackStatus = ttsPlaybackStatus,
            previewingProfileId = ttsPreviewingProfileId,
            unavailableFeedback = ttsUnavailableFeedback,
            onBackClick = {
              ttsManager.stop()
              navController.navigateUp()
            },
            onSelectVoiceProfile = onSelectVoiceProfile,
            onPlaySample = { profile ->
              ttsManager.toggleSample(
                profile = profile,
                speed = settingsData.ttsSpeed,
                volume = settingsData.ttsVolume,
              )
            },
            onStopPlayback = { ttsManager.stop() },
            onSpeedChange = onSetTtsSpeed,
            onVolumeChange = onSetTtsVolume,
            onSelectEngine = { pkg ->
              onSelectTtsEngine(pkg)
              ttsManager.initializeEngine(pkg)
            },
            onRefreshDiagnostics = {
              ttsManager.initializeEngine(settingsData.preferredTtsEnginePackage)
            },
            onToggleAutoSpeak = onSetAutoSpeak,
            onToggleAutoSend = onSetAutoSendTranscript,
            onOpenDiagnostics = {
              navController.navigate(TtsDiagnosticsRoute) { launchSingleTop = true }
            },
          )
        }

        composable<TtsDiagnosticsRoute> {
          DisposableEffect(Unit) {
            onDispose { ttsManager.stop() }
          }

          TtsDiagnosticsScreen(
            settings = settingsData,
            diagnostics = ttsDiagnostics,
            telemetry = ttsTelemetry,
            serviceState = ttsServiceState,
            playbackStatus = ttsPlaybackStatus,
            selfTestReport = ttsSelfTestReport,
            diagnosticEvents = ttsDiagnosticEvents,
            onBackClick = {
              ttsManager.stop()
              navController.navigateUp()
            },
            onRecheckLocale = { ttsManager.recheckPersianLocale() },
            onRunSelfTest = {
              ttsManager.runSelfTest(
                speed = settingsData.ttsSpeed,
                volume = settingsData.ttsVolume,
              )
            },
            onSpeakWithSpeaker = { profile ->
              val isSwitching = ttsPlaybackStatus != com.example.model.TtsPlaybackStatus.IDLE
              val phrase =
                if (isSwitching) {
                  "تغییر گوینده به ${profile.speakerNameFa} انجام شد و فوکوس صدا در سرویس پیش‌زمینه حفظ گردید."
                } else {
                  "آزمایش سرویس پیش‌زمینه فارسی با صدای ${profile.speakerNameFa} آغاز شد؛ اکنون می‌توانید گوینده دیگری را انتخاب کنید."
                }
              ttsManager.speak(
                text = phrase,
                profile = profile,
                speed = settingsData.ttsSpeed,
                volume = settingsData.ttsVolume,
                previewProfileId = profile.id,
                utteranceTag = "diag_manual_${profile.id}",
              )
            },
            onPausePlayback = { ttsManager.pause() },
            onResumePlayback = { ttsManager.resume() },
            onStopPlayback = { ttsManager.stop() },
            onSimulateFocusCycle = {
              ttsManager.simulateTransientFocusLossAndRecovery(
                speed = settingsData.ttsSpeed,
                volume = settingsData.ttsVolume,
              )
            },
            onClearLog = { ttsManager.clearDiagnosticEvents() },
          )
        }

        composable<HistoryRoute> {
          val app = LocalContext.current.applicationContext as Application
          val historyViewModel: HistoryViewModel =
            viewModel(
              factory =
                HistoryViewModel.Factory(
                  application = app,
                  aiRepository = aiRepository,
                  settingsRepository = settingsRepository,
                  imageStorageManager = imageStorageManager,
                )
            )
          val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()

          HistoryScreen(
            uiState = historyState,
            bottomBarPadding = bottomBarPadding,
            onBackClick = { navController.navigateUp() },
            onOpenImageGenerator = {
              navController.navigate(ImageGeneratorRoute) { launchSingleTop = true }
            },
            onSearchQueryChange = historyViewModel::setSearchQuery,
            onOpenConversation = { convId ->
              navController.navigate(TextChatRoute(conversationId = convId))
            },
            onTogglePinConversation = historyViewModel::togglePinConversation,
            onRenameConversation = historyViewModel::renameConversation,
            onDeleteConversation = historyViewModel::deleteConversation,
            onToggleSmartMemory = historyViewModel::toggleSmartMemory,
            onAddMemoryFact = historyViewModel::addMemoryFact,
            onUpdateMemoryFact = historyViewModel::updateMemoryFact,
            onDeleteMemoryFact = historyViewModel::deleteMemoryFact,
            onSaveImageToGallery = historyViewModel::saveImageToGallery,
            onCompleteLegacySafSave = historyViewModel::completeLegacySafSave,
            onShareImage = historyViewModel::shareGeneratedImage,
            onDeleteImage = historyViewModel::deleteGeneratedImage,
            onClearImageStatus = historyViewModel::clearImageStatus,
            onExportEncryptedBackup = historyViewModel::exportEncryptedBackup,
            onImportEncryptedBackup = historyViewModel::importEncryptedBackup,
            onClearBackupStatus = historyViewModel::clearBackupStatus,
          )
        }

        composable<ApiSettingsRoute> {
          val apiViewModel: ApiSettingsViewModel =
            viewModel(factory = ApiSettingsViewModel.Factory(aiRepository, settingsRepository))
          val apiState by apiViewModel.uiState.collectAsStateWithLifecycle()

          ApiSettingsScreen(
            uiState = apiState,
            onBackClick = { navController.navigateUp() },
            onSetAiEngineMode = apiViewModel::setAiEngineMode,
            onSetUseBuiltInGemini = apiViewModel::setUseBuiltInGemini,
            onSelectBuiltInGeminiModel = apiViewModel::selectBuiltInGeminiModel,
            onSelectKeylessChatModel = apiViewModel::selectKeylessChatModel,
            onInspectProfile = apiViewModel::inspectProfile,
            onSaveProfile = {
              editingId,
              name,
              provider,
              rawKey,
              baseUrl,
              modelId,
              isDefault,
              autoFallback,
              onDone ->
              apiViewModel.saveProfile(
                editingProfileId = editingId,
                name = name,
                providerType = provider,
                rawApiKey = rawKey,
                baseUrl = baseUrl,
                selectedModelId = modelId,
                isDefault = isDefault,
                autoFallbackEnabled = autoFallback,
                onSaved = { onDone() },
              )
            },
            onTestAndFetch = apiViewModel::testAndFetchModels,
            onSetDefaultProfile = apiViewModel::setDefaultProfile,
            onSelectModel = apiViewModel::selectModel,
            onDeleteProfile = apiViewModel::deleteProfile,
            onFilterChange = apiViewModel::setModelFilter,
            onSearchQueryChange = apiViewModel::setModelSearchQuery,
            onClearMessages = apiViewModel::clearMessages,
          )
        }

        composable<FeatureStageRoute> { backStack ->
          val route = backStack.toRoute<FeatureStageRoute>()
          val sectionId = AssistantSectionId.fromName(route.sectionId)
          val section = ZirakSectionsCatalog.findById(sectionId)

          FeatureStageScreen(
            section = section,
            voiceReadyHighlight = route.voiceReadyHighlight,
            lightAnimationsEnabled = settingsData.lightAnimationsEnabled,
            bottomBarPadding = bottomBarPadding,
            hasBottomBar = showBottomBar,
            onBackClick = { navController.navigateUp() },
            onOpenSettingsClick = {
              navController.navigate(SettingsRoute) { launchSingleTop = true }
            },
          )
        }

        composable<SettingsRoute> {
          SettingsScreen(
            settings = settingsData,
            bottomBarPadding = bottomBarPadding,
            onSelectAccent = onSelectAccent,
            onToggleLightAnimations = onToggleLightAnimations,
            onToggleSmartMemory = onToggleSmartMemory,
            onToggleAutoSelectModel = onToggleAutoSelectModel,
            onOpenApiSettings = {
              navController.navigate(ApiSettingsRoute) { launchSingleTop = true }
            },
            onOpenVoiceModelMenu = { showVoiceModelMenu = true },
            onOpenVoiceSettings = {
              navController.navigate(VoiceSettingsRoute) { launchSingleTop = true }
            },
            onOpenTtsDiagnostics = {
              navController.navigate(TtsDiagnosticsRoute) { launchSingleTop = true }
            },
            onOpenLiveTalk = {
              navController.navigate(LiveTalkRoute) { launchSingleTop = true }
            },
            onOpenPromptTemplatesScreen = {
              navController.navigate(PromptTemplatesRoute) { launchSingleTop = true }
            },
            onInsertPromptIntoChat = { promptText ->
              navController.navigate(TextChatRoute(initialPrompt = promptText))
            },
            onSaveCustomPromptTemplate = onSaveCustomPromptTemplate,
            onDeleteCustomPromptTemplate = onDeleteCustomPromptTemplate,
            onBackClick = { navController.navigateUp() },
          )
        }

        composable<PromptTemplatesRoute> {
          val customTemplates =
            remember(settingsData.customPromptTemplatesJson) {
              PersianPromptLibraryCatalog.decodeCustomTemplates(settingsData.customPromptTemplatesJson)
            }
          PromptTemplatesScreen(
            customTemplates = customTemplates,
            bottomBarPadding = bottomBarPadding,
            onInsertIntoChat = { promptText ->
              navController.navigate(TextChatRoute(initialPrompt = promptText))
            },
            onSaveCustomTemplate = onSaveCustomPromptTemplate,
            onDeleteCustomTemplate = onDeleteCustomPromptTemplate,
            onBackClick = { navController.navigateUp() },
          )
        }
      }

        CenterVoiceRecorderOverlay(
          uiState = centerVoiceState,
          showPermissionRationale = showMicPermissionRationale,
          bottomOffset = bottomBarPadding,
          onStopAndSend = centerVoiceViewModel::stopAndSendToGemini,
          onCancelRecording = centerVoiceViewModel::cancelRecording,
          onOpenApiSettings = {
            navController.navigate(ApiSettingsRoute) { launchSingleTop = true }
          },
          onOpenAppPermissions = {
            val intent =
              Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
              )
            runCatching { context.startActivity(intent) }
          },
          onOpenVoiceVisualizer = {
            prepareVoiceTransition()
            navController.navigate(VoiceVisualizerRoute) { launchSingleTop = true }
          },
          onOpenConversationInChat = { convId ->
            navController.navigate(TextChatRoute(conversationId = convId))
          },
          onSpeakReply = centerVoiceViewModel::speakLastReply,
          onStopTts = centerVoiceViewModel::stopPlayback,
          onDismiss = {
            showMicPermissionRationale = false
            centerVoiceViewModel.dismissOverlay()
          },
          modifier = Modifier.align(Alignment.BottomCenter),
        )
      }
    }

    if (showVoiceModelMenu) {
      VoiceModelMenuSheet(
        settings = settingsData,
        diagnostics = ttsDiagnostics,
        playbackStatus = ttsPlaybackStatus,
        previewingProfileId = ttsPreviewingProfileId,
        unavailableFeedback = ttsUnavailableFeedback,
        onSelectVoiceProfile = onSelectVoiceProfile,
        onTogglePreview = { profile ->
          ttsManager.toggleSample(
            profile = profile,
            speed = settingsData.ttsSpeed,
            volume = settingsData.ttsVolume,
          )
        },
        onStopPlayback = { ttsManager.stop() },
        onSpeedChange = onSetTtsSpeed,
        onVolumeChange = onSetTtsVolume,
        onSelectEngine = { pkg ->
          onSelectTtsEngine(pkg)
          ttsManager.initializeEngine(pkg)
        },
        onOpenFullVoiceSettings = {
          navController.navigate(VoiceSettingsRoute) { launchSingleTop = true }
        },
        onClearFeedback = { ttsManager.clearUnavailableFeedback() },
        onDismiss = {
          ttsManager.stop()
          showVoiceModelMenu = false
        },
      )
    }
  }
}
