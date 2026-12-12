package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PersianPromptLibraryCatalog
import com.example.model.PromptCategory
import com.example.model.PromptTemplateItem
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import kotlinx.coroutines.launch

/**
 * Interactive Persian Prompt Templates browser with one-click Copy and one-click Insert to Chat.
 * Used both as a dedicated tab inside SettingsScreen and as a standalone screen.
 */
@Composable
fun PromptTemplatesTabContent(
  customTemplates: List<PromptTemplateItem>,
  bottomPadding: Dp,
  onCopyPrompt: (title: String, promptText: String) -> Unit,
  onInsertIntoChat: (promptText: String) -> Unit,
  onSaveCustomTemplate: (title: String, category: PromptCategory, templateText: String) -> Unit,
  onDeleteCustomTemplate: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  var selectedCategory by remember { mutableStateOf(PromptCategory.ALL) }
  var searchQuery by remember { mutableStateOf("") }
  var templateForVariables by remember { mutableStateOf<PromptTemplateItem?>(null) }
  var showCreateCustomDialog by remember { mutableStateOf(false) }

  val combinedTemplates =
    remember(customTemplates) {
      customTemplates + PersianPromptLibraryCatalog.builtInTemplates
    }
  val filtered =
    remember(combinedTemplates, selectedCategory, searchQuery) {
      PersianPromptLibraryCatalog.filterTemplates(
        allTemplates = combinedTemplates,
        category = selectedCategory,
        query = searchQuery,
      )
    }

  LazyColumn(
    modifier = modifier.fillMaxSize().testTag("settings_prompt_templates_list"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding + 28.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ZirakSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, primary.copy(alpha = 0.42f)),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Box(
                modifier =
                  Modifier.size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(primary, secondary))),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoStories,
                  contentDescription = null,
                  tint = ZirakBgDeep,
                  modifier = Modifier.size(21.dp),
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "پرامپت‌های آماده فارسی",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = "${combinedTemplates.size} الگو برای خلاصه‌سازی، ترجمه، نگارش و کدنویسی",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            OutlinedButton(
              onClick = { showCreateCustomDialog = true },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .testTag("settings_add_custom_prompt_button"),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.6f)),
            ) {
              Icon(
                Icons.Rounded.Add,
                contentDescription = null,
                tint = NeonPurple,
                modifier = Modifier.size(17.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("قالب من", color = NeonPurple)
            }
          }

          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("جست‌وجو: خلاصه‌سازی، ترجمه، نامه، ایمیل، کد...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("settings_prompt_search_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            PromptCategory.entries.forEach { category ->
              val selected = category == selectedCategory
              FilterChip(
                selected = selected,
                onClick = { selectedCategory = category },
                label = { Text(category.labelFa) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = primary.copy(alpha = 0.22f),
                    selectedLabelColor = primary,
                  ),
                modifier = Modifier.testTag("settings_prompt_cat_${category.id}"),
              )
            }
          }
        }
      }
    }

    if (filtered.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = ZirakSurfaceElevated.copy(alpha = 0.78f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoStories,
              contentDescription = null,
              tint = secondary,
              modifier = Modifier.size(34.dp),
            )
            Text(
              text =
                if (selectedCategory == PromptCategory.CUSTOM) {
                  "هنوز پرامپت شخصی نساخته‌اید. روی «قالب من» بزنید تا الگوی دلخواه ذخیره شود."
                } else {
                  "الگویی با این عبارت پیدا نشد."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filtered, key = { it.id }) { template ->
        val placeholders =
          remember(template.id, template.templateText) {
            PersianPromptLibraryCatalog.extractPlaceholders(template.templateText)
          }
        val categoryObj = PromptCategory.fromId(template.categoryId)

        Surface(
          modifier = Modifier.fillMaxWidth().testTag("settings_prompt_card_${template.id}"),
          shape = RoundedCornerShape(18.dp),
          color = ZirakSurface.copy(alpha = 0.92f),
          border =
            BorderStroke(
              1.dp,
              if (template.isCustom) NeonPurple.copy(alpha = 0.50f) else primary.copy(alpha = 0.28f),
            ),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = template.titleFa,
                  style = MaterialTheme.typography.titleSmall,
                  color = primary,
                )
                Text(
                  text = template.subtitleFa,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                StageStatusPill(
                  text = if (template.isCustom) "شخصی" else categoryObj.labelFa,
                  color = if (template.isCustom) NeonPurple else secondary,
                  isActive = template.isCustom,
                )
                if (template.isCustom) {
                  IconButton(
                    onClick = { onDeleteCustomTemplate(template.id) },
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .testTag("delete_prompt_${template.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Delete,
                      contentDescription = "حذف الگوی شخصی",
                      tint = NeonError,
                      modifier = Modifier.size(19.dp),
                    )
                  }
                }
              }
            }

            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              color = ZirakSurfaceElevated.copy(alpha = 0.72f),
              border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Text(
                text = template.templateText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(10.dp),
              )
            }

            if (placeholders.isNotEmpty()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "متغیرها: ${placeholders.joinToString(" • ")}",
                  style = MaterialTheme.typography.labelSmall,
                  color = NeonPurple,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                  onClick = { templateForVariables = template },
                  modifier = Modifier.testTag("fill_vars_${template.id}"),
                ) {
                  Icon(
                    Icons.Rounded.EditNote,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = NeonPurple,
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("پر کردن جای‌خالی", color = NeonPurple)
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = { onCopyPrompt(template.titleFa, template.templateText) },
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("copy_prompt_${template.id}"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, secondary.copy(alpha = 0.65f)),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = null,
                  tint = secondary,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("کپی با یک کلیک", color = secondary, maxLines = 1)
              }

              Button(
                onClick = { onInsertIntoChat(template.templateText) },
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("insert_chat_prompt_${template.id}"),
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = primary,
                    contentColor = ZirakBgDeep,
                  ),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Send,
                  contentDescription = null,
                  modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("قرار دادن در چت", fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }
          }
        }
      }
    }
  }

  templateForVariables?.let { selectedTemplate ->
    val fields =
      remember(selectedTemplate) {
        PersianPromptLibraryCatalog.extractPlaceholders(selectedTemplate.templateText)
      }
    val valuesMap = remember(selectedTemplate) { mutableStateMapOf<String, String>() }

    AlertDialog(
      onDismissRequest = { templateForVariables = null },
      containerColor = ZirakSurface,
      title = { Text(selectedTemplate.titleFa, style = MaterialTheme.typography.titleMedium) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "متغیرهای زیر را تکمیل کنید و مستقیماً کپی یا به چت ارسال کنید:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          fields.forEach { key ->
            OutlinedTextField(
              value = valuesMap[key].orEmpty(),
              onValueChange = { valuesMap[key] = it },
              label = { Text(key.replace("_", " ")) },
              minLines = if (key in setOf("متن", "کد", "یادداشت", "شرح_نیاز", "نکات_کلیدی")) 3 else 1,
              maxLines = 5,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val built =
              PersianPromptLibraryCatalog.applyPlaceholders(
                templateText = selectedTemplate.templateText,
                values = valuesMap,
              )
            templateForVariables = null
            onInsertIntoChat(built)
          },
          colors = ButtonDefaults.buttonColors(containerColor = primary),
        ) {
          Text("درج در چت", color = ZirakBgDeep, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            val built =
              PersianPromptLibraryCatalog.applyPlaceholders(
                templateText = selectedTemplate.templateText,
                values = valuesMap,
              )
            templateForVariables = null
            onCopyPrompt(selectedTemplate.titleFa, built)
          }
        ) {
          Text("کپی نسخه تکمیل‌شده")
        }
      },
    )
  }

  if (showCreateCustomDialog) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var chosenCategory by remember { mutableStateOf(PromptCategory.WRITING) }

    AlertDialog(
      onDismissRequest = { showCreateCustomDialog = false },
      containerColor = ZirakSurface,
      title = { Text("ساخت پرامپت شخصی جدید", style = MaterialTheme.typography.titleMedium) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("عنوان الگو") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_custom_prompt_title_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(
                PromptCategory.WRITING,
                PromptCategory.SUMMARY,
                PromptCategory.TRANSLATION,
                PromptCategory.CODING,
                PromptCategory.LEARNING,
                PromptCategory.IMAGE,
              )
              .forEach { cat ->
                FilterChip(
                  selected = cat == chosenCategory,
                  onClick = { chosenCategory = cat },
                  label = { Text(cat.labelFa) },
                )
              }
          }
          OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("متن پرامپت (برای جای‌خالی از {موضوع} استفاده کنید)") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth().testTag("settings_custom_prompt_body_input"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (title.isNotBlank() && body.isNotBlank()) {
              onSaveCustomTemplate(title.trim(), chosenCategory, body.trim())
              showCreateCustomDialog = false
            }
          },
          enabled = title.isNotBlank() && body.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = primary),
        ) {
          Text("ذخیره الگو", color = ZirakBgDeep, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateCustomDialog = false }) { Text("انصراف") }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptTemplatesScreen(
  customTemplates: List<PromptTemplateItem>,
  bottomBarPadding: Dp,
  onInsertIntoChat: (String) -> Unit,
  onSaveCustomTemplate: (title: String, category: PromptCategory, templateText: String) -> Unit,
  onDeleteCustomTemplate: (String) -> Unit,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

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
            text = "پرامپت‌های آماده فارسی",
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("prompt_templates_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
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
      PromptTemplatesTabContent(
        customTemplates = customTemplates,
        bottomPadding = bottomBarPadding,
        onCopyPrompt = { title, text ->
          clipboard.setText(AnnotatedString(text))
          scope.launch { snackbarHostState.showSnackbar("پرامپت «$title» در حافظه کپی شد.") }
        },
        onInsertIntoChat = onInsertIntoChat,
        onSaveCustomTemplate = { title, cat, body ->
          onSaveCustomTemplate(title, cat, body)
          scope.launch { snackbarHostState.showSnackbar("الگوی «$title» ذخیره شد.") }
        },
        onDeleteCustomTemplate = { id ->
          onDeleteCustomTemplate(id)
          scope.launch { snackbarHostState.showSnackbar("الگوی شخصی حذف شد.") }
        },
        modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
      )
    }
  }
}
