package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.PersianSttManager
import com.example.audio.PersianTtsManager
import com.example.audio.SttUiState
import com.example.commands.PhoneCommandExecutor
import com.example.data.AiRepository
import com.example.data.SettingsRepository
import com.example.data.ZirakSettingsData
import com.example.model.AiEngineMode
import com.example.model.ApiProfileUi
import com.example.model.CapturedNotificationItem
import com.example.model.CustomAppAlias
import com.example.model.InstalledAppEntry
import com.example.model.MediaAction
import com.example.model.ParsedPhoneCommand
import com.example.model.PersianVoiceProfiles
import com.example.model.PhoneCommandParser
import com.example.model.PhoneCommandTab
import com.example.model.SmsDraft
import com.example.service.ZirakNotificationListenerService
import com.example.service.ZirakNotificationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class PhoneCommandsUiState(
  val activeTab: PhoneCommandTab = PhoneCommandTab.SMS_COMMAND,
  val commandInput: String = "",
  val smsDraft: SmsDraft = SmsDraft(),
  val pendingSmsConfirmation: SmsDraft? = null,
  val alarmHour: Int = 7,
  val alarmMinute: Int = 30,
  val alarmLabel: String = "بیدار شدن • دستیار زرنگ",
  val isMusicPlaying: Boolean = false,
  val installedApps: List<InstalledAppEntry> = emptyList(),
  val appSearchQuery: String = "",
  val customAliases: List<CustomAppAlias> = emptyList(),
  val isNotificationAccessGranted: Boolean = false,
  val notifications: List<CapturedNotificationItem> = emptyList(),
  val notificationSummaryText: String? = null,
  val isSummarizingNotificationsWithAi: Boolean = false,
  val hasAnyApiProfile: Boolean = false,
  val activeApiProfile: ApiProfileUi? = null,
  val sttState: SttUiState = SttUiState(),
  val statusBannerFa: String? = null,
  val isErrorBanner: Boolean = false,
)

