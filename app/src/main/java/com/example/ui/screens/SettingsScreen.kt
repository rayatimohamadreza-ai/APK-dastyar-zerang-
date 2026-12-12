package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.ZirakSettingsData
import com.example.model.PersianPromptLibraryCatalog
import com.example.model.PromptCategory
import com.example.ui.components.NeonThemeMenuSheet
import com.example.ui.components.NeonThemeMenuTriggerButton
import com.example.ui.components.PromptTemplatesTabContent
import com.example.ui.theme.NeonAccent
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  settings: ZirakSettingsData,
  bottomBarPadding: Dp,
  onSelectAccent: (NeonAccent) -> Unit,
  onToggleLightAnimations: (Boolean) -> Unit,
  onToggleSmartMemory: (Boolean) -> Unit,
  onToggleAutoSelectModel: (Boolean) -> Unit,
  onOpenApiSettings: () -> Unit,
  onOpenVoiceModelMenu: () -> Unit,
  onOpenVoiceSettings: () -> Unit,
  onOpenTtsDiagnostics: () -> Unit = {},
  onOpenLiveTalk: () -> Unit,
  onOpenPromptTemplatesScreen: () -> Unit,
  onInsertPromptIntoChat: (String) -> Unit,
  onSaveCustomPromptTemplate: (title: String, category: PromptCategory, templateText: String) -> Unit,
  onDeleteCustomPromptTemplate: (String) -> Unit,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val clipboard = LocalClipboardManager.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var selectedTabIndex by remember { mutableIntStateOf(0) }
  var miuiExpanded by remember { mutableStateOf(false) }
  var vpnExpanded by remember { mutableStateOf(false) }
  var showNeonMenu by remember { mutableStateOf(false) }

  val customTemplates =
    remember(settings.customPromptTemplatesJson) {
      PersianPromptLibraryCatalog.decodeCustomTemplates(settings.customPromptTemplatesJson)
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    contentWindowInsets =
      WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.section_settings_title),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          NeonThemeMenuTriggerButton(
            accentColor = primary,
            onClick = { showNeonMenu = true },
            modifier = Modifier.padding(end = 8.dp).testTag("settings_neon_menu_button"),
          )
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
          ),
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()) {
        // Segmented Neon Tabs in Settings: General Settings vs Prompt Templates
        Surface(
          modifier =
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
          shape = RoundedCornerShape(16.dp),
          color = ZirakSurface.copy(alpha = 0.92f),
          border = BorderStroke(1.dp, primary.copy(alpha = 0.28f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val generalSelected = selectedTabIndex == 0
            Surface(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { selectedTabIndex = 0 }
                  .testTag("settings_tab_general"),
              shape = RoundedCornerShape(12.dp),
              color =
                if (generalSelected) primary.copy(alpha = 0.22f) else Color.Transparent,
              border =
                if (generalSelected) BorderStroke(1.dp, primary.copy(alpha = 0.7f)) else null,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Tune,
                  contentDescription = null,
                  tint = if (generalSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "تنظیمات برنامه",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (generalSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (generalSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            val promptsSelected = selectedTabIndex == 1
            Surface(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { selectedTabIndex = 1 }
                  .testTag("settings_tab_prompts"),
              shape = RoundedCornerShape(12.dp),
              color =
                if (promptsSelected) NeonPurple.copy(alpha = 0.22f) else Color.Transparent,
              border =
                if (promptsSelected) BorderStroke(1.dp, NeonPurple.copy(alpha = 0.7f)) else null,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoStories,
                  contentDescription = null,
                  tint = if (promptsSelected) NeonPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "پرامپت‌های آماده",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (promptsSelected) FontWeight.Bold else FontWeight.Medium,
                  color =
                    if (promptsSelected) NeonPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        if (selectedTabIndex == 1) {
          PromptTemplatesTabContent(
            customTemplates = customTemplates,
            bottomPadding = bottomBarPadding,
            onCopyPrompt = { title, text ->
              clipboard.setText(AnnotatedString(text))
              scope.launch { snackbarHostState.showSnackbar("پرامپت «$title» در حافظه کپی شد.") }
            },
            onInsertIntoChat = onInsertPromptIntoChat,
            onSaveCustomTemplate = { title, category, body ->
              onSaveCustomPromptTemplate(title, category, body)
              scope.launch { snackbarHostState.showSnackbar("الگوی «$title» ذخیره شد.") }
            },
            onDeleteCustomTemplate = { id ->
              onDeleteCustomPromptTemplate(id)
              scope.launch { snackbarHostState.showSnackbar("الگوی شخصی حذف شد.") }
            },
            modifier = Modifier.weight(1f),
          )
        } else {
          Column(
            modifier =
              Modifier.widthIn(max = 600.dp)
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                  start = 16.dp,
                  end = 16.dp,
                  top = 6.dp,
                  bottom = bottomBarPadding + 32.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            // Quick entry card for Ready Prompt Templates
            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(20.dp))
                  .clickable { selectedTabIndex = 1 }
                  .testTag("settings_prompt_library_card"),
              shape = RoundedCornerShape(20.dp),
              color = ZirakSurface.copy(alpha = 0.94f),
              border = BorderStroke(1.2.dp, NeonPurple.copy(alpha = 0.55f)),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.size(42.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(NeonPurple.copy(alpha = 0.16f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = NeonPurple)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "پرامپت‌های آماده",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "قالب‌های آماده و شخصی برای ارسال سریع",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                IconButton(
                  onClick = onOpenPromptTemplatesScreen,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("settings_open_prompts_fullscreen"),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = "نمایش در صفحه مستقل",
                    tint = NeonPurple,
                  )
                }
              }
            }
          // 0. AI API & Models
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenApiSettings)
                .testTag("settings_api_manager_card"),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, primary.copy(alpha = 0.55f)),
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = primary)
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "مدیریت API و مدل‌ها",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Gemini داخلی، مدل‌های رایگان و کلید شخصی",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          // 0.5 Voice Settings & Quick Voice Model Menu
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenVoiceSettings)
                .testTag("settings_voice_manager_card"),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, secondary.copy(alpha = 0.55f)),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier =
                    Modifier.size(42.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(secondary.copy(alpha = 0.16f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = secondary)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "صداهای فارسی و TTS",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "۸ گوینده زن و مرد، پیش‌نمایش و سرعت گفتار",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              OutlinedButton(
                onClick = onOpenVoiceModelMenu,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_voice_model_menu_from_settings"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, secondary.copy(alpha = 0.6f)),
              ) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = secondary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("انتخاب گوینده و پیش‌نمایش صدا", color = secondary)
              }
              OutlinedButton(
                onClick = onOpenTtsDiagnostics,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_tts_diagnostics_from_settings"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.55f)),
              ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.tts_diagnostics_open_button), color = primary)
              }
            }
          }

          // 0.7 Live Talk & Wake Word
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenLiveTalk)
                .testTag("settings_live_talk_card"),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.2.dp, primary.copy(alpha = 0.45f)),
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = primary)
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "مکالمه زنده و بیدارباش",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "گفت‌وگوی پیوسته و فرمان «مشتی چه خبر؟»",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          // AI Behavior Toggles
          SettingsSectionCard(
            title = "هوش مصنوعی و حافظه هوشمند",
            icon = Icons.Rounded.Psychology,
            accentColor = primary,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("انتخاب خودکار مدل مناسب", style = MaterialTheme.typography.titleMedium)
                Text(
                  "تشخیص نیاز به استدلال، کدنویسی یا تحلیل تصویر و انتخاب بهترین مدل",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Switch(
                checked = settings.autoSelectModelEnabled,
                onCheckedChange = onToggleAutoSelectModel,
                colors = SwitchDefaults.colors(checkedThumbColor = ZirakBgDeep, checkedTrackColor = primary),
              )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("حافظه هوشمند با اجازه کاربر", style = MaterialTheme.typography.titleMedium)
                Text(
                  "پیشنهاد ذخیره ترجیحات پایدار شما با تأیید صریح",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Switch(
                checked = settings.smartMemoryEnabled,
                onCheckedChange = onToggleSmartMemory,
                colors = SwitchDefaults.colors(checkedThumbColor = ZirakBgDeep, checkedTrackColor = primary),
              )
            }
          }

          // 1. Appearance & Optimization
          SettingsSectionCard(
            title = stringResource(R.string.settings_appearance_title),
            icon = Icons.Rounded.Palette,
            accentColor = primary,
          ) {
            Text(
              text = stringResource(R.string.settings_accent_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              NeonAccent.entries.chunked(2).forEach { pair ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  pair.forEach { accent ->
                    val isSelected = accent == settings.selectedAccent
                    NeonAccentOptionChip(
                      accent = accent,
                      selected = isSelected,
                      onClick = { onSelectAccent(accent) },
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
              onClick = { showNeonMenu = true },
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("open_neon_menu_card_button"),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, primary.copy(alpha = 0.55f)),
            ) {
              Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("باز کردن منوی پیش‌نمایش و شخصی‌سازی نئونی", color = primary)
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.settings_motion_title),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = stringResource(R.string.settings_motion_desc),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Spacer(modifier = Modifier.width(12.dp))

              Switch(
                checked = settings.lightAnimationsEnabled,
                onCheckedChange = onToggleLightAnimations,
                modifier = Modifier.testTag("light_animations_switch"),
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = ZirakBgDeep,
                    checkedTrackColor = primary,
                  ),
              )
            }
          }

          // 2. Battery & MIUI Guide
          SettingsExpandableCard(
            title = stringResource(R.string.settings_device_title),
            subtitle = "تنظیمات پایداری سرویس صوتی در پس‌زمینه",
            icon = Icons.Rounded.BatteryChargingFull,
            accentColor = NeonGreen,
            expanded = miuiExpanded,
            onToggle = { miuiExpanded = !miuiExpanded },
            testTag = "miui_guide_toggle",
          ) {
            GuideItem(
              title = "۱. شروع خودکار (Autostart)",
              body = "مدیریت برنامه‌ها > دستیار زرنگ > شروع خودکار را فعال کنید.",
            )
            GuideItem(
              title = "۲. بهینه‌سازی باتری",
              body = "در اطلاعات برنامه، گزینه «بدون محدودیت (No restrictions)» را انتخاب کنید.",
            )
            GuideItem(
              title = "۳. مجوزهای حداقلی",
              body = "دسترسی میکروفون و اعلان فقط در صورت استفاده فعال می‌شوند.",
            )
          }

          // 3. Offline & Online Services
          SettingsExpandableCard(
            title = stringResource(R.string.settings_vpn_title),
            subtitle = "تفکیک بخش‌های آفلاین و سرویس‌های ابری",
            icon = Icons.Rounded.WifiOff,
            accentColor = secondary,
            expanded = vpnExpanded,
            onToggle = { vpnExpanded = !vpnExpanded },
            testTag = "vpn_guide_toggle",
          ) {
            GuideItem(
              title = "امکانات آفلاین گوشی",
              body = "تاریخچه، آلارم، پیامک، اجرای برنامه‌ها و کنترل پخش موسیقی بدون اینترنت کار می‌کنند.",
            )
            GuideItem(
              title = "مدل‌های ابری",
              body = "Gemini داخلی و مدل‌های رایگان عمومی بدون نیاز به کلید API متصل می‌شوند.",
            )
          }

          // 4. Security & Privacy Note
          SettingsSectionCard(
            title = "امنیت و حریم خصوصی",
            icon = Icons.Rounded.Security,
            accentColor = primary,
          ) {
            Text(
              text = "مکالمات، تصاویر و کلیدهای API به‌صورت محلی و رمزنگاری‌شده روی گوشی نگهداری می‌شوند.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          // 5. About Zirak
          SettingsSectionCard(
            title = stringResource(R.string.settings_about_title),
            icon = Icons.Rounded.Info,
            accentColor = primary,
          ) {
            AboutRow(label = "نام برنامه", value = stringResource(R.string.app_name))
            AboutRow(label = "توسعه‌دهنده", value = stringResource(R.string.developer_name))
            AboutRow(label = "شناسه بسته", value = BuildConfig.APPLICATION_ID)
            AboutRow(label = "نسخه", value = BuildConfig.VERSION_NAME, showDivider = false)
          }

            Spacer(modifier = Modifier.height(16.dp))
          }
        }
      }
    }
  }

  if (showNeonMenu) {
    NeonThemeMenuSheet(
      selectedAccent = settings.selectedAccent,
      lightAnimationsEnabled = settings.lightAnimationsEnabled,
      onSelectAccent = onSelectAccent,
      onToggleLightAnimations = onToggleLightAnimations,
      onDismiss = { showNeonMenu = false },
    )
  }
}

