package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiEngineMode
import com.example.model.AiModelInfo
import com.example.model.AiProviderType
import com.example.model.ApiProfileUi
import com.example.model.BuiltInGeminiCatalog
import com.example.model.KeylessPublicCatalog
import com.example.ui.components.StageStatusPill
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.viewmodel.ApiSettingsUiState
import com.example.ui.viewmodel.ModelFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiSettingsScreen(
  uiState: ApiSettingsUiState,
  onBackClick: () -> Unit,
  onSetAiEngineMode: (AiEngineMode) -> Unit = {},
  onSetUseBuiltInGemini: (Boolean) -> Unit = {},
  onSelectBuiltInGeminiModel: (String) -> Unit = {},
  onSelectKeylessChatModel: (String) -> Unit = {},
  onInspectProfile: (Long) -> Unit,
  onSaveProfile: (
    editingId: Long?,
    name: String,
    provider: AiProviderType,
    rawKey: String,
    baseUrl: String,
    modelId: String,
    isDefault: Boolean,
    autoFallback: Boolean,
    onDone: () -> Unit,
  ) -> Unit,
  onTestAndFetch: (Long) -> Unit,
  onSetDefaultProfile: (Long) -> Unit,
  onSelectModel: (Long, String) -> Unit,
  onDeleteProfile: (Long) -> Unit,
  onFilterChange: (ModelFilter) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onClearMessages: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  var showEditor by remember { mutableStateOf(false) }
  var editingProfile by remember { mutableStateOf<ApiProfileUi?>(null) }

  val inspectedProfile =
    remember(uiState.profiles, uiState.inspectedProfileId) {
      uiState.profiles.firstOrNull { it.id == uiState.inspectedProfileId }
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = { Text("مدیریت API و مدل‌ها", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("api_settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          IconButton(
            onClick = {
              onClearMessages()
              editingProfile = null
              showEditor = true
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("add_api_profile_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "افزودن پروفایل API",
              tint = primary,
            )
          }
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
      LazyColumn(
        modifier =
          Modifier.widthIn(max = 640.dp)
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth().testTag("ai_engine_mode_selector_card"),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.1.dp, primary.copy(alpha = 0.45f)),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = "موتور فعال هوش مصنوعی",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                AiEngineMode.entries.forEach { mode ->
                  val selected = uiState.aiEngineMode == mode
                  FilterChip(
                    selected = selected,
                    onClick = { onSetAiEngineMode(mode) },
                    label = { Text(mode.labelFa, style = MaterialTheme.typography.labelMedium) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primary.copy(alpha = 0.22f),
                        selectedLabelColor = primary,
                      ),
                    modifier = Modifier.testTag("engine_mode_chip_${mode.id}"),
                  )
                }
              }
              Text(
                text =
                  when (uiState.aiEngineMode) {
                    AiEngineMode.BUILT_IN_GEMINI ->
                      "حالت پیش‌فرض فعال: Gemini داخلی رایگان (Firebase AI Logic) بدون نیاز به کلید؛ پشتیبان متن، تصویر، PDF و صوت."
                    AiEngineMode.KEYLESS_PUBLIC ->
                      "حالت رایگان عمومی فعال: مدل‌های ChatGPT Free، DeepSeek، Mistral و Qwen بدون کلید API (دارای محدودیت نرخ سرور عمومی)."
                    AiEngineMode.CUSTOM_PROFILE ->
                      "حالت کلید شخصی (BYOK): اتصال مستقیم با کلید رمزنگاری‌شده خودتان."
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        item {
          val isBuiltInActive = uiState.aiEngineMode == AiEngineMode.BUILT_IN_GEMINI
          Surface(
            modifier = Modifier.fillMaxWidth().testTag("built_in_gemini_card"),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border =
              BorderStroke(
                width = if (isBuiltInActive) 1.4.dp else 1.dp,
                color = if (isBuiltInActive) primary else MaterialTheme.colorScheme.outline,
              ),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Gemini داخلی (Firebase AI Logic • بدون کلید)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text =
                      if (isBuiltInActive) {
                        "فعال برای چت متنی، تحلیل PDF/تصویر، صوتی، مکالمه زنده و تصویرسازی"
                      } else {
                        "غیرفعال — با روشن کردن کلید یا انتخاب مدل فعال می‌شود"
                      },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                  checked = isBuiltInActive,
                  onCheckedChange = onSetUseBuiltInGemini,
                  modifier = Modifier.testTag("built_in_gemini_switch"),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                BuiltInGeminiCatalog.textModels.forEach { model ->
                  val selected = isBuiltInActive && model.modelId == uiState.builtInGeminiModelId
                  FilterChip(
                    selected = selected,
                    onClick = { onSelectBuiltInGeminiModel(model.modelId) },
                    label = { Text(model.displayName, style = MaterialTheme.typography.labelMedium) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primary.copy(alpha = 0.22f),
                        selectedLabelColor = primary,
                      ),
                    modifier = Modifier.testTag("builtin_model_chip_${model.modelId}"),
                  )
                }
              }

              val activeBuiltInSpec = BuiltInGeminiCatalog.findTextModel(uiState.builtInGeminiModelId)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = activeBuiltInSpec.subtitleFa,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                StageStatusPill(
                  text = if (activeBuiltInSpec.requiresBlazeBilling) "پلن Blaze" else "بدون کلید",
                  color = if (activeBuiltInSpec.requiresBlazeBilling) NeonAmber else NeonGreen,
                  isActive = true,
                )
              }
            }
          }
        }

        item {
          val isKeylessActive = uiState.aiEngineMode == AiEngineMode.KEYLESS_PUBLIC
          Surface(
            modifier = Modifier.fillMaxWidth().testTag("keyless_public_chat_card"),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border =
              BorderStroke(
                width = if (isKeylessActive) 1.4.dp else 1.dp,
                color = if (isKeylessActive) NeonGreen else MaterialTheme.colorScheme.outline,
              ),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "مدل‌های رایگان عمومی بدون کلید API",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "دسترسی رایگان به ChatGPT (OpenAI)، DeepSeek، Mistral و Qwen Coder بدون ثبت کلید",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StageStatusPill(
                  text = if (isKeylessActive) "فعال" else "بدون کلید",
                  color = NeonGreen,
                  isActive = isKeylessActive,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                KeylessPublicCatalog.chatModels.forEach { spec ->
                  val selected = isKeylessActive && spec.modelId == uiState.keylessChatModelId
                  FilterChip(
                    selected = selected,
                    onClick = { onSelectKeylessChatModel(spec.modelId) },
                    label = { Text(spec.displayName, style = MaterialTheme.typography.labelMedium) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonGreen.copy(alpha = 0.22f),
                        selectedLabelColor = NeonGreen,
                      ),
                    modifier = Modifier.testTag("keyless_model_chip_${spec.modelId}"),
                  )
                }
              }

              val activeKeylessSpec = KeylessPublicCatalog.findChatModel(uiState.keylessChatModelId)
              Text(
                text = "${activeKeylessSpec.familyLabelFa} • ${activeKeylessSpec.subtitleFa}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ZirakSurface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.25f)),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text =
                  "کلیدهای شخصی شما با Android Keystore روی گوشی رمزنگاری می‌شوند و فقط برای اتصال مستقیم به سرویس انتخابی استفاده می‌گردند.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (uiState.testResult != null) {
          item {
            val res = uiState.testResult
            val badgeColor = if (res.success) NeonGreen else NeonError
            Surface(
              modifier = Modifier.fillMaxWidth().testTag("api_test_result_banner"),
              shape = RoundedCornerShape(16.dp),
              color = badgeColor.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector =
                    if (res.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = badgeColor,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = res.messageFa,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        if (uiState.profiles.isEmpty()) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(22.dp),
              color = ZirakSurface.copy(alpha = 0.90f),
              border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
            ) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(
                  imageVector = Icons.Rounded.CloudSync,
                  contentDescription = null,
                  tint = primary,
                  modifier = Modifier.size(44.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                  text = "هنوز پروفایل API دلخواه نساخته‌اید",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text =
                    "Gemini داخلی و مدل‌های رایگان عمومی هم‌اکنون بدون کلید فعال هستند. در صورت نیاز می‌توانید کلید شخصی OpenRouter، Google Gemini، Groq، DeepSeek، OpenAI یا Claude را نیز اضافه کنید.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                  onClick = {
                    editingProfile = null
                    showEditor = true
                  },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("empty_add_profile_button"),
                  colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = ZirakBgDeep),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null)
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("افزودن پروفایل جدید")
                }
              }
            }
          }
        } else {
          items(uiState.profiles, key = { it.id }) { profile ->
            val isInspected = profile.id == uiState.inspectedProfileId
            ApiProfileCard(
              profile = profile,
              isInspected = isInspected,
              isTesting = uiState.isTestingConnection && isInspected,
              accentColor = primary,
              onInspect = { onInspectProfile(profile.id) },
              onTestAndFetch = {
                onInspectProfile(profile.id)
                onTestAndFetch(profile.id)
              },
              onSetDefault = { onSetDefaultProfile(profile.id) },
              onEdit = {
                onClearMessages()
                editingProfile = profile
                showEditor = true
              },
              onDelete = { onDeleteProfile(profile.id) },
            )
          }

          if (inspectedProfile != null) {
            item {
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "فهرست مدل‌های ${inspectedProfile.name}",
                style = MaterialTheme.typography.titleMedium,
                color = primary,
              )
              Spacer(modifier = Modifier.height(8.dp))

              OutlinedTextField(
                value = uiState.modelSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("جست‌وجوی نام یا شناسه مدل...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("model_search_input"),
              )

              Spacer(modifier = Modifier.height(8.dp))

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ModelFilter.entries.forEach { filter ->
                  FilterChip(
                    selected = uiState.selectedFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.labelFa, style = MaterialTheme.typography.labelMedium) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primary.copy(alpha = 0.22f),
                        selectedLabelColor = primary,
                      ),
                  )
                }
              }
            }

            if (uiState.filteredModels.isEmpty()) {
              item {
                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(16.dp),
                  color = ZirakSurface.copy(alpha = 0.8f),
                ) {
                  Text(
                    text =
                      if (uiState.modelsForInspectedProfile.isEmpty()) {
                        "برای دریافت فهرست زنده مدل‌ها، دکمه «تست و دریافت مدل‌ها» را بزنید."
                      } else {
                        "مدلی با این فیلتر یافت نشد."
                      },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                  )
                }
              }
            } else {
              items(uiState.filteredModels, key = { "${inspectedProfile.id}_${it.modelId}" }) { model ->
                ModelItemCard(
                  model = model,
                  isSelected = model.modelId == inspectedProfile.selectedModelId,
                  accentColor = primary,
                  onSelect = { onSelectModel(inspectedProfile.id, model.modelId) },
                )
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
      }
    }
  }

  if (showEditor) {
    ApiProfileEditorDialog(
      existing = editingProfile,
      errorText = uiState.editorError,
      onDismiss = { showEditor = false },
      onSave = { name, provider, rawKey, baseUrl, modelId, isDefault, autoFallback ->
        onSaveProfile(
          editingProfile?.id,
          name,
          provider,
          rawKey,
          baseUrl,
          modelId,
          isDefault,
          autoFallback,
        ) {
          showEditor = false
        }
      },
    )
  }
}