class PhoneCommandsViewModel(
  private val application: Application,
  private val aiRepository: AiRepository,
  private val settingsRepository: SettingsRepository,
  private val sttManager: PersianSttManager,
  private val ttsManager: PersianTtsManager,
) : ViewModel() {

  private val executor = PhoneCommandExecutor(application.applicationContext)
  private val json = Json { ignoreUnknownKeys = true }

  private val activeTabFlow = MutableStateFlow(PhoneCommandTab.SMS_COMMAND)
  private val commandInputFlow = MutableStateFlow("")
  private val smsDraftFlow = MutableStateFlow(SmsDraft())
  private val pendingSmsConfirmationFlow = MutableStateFlow<SmsDraft?>(null)
  private val alarmStateFlow = MutableStateFlow(Triple(7, 30, "بیدار شدن • دستیار زرنگ"))
  private val isMusicPlayingFlow = MutableStateFlow(executor.isMusicCurrentlyPlaying())
  private val installedAppsFlow = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
  private val appSearchQueryFlow = MutableStateFlow("")
  private val notificationAccessFlow =
    MutableStateFlow(ZirakNotificationListenerService.isAccessGranted(application.applicationContext))
  private val notificationSummaryFlow = MutableStateFlow<String?>(null)
  private val isSummarizingAiFlow = MutableStateFlow(false)
  private val bannerFlow = MutableStateFlow<Pair<String?, Boolean>>(null to false)
  private var latestSettings = ZirakSettingsData()

  val uiState: StateFlow<PhoneCommandsUiState> =
    combine(
        activeTabFlow,
        commandInputFlow,
        smsDraftFlow,
        pendingSmsConfirmationFlow,
        alarmStateFlow,
        isMusicPlayingFlow,
        installedAppsFlow,
        appSearchQueryFlow,
        settingsRepository.settingsFlow,
        notificationAccessFlow,
        ZirakNotificationStore.notifications,
        notificationSummaryFlow,
        isSummarizingAiFlow,
        aiRepository.profilesFlow,
        sttManager.state,
        bannerFlow,
      ) { values ->
        val tab = values[0] as PhoneCommandTab
        val cmdInput = values[1] as String
        val sms = values[2] as SmsDraft
        val pendingSms = values[3] as SmsDraft?
        @Suppress("UNCHECKED_CAST")
        val alarm = values[4] as Triple<Int, Int, String>
        val musicPlaying = values[5] as Boolean
        @Suppress("UNCHECKED_CAST")
        val apps = values[6] as List<InstalledAppEntry>
        val search = values[7] as String
        val settings = values[8] as ZirakSettingsData
        latestSettings = settings
        val notifGranted = values[9] as Boolean
        @Suppress("UNCHECKED_CAST")
        val notifications = values[10] as List<CapturedNotificationItem>
        val notifSummary = values[11] as String?
        val summarizing = values[12] as Boolean
        @Suppress("UNCHECKED_CAST")
        val profiles = values[13] as List<ApiProfileUi>
        val stt = values[14] as SttUiState
        @Suppress("UNCHECKED_CAST")
        val banner = values[15] as Pair<String?, Boolean>

        val aliases = decodeAliases(settings.customAppAliasesJson)
        val activeProfile = profiles.firstOrNull { it.isDefault } ?: profiles.firstOrNull()

        PhoneCommandsUiState(
          activeTab = tab,
          commandInput = cmdInput,
          smsDraft = sms,
          pendingSmsConfirmation = pendingSms,
          alarmHour = alarm.first,
          alarmMinute = alarm.second,
          alarmLabel = alarm.third,
          isMusicPlaying = musicPlaying,
          installedApps = apps,
          appSearchQuery = search,
          customAliases = aliases,
          isNotificationAccessGranted = notifGranted,
          notifications = notifications,
          notificationSummaryText = notifSummary,
          isSummarizingNotificationsWithAi = summarizing,
          hasAnyApiProfile =
            settings.aiEngineMode != AiEngineMode.CUSTOM_PROFILE || profiles.isNotEmpty(),
          activeApiProfile = activeProfile,
          sttState = stt,
          statusBannerFa = banner.first,
          isErrorBanner = banner.second,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PhoneCommandsUiState(),
      )

  init {
    refreshAppsAndDeviceStatus()
  }

  fun refreshAppsAndDeviceStatus() {
    notificationAccessFlow.value =
      ZirakNotificationListenerService.isAccessGranted(application.applicationContext)
    isMusicPlayingFlow.value = executor.isMusicCurrentlyPlaying()
    viewModelScope.launch {
      val apps = withContext(Dispatchers.IO) { executor.loadLaunchableApps() }
      installedAppsFlow.value = apps
    }
  }

  fun selectTab(tab: PhoneCommandTab) {
    activeTabFlow.value = tab
    if (tab == PhoneCommandTab.NOTIFICATIONS) {
      notificationAccessFlow.value =
        ZirakNotificationListenerService.isAccessGranted(application.applicationContext)
    } else if (tab == PhoneCommandTab.ALARM_MEDIA) {
      isMusicPlayingFlow.value = executor.isMusicCurrentlyPlaying()
    }
  }

  fun updateCommandInput(text: String) {
    commandInputFlow.value = text
  }

  fun startVoiceCommand() {
    sttManager.clearError()
    sttManager.startListening { recognized ->
      commandInputFlow.value = recognized
      executeNaturalPersianCommand(recognized)
    }
  }

  fun stopVoiceCommand() {
    sttManager.stopListening()
  }

  fun executeNaturalPersianCommand(rawText: String = commandInputFlow.value) {
    when (val parsed = PhoneCommandParser.parse(rawText)) {
      is ParsedPhoneCommand.SetAlarm -> {
        alarmStateFlow.value = Triple(parsed.hour, parsed.minute, parsed.label)
        activeTabFlow.value = PhoneCommandTab.ALARM_MEDIA
        triggerSetAlarm(parsed.hour, parsed.minute, parsed.label)
      }
      is ParsedPhoneCommand.PrepareSms -> {
        val updatedDraft =
          SmsDraft(
            contactName = parsed.recipientHint,
            phoneNumber = parsed.phoneNumber,
            message = parsed.message,
          )
        smsDraftFlow.value = updatedDraft
        activeTabFlow.value = PhoneCommandTab.SMS_COMMAND
        if (updatedDraft.phoneNumber.isNotBlank() && updatedDraft.message.isNotBlank()) {
          // Mandatory explicit user confirmation before opening SMS composer
          pendingSmsConfirmationFlow.value = updatedDraft
        } else {
          setStatus(
            "پیش‌نویس پیامک آماده شد. شماره گیرنده و متن را بررسی کنید و دکمه تأیید را بزنید.",
            isError = false,
          )
        }
      }
      is ParsedPhoneCommand.MediaControl -> {
        activeTabFlow.value = PhoneCommandTab.ALARM_MEDIA
        triggerMediaAction(parsed.action)
      }
      is ParsedPhoneCommand.LaunchApp -> {
        activeTabFlow.value = PhoneCommandTab.APPS
        val aliases = decodeAliases(latestSettings.customAppAliasesJson)
        val result = executor.launchAppByQuery(parsed.appQuery, installedAppsFlow.value, aliases)
        reportResult(result)
      }
      ParsedPhoneCommand.ReadNotifications -> {
        activeTabFlow.value = PhoneCommandTab.NOTIFICATIONS
        summarizeNotificationsOffline(speakAloud = true)
      }
      is ParsedPhoneCommand.Unknown -> {
        setStatus(
          "فرمان مشخصی در متن «${parsed.rawText.take(40)}» تشخیص داده نشد. از بخش‌های پایین یا الگوهای آماده استفاده کنید.",
          isError = true,
        )
      }
    }
  }

  // --- SMS with Mandatory Confirmation ---
  fun updateSmsDraft(contactName: String, phoneNumber: String, message: String) {
    smsDraftFlow.value =
      SmsDraft(contactName = contactName, phoneNumber = phoneNumber, message = message)
  }

  fun applyPickedContactUri(uri: Uri) {
    val resolved = executor.parsePickedPhoneContact(uri)
    if (resolved != null) {
      smsDraftFlow.value =
        smsDraftFlow.value.copy(contactName = resolved.first, phoneNumber = resolved.second)
      setStatus("مخاطب «${resolved.first}» انتخاب شد.", isError = false)
    } else {
      setStatus("شماره تلفن معتبری از مخاطب دریافت نشد.", isError = true)
    }
  }

  fun requestSmsConfirmation() {
    val draft = smsDraftFlow.value
    if (draft.phoneNumber.isBlank()) {
      setStatus("لطفاً ابتدا شماره تلفن گیرنده را وارد یا از مخاطبین انتخاب کنید.", isError = true)
      return
    }
    if (draft.message.isBlank()) {
      setStatus("لطفاً متن پیامک را بنویسید.", isError = true)
      return
    }
    pendingSmsConfirmationFlow.value = draft
  }

  fun dismissSmsConfirmation() {
    pendingSmsConfirmationFlow.value = null
  }

  fun confirmAndOpenSmsApp() {
    val confirmed = pendingSmsConfirmationFlow.value ?: return
    pendingSmsConfirmationFlow.value = null
    reportResult(executor.launchConfirmedSmsComposer(confirmed.phoneNumber, confirmed.message))
  }

  // --- Alarm ---
  fun updateAlarmConfig(hour: Int, minute: Int, label: String) {
    alarmStateFlow.value = Triple(hour.coerceIn(0, 23), minute.coerceIn(0, 59), label)
  }

  fun triggerSetAlarm(
    hour: Int = alarmStateFlow.value.first,
    minute: Int = alarmStateFlow.value.second,
    label: String = alarmStateFlow.value.third,
  ) {
    reportResult(executor.setAlarm(hour, minute, label))
  }

  fun openClockAlarms() {
    reportResult(executor.openClockAlarms())
  }

  // --- Music ---
  fun triggerMediaAction(action: MediaAction) {
    val res = executor.dispatchMediaAction(action)
    isMusicPlayingFlow.value = executor.isMusicCurrentlyPlaying()
    reportResult(res)
  }

  // --- Apps & Aliases ---
  fun updateAppSearchQuery(query: String) {
    appSearchQueryFlow.value = query
  }

  fun launchApp(entry: InstalledAppEntry) {
    reportResult(executor.launchAppPackage(entry.packageName, entry.label))
  }

  fun addCustomAlias(aliasFa: String, app: InstalledAppEntry) {
    val cleanAlias = aliasFa.trim()
    if (cleanAlias.isEmpty()) {
      setStatus("نام مستعار فارسی نمی‌تواند خالی باشد.", isError = true)
      return
    }
    val current = decodeAliases(latestSettings.customAppAliasesJson).toMutableList()
    current.removeAll { it.aliasFa.equals(cleanAlias, ignoreCase = true) }
    current.add(CustomAppAlias(aliasFa = cleanAlias, packageName = app.packageName, appLabel = app.label))
    viewModelScope.launch {
      settingsRepository.setCustomAppAliasesJson(json.encodeToString(current))
      setStatus("نام مستعار «$cleanAlias» برای «${app.label}» ذخیره شد.", isError = false)
    }
  }

  fun removeCustomAlias(alias: CustomAppAlias) {
    val current =
      decodeAliases(latestSettings.customAppAliasesJson).filterNot {
        it.aliasFa == alias.aliasFa && it.packageName == alias.packageName
      }
    viewModelScope.launch {
      settingsRepository.setCustomAppAliasesJson(json.encodeToString(current))
    }
  }

  // --- Notifications ---
  fun summarizeNotificationsOffline(speakAloud: Boolean) {
    if (!notificationAccessFlow.value) {
      setStatus(
        "برای خواندن اعلان‌ها ابتدا باید دسترسی رسمی Notification Access را به دستیار زرنگ بدهید.",
        isError = true,
      )
      return
    }
    val summary = ZirakNotificationStore.buildOfflineSummary(ZirakNotificationStore.notifications.value)
    notificationSummaryFlow.value = summary
    if (speakAloud) {
      val voiceProfile = PersianVoiceProfiles.findById(latestSettings.selectedVoiceProfileId)
      ttsManager.speak(
        text = summary,
        profile = voiceProfile,
        speed = latestSettings.ttsSpeed,
        volume = latestSettings.ttsVolume,
      )
    }
  }

  fun summarizeNotificationsWithAi() {
    val items = ZirakNotificationStore.notifications.value
    if (items.isEmpty()) {
      setStatus("اعلانی برای خلاصه‌سازی وجود ندارد.", isError = true)
      return
    }
    val profile = uiState.value.activeApiProfile
    viewModelScope.launch {
      isSummarizingAiFlow.value = true
      try {
        val prompt =
          buildString {
            appendLine("اعلان‌های اخیر گوشی کاربر را به فارسی بسیار کوتاه، دقیق و اولویت‌بندی‌شده خلاصه کن:")
            items.take(15).forEach { n ->
              appendLine("- برنامه ${n.appName}: ${n.title} | ${n.text}")
            }
          }
        val effectiveSettings =
          if (latestSettings.aiEngineMode == AiEngineMode.CUSTOM_PROFILE && profile == null) {
            latestSettings.copy(aiEngineMode = AiEngineMode.BUILT_IN_GEMINI)
          } else {
            latestSettings
          }
        val outcome =
          aiRepository.summarizePromptOnce(
            settings = effectiveSettings,
            activeProfileId = profile?.id,
            prompt = prompt,
          )
        notificationSummaryFlow.value = outcome.replyText
        if (latestSettings.autoSpeakVoiceReplies) {
          val voiceProfile = PersianVoiceProfiles.findById(latestSettings.selectedVoiceProfileId)
          ttsManager.speak(
            text = outcome.replyText,
            profile = voiceProfile,
            speed = latestSettings.ttsSpeed,
            volume = latestSettings.ttsVolume,
          )
        }
      } catch (e: Exception) {
        setStatus(e.message ?: "خطا در خلاصه‌سازی هوشمند اعلان‌ها.", isError = true)
      } finally {
        isSummarizingAiFlow.value = false
      }
    }
  }

  fun clearNotificationsList() {
    ZirakNotificationStore.clear()
    notificationSummaryFlow.value = null
  }

  fun clearBanner() {
    bannerFlow.value = null to false
  }

  private fun reportResult(result: Result<String>) {
    result
      .onSuccess { setStatus(it, isError = false) }
      .onFailure { setStatus(it.message ?: "اجرای فرمان ناموفق بود.", isError = true) }
  }

  private fun setStatus(msg: String, isError: Boolean) {
    bannerFlow.value = msg to isError
  }

  private fun decodeAliases(rawJson: String): List<CustomAppAlias> {
    return runCatching { json.decodeFromString<List<CustomAppAlias>>(rawJson) }
      .getOrDefault(emptyList())
  }

  class Factory(
    private val application: Application,
    private val aiRepository: AiRepository,
    private val settingsRepository: SettingsRepository,
    private val sttManager: PersianSttManager,
    private val ttsManager: PersianTtsManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(PhoneCommandsViewModel::class.java)) {
        return PhoneCommandsViewModel(
          application = application,
          aiRepository = aiRepository,
          settingsRepository = settingsRepository,
          sttManager = sttManager,
          ttsManager = ttsManager,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