@Composable
private fun SettingsSectionCard(
  title: String,
  icon: ImageVector,
  accentColor: Color,
  content: @Composable () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = ZirakSurface.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier.size(36.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(accentColor.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accentColor,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Spacer(modifier = Modifier.height(14.dp))
      content()
    }
  }
}

@Composable
private fun SettingsExpandableCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  expanded: Boolean,
  onToggle: () -> Unit,
  testTag: String,
  content: @Composable () -> Unit,
) {
  val shape = RoundedCornerShape(20.dp)
  Surface(
    modifier = Modifier.fillMaxWidth().clip(shape),
    shape = shape,
    color = ZirakSurface.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggle)
            .padding(16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(36.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(accentColor.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accentColor,
            modifier = Modifier.size(20.dp),
          )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Icon(
          imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = null,
          tint = accentColor,
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          content()
        }
      }
    }
  }
}

@Composable
private fun NeonAccentOptionChip(
  accent: NeonAccent,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(14.dp)
  Surface(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag("accent_option_${accent.key}"),
    shape = shape,
    color = if (selected) accent.container else MaterialTheme.colorScheme.surfaceVariant,
    border =
      BorderStroke(
        width = if (selected) 1.4.dp else 0.8.dp,
        color = if (selected) accent.primary else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(accent.primary))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = accent.labelFa,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      if (selected) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          tint = accent.primary,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun GuideItem(title: String, body: String) {
  Column {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = body,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun AboutRow(label: String, value: String, showDivider: Boolean = true) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    if (showDivider) {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
  }
}