@Composable
private fun ApiProfileCard(
  profile: ApiProfileUi,
  isInspected: Boolean,
  isTesting: Boolean,
  accentColor: Color,
  onInspect: () -> Unit,
  onTestAndFetch: () -> Unit,
  onSetDefault: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onInspect)
        .testTag("api_profile_card_${profile.id}"),
    shape = RoundedCornerShape(20.dp),
    color = ZirakSurface.copy(alpha = 0.92f),
    border =
      BorderStroke(
        width = if (isInspected || profile.isDefault) 1.4.dp else 1.dp,
        color =
          if (isInspected) accentColor else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = profile.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${profile.providerType.displayName} • کلید: ${profile.maskedKey}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (profile.isDefault) {
          StageStatusPill(text = "پیش‌فرض", color = NeonGreen, isActive = true)
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text =
          "مدل فعال: ${profile.selectedModelId.ifBlank { "انتخاب نشده (دریافت مدل بزنید)" }}",
        style = MaterialTheme.typography.labelMedium,
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = "${profile.providerType.tierSummaryFa} • ${profile.providerType.iranAccessNoteFa}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(12.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onTestAndFetch,
          enabled = !isTesting,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("test_profile_${profile.id}"),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = ZirakBgDeep),
        ) {
          if (isTesting) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ZirakBgDeep)
            Spacer(modifier = Modifier.width(6.dp))
          }
          Text("تست و دریافت مدل‌ها", style = MaterialTheme.typography.labelMedium)
        }

        if (!profile.isDefault) {
          OutlinedButton(
            onClick = onSetDefault,
            modifier = Modifier.minimumInteractiveComponentSize(),
            shape = RoundedCornerShape(14.dp),
          ) {
            Text("پیش‌فرض", style = MaterialTheme.typography.labelMedium)
          }
        }

        IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Rounded.Edit, contentDescription = "ویرایش پروفایل", tint = accentColor)
        }

        IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Rounded.Delete, contentDescription = "حذف پروفایل", tint = NeonError)
        }
      }
    }
  }
}

