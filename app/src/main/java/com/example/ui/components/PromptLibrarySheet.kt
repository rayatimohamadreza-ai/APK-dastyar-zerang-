package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PersianPromptLibraryCatalog
import com.example.model.PromptCategory
import com.example.model.PromptTemplateItem
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptLibrarySheet(
  customTemplates: List<PromptTemplateItem>,
  onInsertPrompt: (String) -> Unit,
  onSaveCustomTemplate: (title: String, category: PromptCategory, templateText: String) -> Unit,
  onDeleteCustomTemplate: (String) -> Unit,
  onDismiss: () -> Unit,
  initialCategory: PromptCategory = PromptCategory.ALL,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val clipboard = LocalClipboardManager.current
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  var selectedCategory by remember { mutableStateOf(initialCategory) }
  var searchQuery by remember { mutableStateOf("") }
  var templateForVariables by remember { mutableStateOf<PromptTemplateItem?>(null) }
  var showCreateCustomDialog by remember { mutableStateOf(false) }
  var copiedFeedback by remember { mutableStateOf<String?>(null) }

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

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = ZirakSurface,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(start = 18.dp, end = 18.dp, bottom = 22.dp)
          .testTag("prompt_library_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(primary, secondary))),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoStories,
              contentDescription = null,
              tint = ZirakBgDeep,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text("کتابخانه پرامپت‌های فارسی", style = MaterialTheme.typography.titleLarge)
            Text(
              text = "الگوهای تخصصی آماده با پرکردن خودکار متغیرها",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        OutlinedButton(
          onClick = { showCreateCustomDialog = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("add_custom_prompt_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("قالب من")
        }
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("جست‌وجوی الگو (مثلاً: نامه، کد، ترجمه، خلاصه...)") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("prompt_library_search"),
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
            modifier = Modifier.testTag("prompt_cat_${category.id}"),
          )
        }
      }

      AnimatedVisibility(visible = copiedFeedback != null) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          color = NeonGreen.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.55f)),
        ) {
          Text(
            text = copiedFeedback.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = NeonGreen,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      if (filtered.isEmpty()) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = ZirakSurfaceElevated.copy(alpha = 0.72f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Text(
            text =
              if (selectedCategory == PromptCategory.CUSTOM) {
                "هنوز قالب شخصی ثبت نکرده‌اید. از دکمه «قالب من» برای ساخت پرامپت دلخواه استفاده کنید."
              } else {
                "الگویی مطابق جست‌وجوی شما یافت نشد."
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          filtered.forEach { template ->
            val placeholders =
              remember(template.id, template.templateText) {
                PersianPromptLibraryCatalog.extractPlaceholders(template.templateText)
              }
            val categoryObj = PromptCategory.fromId(template.categoryId)

            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .clickable {
                    if (placeholders.isEmpty()) {
                      onInsertPrompt(template.templateText)
                      onDismiss()
                    } else {
                      templateForVariables = template
                    }
                  }
                  .testTag("prompt_template_${template.id}"),
              shape = RoundedCornerShape(16.dp),
              color = ZirakSurfaceElevated.copy(alpha = 0.78f),
              border =
                BorderStroke(
                  1.dp,
                  if (template.isCustom) NeonPurple.copy(alpha = 0.45f)
                  else primary.copy(alpha = 0.26f),
                ),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    IconButton(
                      onClick = {
                        clipboard.setText(AnnotatedString(template.templateText))
                        copiedFeedback = "«${template.titleFa}» در حافظه کپی شد."
                      },
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .testTag("sheet_copy_prompt_${template.id}"),
                    ) {
                      Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "کپی پرامپت",
                        tint = secondary,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    if (template.isCustom) {
                      IconButton(
                        onClick = { onDeleteCustomTemplate(template.id) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                      ) {
                        Icon(
                          Icons.Rounded.Delete,
                          contentDescription = "حذف قالب شخصی",
                          tint = NeonError,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                  }
                }

                Text(
                  text = template.templateText,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                  maxLines = 3,
                  overflow = TextOverflow.Ellipsis,
                )

                if (placeholders.isNotEmpty()) {
                  Text(
                    text = "فیلدهای قابل تکمیل: ${placeholders.joinToString(" • ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonPurple,
                  )
                }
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
            text = "متغیرهای زیر را تکمیل کنید (یا خالی بگذارید تا بعداً در پیام ویرایش کنید):",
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
            onInsertPrompt(built)
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = primary),
        ) {
          Text("درج در پیام", color = ZirakBgDeep, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            templateForVariables = null
            onInsertPrompt(selectedTemplate.templateText)
            onDismiss()
          }
        ) {
          Text("درج خام")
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
      title = { Text("ساخت الگوی پرامپت شخصی", style = MaterialTheme.typography.titleMedium) },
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
            modifier = Modifier.fillMaxWidth().testTag("custom_prompt_title_input"),
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(
                PromptCategory.WRITING,
                PromptCategory.CODING,
                PromptCategory.TRANSLATION,
                PromptCategory.SUMMARY,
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
            label = { Text("متن الگو (برای متغیر از {موضوع} استفاده کنید)") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth().testTag("custom_prompt_body_input"),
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
