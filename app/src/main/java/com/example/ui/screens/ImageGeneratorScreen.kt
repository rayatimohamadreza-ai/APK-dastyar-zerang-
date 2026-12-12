package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.GeneratedImageEntity
import com.example.model.AiEngineMode
import com.example.model.ImageAspectRatio
import com.example.model.ImageStylePreset
import com.example.model.PromptCategory
import com.example.model.PromptTemplateItem
import com.example.ui.components.GeneratedImageDetailCard
import com.example.ui.components.PromptLibrarySheet
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.viewmodel.ImageGeneratorUiState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageGeneratorScreen(
  uiState: ImageGeneratorUiState,
  customPromptTemplates: List<PromptTemplateItem> = emptyList(),
  bottomBarPadding: Dp,
  onBackClick: () -> Unit,
  onOpenApiSettings: () -> Unit,
  onOpenHistory: () -> Unit,
  onSelectBuiltInEngine: () -> Unit = {},
  onSelectKeylessEngine: () -> Unit = {},
  onSelectProfile: (Long) -> Unit,
  onSelectModel: (String) -> Unit,
  onUpdateCustomModel: (String) -> Unit,
  onPromptInputChange: (String) -> Unit,
  onEnhancedPromptChange: (String) -> Unit,
  onSelectStyle: (ImageStylePreset) -> Unit,
  onSelectAspectRatio: (ImageAspectRatio) -> Unit,
  onEnhancePromptAi: () -> Unit,
  onApplyOfflineTemplate: () -> Unit,
  onGenerateImage: () -> Unit,
  onCancelGeneration: () -> Unit,
  onSelectPreviewImage: (Long) -> Unit,
  onSaveToGallery: (GeneratedImageEntity) -> Unit,
  onCompleteLegacySafSave: (android.net.Uri?) -> Unit,
  onShareImage: (GeneratedImageEntity) -> Unit,
  onDeleteImage: (GeneratedImageEntity) -> Unit,
  onSaveCustomPromptTemplate: (title: String, category: PromptCategory, templateText: String) -> Unit = { _, _, _ -> },
  onDeleteCustomPromptTemplate: (String) -> Unit = {},
  onClearMessages: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val clipboardManager = LocalClipboardManager.current
  var showImagePrompts by remember { mutableStateOf(false) }

  val safLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
      onCompleteLegacySafSave(uri)
    }

  LaunchedEffect(uiState.pendingLegacySafSavePath) {
    if (uiState.pendingLegacySafSavePath != null) {
      safLauncher.launch("Zirak_${System.currentTimeMillis()}.png")
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets =
      WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = stringResource(R.string.section_image_gen_title),
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text =
                when (uiState.engineMode) {
                  AiEngineMode.BUILT_IN_GEMINI -> "Gemini داخلی (Firebase AI)"
                  AiEngineMode.KEYLESS_PUBLIC -> "مدل‌های رایگان بدون کلید (FLUX / Turbo)"
                  AiEngineMode.CUSTOM_PROFILE ->
                    uiState.selectedProfile?.let { "${it.name} • ${it.providerType.displayName}" }
                      ?: "استودیو تصویرسازی فارسی"
                },
              style = MaterialTheme.typography.labelSmall,
              color = primary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("image_gen_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          IconButton(
            onClick = onOpenHistory,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("image_gen_history_button"),
          ) {
            Icon(Icons.Rounded.History, contentDescription = "آرشیو تصاویر", tint = primary)
          }
          IconButton(
            onClick = onOpenApiSettings,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("image_gen_api_button"),
          ) {
            Icon(Icons.Rounded.Key, contentDescription = "تنظیمات API", tint = primary)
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
        modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
        contentPadding =
          PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = bottomBarPadding + 32.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (!uiState.statusMessage.isNullOrBlank() || !uiState.errorMessage.isNullOrBlank()) {
          item {
            val isError = !uiState.errorMessage.isNullOrBlank()
            val bannerColor = if (isError) NeonError else NeonGreen
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = bannerColor.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.55f)),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = uiState.errorMessage ?: uiState.statusMessage.orEmpty(),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClearMessages) {
                  Icon(Icons.Rounded.Close, contentDescription = "بستن پیام")
                }
              }
            }
          }
        }

        // 1. Provider, Model & Transparent Free vs Paid Disclosure
        item {
          ProviderAndDisclosureCard(
            uiState = uiState,
            accentColor = primary,
            onOpenApiSettings = onOpenApiSettings,
            onSelectBuiltInEngine = onSelectBuiltInEngine,
            onSelectKeylessEngine = onSelectKeylessEngine,
            onSelectProfile = onSelectProfile,
            onSelectModel = onSelectModel,
            onUpdateCustomModel = onUpdateCustomModel,
          )
        }

        // 2. Prompt Studio & Persian->English Enhancement
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.28f)),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text("۱. توصیف تصویر (فارسی یا انگلیسی)", style = MaterialTheme.typography.titleMedium)

              OutlinedTextField(
                value = uiState.promptInput,
                onValueChange = onPromptInputChange,
                placeholder = {
                  Text("مثلاً: یک قلعه نورانی روی کوه برفی هنگام غروب با آسمان کهکشانی...")
                },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("image_prompt_input"),
              )

              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedButton(
                  onClick = onEnhancePromptAi,
                  enabled = !uiState.isEnhancingPrompt && !uiState.isGenerating,
                  modifier =
                    Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("enhance_prompt_button"),
                  shape = RoundedCornerShape(14.dp),
                ) {
                  if (uiState.isEnhancingPrompt) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(
                      Icons.Rounded.Translate,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("بهینه‌سازی هوشمند (فارسی ← انگلیسی)")
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = onApplyOfflineTemplate,
                    enabled = !uiState.isEnhancingPrompt && !uiState.isGenerating,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(14.dp),
                  ) {
                    Icon(
                      Icons.Rounded.AutoFixHigh,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("قالب آفلاین")
                  }

                  OutlinedButton(
                    onClick = { showImagePrompts = true },
                    enabled = !uiState.isEnhancingPrompt && !uiState.isGenerating,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(14.dp),
                  ) {
                    Icon(
                      Icons.Rounded.AutoStories,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("الگوها")
                  }
                }
              }

              if (uiState.enhancedEnglishPrompt.isNotBlank()) {
                OutlinedTextField(
                  value = uiState.enhancedEnglishPrompt,
                  onValueChange = onEnhancedPromptChange,
                  label = { Text("پرامپت نهایی انگلیسی قابل ویرایش") },
                  minLines = 2,
                  maxLines = 4,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().testTag("enhanced_prompt_input"),
                )
              }
            }
          }
        }

        // 3. Style Presets & Aspect Ratio
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.25f)),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text("۲. سبک هنری و نسبت تصویر", style = MaterialTheme.typography.titleMedium)

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ImageStylePreset.entries.forEach { preset ->
                  val selected = preset == uiState.selectedStyle
                  Surface(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectStyle(preset) }
                        .testTag("image_style_${preset.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color =
                      if (selected) primary.copy(alpha = 0.22f)
                      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border =
                      BorderStroke(
                        if (selected) 1.4.dp else 0.8.dp,
                        if (selected) primary else MaterialTheme.colorScheme.outline,
                      ),
                  ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                      Text(
                        text = preset.labelFa,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = preset.subtitleFa,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ImageAspectRatio.entries.forEach { ratio ->
                  val selected = ratio == uiState.selectedAspectRatio
                  FilterChip(
                    selected = selected,
                    onClick = { onSelectAspectRatio(ratio) },
                    label = { Text(ratio.labelFa) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = primary.copy(alpha = 0.22f),
                        selectedLabelColor = primary,
                      ),
                    modifier = Modifier.testTag("aspect_ratio_${ratio.ratioLabel}"),
                  )
                }
              }

              // Primary Generate / Cancel CTA
              if (uiState.isGenerating) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    color = primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.4.dp,
                        color = primary,
                      )
                      Spacer(modifier = Modifier.width(10.dp))
                      Text("در حال ساخت تصویر با هوش مصنوعی (۳۰ تا ۶۰ ثانیه)...")
                    }
                  }

                  OutlinedButton(
                    onClick = onCancelGeneration,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(14.dp),
                  ) {
                    Text("لغو", color = NeonError)
                  }
                }
              } else {
                Button(
                  onClick = onGenerateImage,
                  enabled =
                    (uiState.engineMode != AiEngineMode.CUSTOM_PROFILE || uiState.selectedProfile != null) &&
                      uiState.supportInfo?.supportsImageGeneration == true,
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("generate_image_button"),
                  shape = RoundedCornerShape(16.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = primary),
                ) {
                  Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = ZirakBgDeep,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text =
                      when (uiState.engineMode) {
                        AiEngineMode.BUILT_IN_GEMINI -> "ساخت تصویر با Gemini داخلی"
                        AiEngineMode.KEYLESS_PUBLIC -> "ساخت تصویر رایگان (بدون کلید)"
                        AiEngineMode.CUSTOM_PROFILE ->
                          if (uiState.isFreeTierSelected) "ساخت تصویر (مدل رایگان / آزمایشی)"
                          else "ساخت تصویر (مدل اعتباری / پولی)"
                      },
                    color = ZirakBgDeep,
                    style = MaterialTheme.typography.titleMedium,
                  )
                }
              }
            }
          }
        }

        // 4. Active Result Preview
        uiState.activePreviewImage?.let { preview ->
          item {
            GeneratedImageDetailCard(
              image = preview,
              accentColor = primary,
              onSaveToGallery = { onSaveToGallery(preview) },
              onShare = { onShareImage(preview) },
              onCopyPrompt = {
                clipboardManager.setText(
                  AnnotatedString(preview.enhancedPrompt.ifBlank { preview.originalPrompt })
                )
              },
              onDelete = { onDeleteImage(preview) },
            )
          }
        }

        // 5. Recent Generated Images Strip
        if (uiState.recentImages.size > 1) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "تصاویر اخیر (${uiState.recentImages.size})",
                  style = MaterialTheme.typography.titleMedium,
                )
                TextButton(onClick = onOpenHistory) { Text("مشاهده آرشیو کامل") }
              }

              LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(uiState.recentImages, key = { it.id }) { img ->
                  val isActive = img.id == uiState.activePreviewImage?.id
                  Surface(
                    modifier =
                      Modifier.size(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectPreviewImage(img.id) },
                    shape = RoundedCornerShape(14.dp),
                    border =
                      BorderStroke(
                        if (isActive) 2.dp else 1.dp,
                        if (isActive) primary else MaterialTheme.colorScheme.outline,
                      ),
                  ) {
                    AsyncImage(
                      model = File(img.localFilePath),
                      contentDescription = img.originalPrompt,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize().background(ZirakBgDeep),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showImagePrompts) {
    PromptLibrarySheet(
      customTemplates = customPromptTemplates,
      initialCategory = PromptCategory.IMAGE,
      onInsertPrompt = { inserted -> onPromptInputChange(inserted) },
      onSaveCustomTemplate = onSaveCustomPromptTemplate,
      onDeleteCustomTemplate = onDeleteCustomPromptTemplate,
      onDismiss = { showImagePrompts = false },
    )
  }
}

@Composable
private fun ProviderAndDisclosureCard(
  uiState: ImageGeneratorUiState,
  accentColor: Color,
  onOpenApiSettings: () -> Unit,
  onSelectBuiltInEngine: () -> Unit,
  onSelectKeylessEngine: () -> Unit,
  onSelectProfile: (Long) -> Unit,
  onSelectModel: (String) -> Unit,
  onUpdateCustomModel: (String) -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = ZirakSurface.copy(alpha = 0.94f),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("سرویس‌دهنده و شفافیت هزینه", style = MaterialTheme.typography.titleMedium)
        if (uiState.profiles.isEmpty()) {
          TextButton(onClick = onOpenApiSettings) {
            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("افزودن کلید دلخواه")
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = uiState.engineMode == AiEngineMode.KEYLESS_PUBLIC,
          onClick = onSelectKeylessEngine,
          label = { Text("مدل‌های رایگان بدون کلید (FLUX / Turbo)") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = NeonGreen.copy(alpha = 0.22f),
              selectedLabelColor = NeonGreen,
            ),
          modifier = Modifier.testTag("keyless_image_engine_chip"),
        )

        FilterChip(
          selected = uiState.engineMode == AiEngineMode.BUILT_IN_GEMINI,
          onClick = onSelectBuiltInEngine,
          label = { Text("Gemini داخلی (Nano Banana 2.1)") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accentColor.copy(alpha = 0.22f),
              selectedLabelColor = accentColor,
            ),
          modifier = Modifier.testTag("builtin_image_engine_chip"),
        )

        uiState.profiles.forEach { profile ->
          val selected =
            uiState.engineMode == AiEngineMode.CUSTOM_PROFILE && profile.id == uiState.selectedProfile?.id
          FilterChip(
            selected = selected,
            onClick = { onSelectProfile(profile.id) },
            label = { Text("${profile.name} (${profile.providerType.displayName})") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = accentColor.copy(alpha = 0.22f),
                selectedLabelColor = accentColor,
              ),
          )
        }
      }

      val support = uiState.supportInfo
      if (support != null) {
        val boxColor = if (support.supportsImageGeneration) NeonAmber else NeonError
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = boxColor.copy(alpha = 0.12f),
          border = BorderStroke(1.dp, boxColor.copy(alpha = 0.45f)),
        ) {
          Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
            Icon(
              imageVector =
                if (support.supportsImageGeneration) Icons.Rounded.Info else Icons.Rounded.WarningAmber,
              contentDescription = null,
              tint = boxColor,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(support.headlineFa, style = MaterialTheme.typography.labelLarge, color = boxColor)
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = support.disclosureFa,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (support.supportsImageGeneration) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            support.suggestedModels.forEach { option ->
              val selected =
                uiState.customModelInput.isBlank() && uiState.selectedModelId == option.modelId
              val tierColor = if (option.isFreeTier) NeonGreen else NeonAmber
              Surface(
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectModel(option.modelId) },
                shape = RoundedCornerShape(14.dp),
                color =
                  if (selected) accentColor.copy(alpha = 0.18f)
                  else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border =
                  BorderStroke(
                    if (selected) 1.4.dp else 0.8.dp,
                    if (selected) accentColor else MaterialTheme.colorScheme.outline,
                  ),
              ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector =
                        if (option.isFreeTier) Icons.Rounded.Verified else Icons.Rounded.Paid,
                      contentDescription = null,
                      tint = tierColor,
                      modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = if (option.isFreeTier) "رایگان / محدود" else "پولی",
                      style = MaterialTheme.typography.labelSmall,
                      color = tierColor,
                    )
                  }
                  Text(
                    text = option.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = option.costNoticeFa,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }

          OutlinedTextField(
            value = uiState.customModelInput,
            onValueChange = onUpdateCustomModel,
            label = { Text("یا شناسه مدل دلخواه تصویرساز (اختیاری)") },
            placeholder = { Text(uiState.selectedModelId) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }
  }
}