@Composable
private fun ModelItemCard(
  model: AiModelInfo,
  isSelected: Boolean,
  accentColor: Color,
  onSelect: () -> Unit,
) {
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onSelect),
    shape = RoundedCornerShape(16.dp),
    color = if (isSelected) accentColor.copy(alpha = 0.12f) else ZirakSurface.copy(alpha = 0.85f),
    border =
      BorderStroke(
        width = if (isSelected) 1.3.dp else 0.8.dp,
        color = if (isSelected) accentColor else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = model.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (model.supportsVision) {
            Icon(
              imageVector = Icons.Rounded.Image,
              contentDescription = "پشتیبانی تصویر",
              tint = NeonPurple,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = model.modelId,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          StageStatusPill(
            text = if (model.isFree) "رایگان" else "پولی / اعتباری",
            color = if (model.isFree) NeonGreen else NeonPurple,
            isActive = model.isFree,
          )
          StageStatusPill(
            text = model.category.labelFa,
            color = accentColor,
            isActive = false,
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = model.quotaNote,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (isSelected) {
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = "مدل انتخاب‌شده",
          tint = accentColor,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

@Composable
private fun ApiProfileEditorDialog(
  existing: ApiProfileUi?,
  errorText: String?,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    provider: AiProviderType,
    rawKey: String,
    baseUrl: String,
    modelId: String,
    isDefault: Boolean,
    autoFallback: Boolean,
  ) -> Unit,
) {
  var selectedProvider by remember {
    mutableStateOf(existing?.providerType ?: AiProviderType.OPENROUTER)
  }
  var profileName by remember { mutableStateOf(existing?.name ?: selectedProvider.displayName) }
  var rawApiKey by remember { mutableStateOf("") }
  var showKey by remember { mutableStateOf(false) }
  var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: selectedProvider.defaultBaseUrl) }
  var modelId by remember { mutableStateOf(existing?.selectedModelId ?: "") }
  var isDefault by remember { mutableStateOf(existing?.isDefault ?: true) }
  var autoFallback by remember { mutableStateOf(existing?.autoFallbackEnabled ?: true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurface,
    title = {
      Text(
        text = if (existing == null) "افزودن پروفایل API" else "ویرایش پروفایل API",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("ارائه‌دهنده:", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AiProviderType.entries.forEach { provider ->
            FilterChip(
              selected = selectedProvider == provider,
              onClick = {
                selectedProvider = provider
                if (existing == null) {
                  profileName = provider.displayName
                  baseUrl = provider.defaultBaseUrl
                } else {
                  baseUrl = provider.defaultBaseUrl
                }
              },
              label = { Text(provider.displayName, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }

        Text(
          text = "${selectedProvider.tierSummaryFa}\n${selectedProvider.iranAccessNoteFa}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
          value = profileName,
          onValueChange = { profileName = it },
          label = { Text("نام پروفایل") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
        )

        OutlinedTextField(
          value = rawApiKey,
          onValueChange = { rawApiKey = it },
          label = {
            Text(
              if (existing == null) "کلید API" else "کلید API جدید (برای حفظ کلید قبلی خالی بگذارید)"
            )
          },
          singleLine = true,
          visualTransformation =
            if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showKey = !showKey }) {
              Icon(
                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = "نمایش یا مخفی‌سازی کلید",
              )
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("profile_key_input"),
        )

        OutlinedTextField(
          value = baseUrl,
          onValueChange = { baseUrl = it },
          label = { Text("آدرس سرور (HTTPS)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = modelId,
          onValueChange = { modelId = it },
          label = { Text("مدل پیش‌فرض (اختیاری، یا بعداً از لیست انتخاب کنید)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("پروفایل پیش‌فرض", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = isDefault, onCheckedChange = { isDefault = it })
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("تعویض خودکار هنگام خطا", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = autoFallback, onCheckedChange = { autoFallback = it })
        }

        if (errorText != null) {
          Text(
            text = errorText,
            style = MaterialTheme.typography.bodyMedium,
            color = NeonError,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(profileName, selectedProvider, rawApiKey, baseUrl, modelId, isDefault, autoFallback)
        },
        modifier = Modifier.testTag("save_profile_confirm_button"),
      ) {
        Text("ذخیره و تست", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("انصراف") }
    },
  )
}
