package com.example.ui.screens

import android.net.Uri
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ConversationSessionSummary
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.MemoryFactEntity
import com.example.model.ImageAspectRatio
import com.example.model.ImageStylePreset
import com.example.security.EncryptedBackupManager
import com.example.ui.components.ConversationSessionSummaryCard
import com.example.ui.components.GeneratedImageFullPreviewDialog
import com.example.ui.components.ImageMetaChip
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.viewmodel.HistoryUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
  uiState: HistoryUiState,
  bottomBarPadding: Dp,
  onBackClick: () -> Unit,
  onOpenImageGenerator: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onOpenConversation: (Long) -> Unit,
  onTogglePinConversation: (Long, Boolean) -> Unit = { _, _ -> },
  onRenameConversation: (Long, String) -> Unit = { _, _ -> },
  onDeleteConversation: (Long) -> Unit,
  onToggleSmartMemory: (Boolean) -> Unit,
  onAddMemoryFact: (String, String) -> Unit,
  onUpdateMemoryFact: (MemoryFactEntity) -> Unit,
  onDeleteMemoryFact: (Long) -> Unit,
  onSaveImageToGallery: (GeneratedImageEntity) -> Unit,
  onCompleteLegacySafSave: (Uri?) -> Unit,
  onShareImage: (GeneratedImageEntity) -> Unit,
  onDeleteImage: (GeneratedImageEntity) -> Unit,
  onClearImageStatus: () -> Unit,
  onExportEncryptedBackup: (Uri, String) -> Unit,
  onImportEncryptedBackup: (Uri, String, Boolean) -> Unit,
  onClearBackupStatus: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
  var showMemoryDialog by remember { mutableStateOf(false) }
  var editingFact by remember { mutableStateOf<MemoryFactEntity?>(null) }
  var renamingConversation by remember { mutableStateOf<ConversationSessionSummary?>(null) }
  var previewImage by remember { mutableStateOf<GeneratedImageEntity?>(null) }
  var showExportBackupDialog by remember { mutableStateOf(false) }
  var pendingExportPassphrase by rememberSaveable { mutableStateOf<String?>(null) }
  var pendingImportUriString by rememberSaveable { mutableStateOf<String?>(null) }
  val pendingImportUri = pendingImportUriString?.let { runCatching { it.toUri() }.getOrNull() }

  val primary = MaterialTheme.colorScheme.primary
  val clipboardManager = LocalClipboardManager.current

  val safLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
      onCompleteLegacySafSave(uri)
    }

  val backupExportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
      uri ->
      val pass = pendingExportPassphrase
      pendingExportPassphrase = null
      if (uri != null && !pass.isNullOrBlank()) {
        onExportEncryptedBackup(uri, pass)
      }
    }

  val backupImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        pendingImportUriString = uri.toString()
      }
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
          Text(
            text = stringResource(R.string.section_history_title),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("history_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          IconButton(
            onClick = { showExportBackupDialog = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("history_backup_button"),
          ) {
            Icon(
              Icons.Rounded.EnhancedEncryption,
              contentDescription = "پشتیبان‌گیری رمزنگاری‌شده",
              tint = NeonGreen,
            )
          }
          if (selectedTabIndex == 1) {
            IconButton(
              onClick = {
                editingFact = null
                showMemoryDialog = true
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("add_memory_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = "افزودن به حافظه", tint = primary)
            }
          } else if (selectedTabIndex == 2) {
            IconButton(
              onClick = onOpenImageGenerator,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("open_image_gen_from_history"),
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = "ساخت تصویر جدید", tint = primary)
            }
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
      Column(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()) {
        TabRow(
          selectedTabIndex = selectedTabIndex,
          containerColor = Color.Transparent,
          contentColor = primary,
        ) {
          Tab(
            selected = selectedTabIndex == 0,
            onClick = { selectedTabIndex = 0 },
            text = { Text("گفت‌وگو (${uiState.conversations.size})", maxLines = 1) },
            modifier = Modifier.testTag("history_tab_conversations"),
          )
          Tab(
            selected = selectedTabIndex == 1,
            onClick = { selectedTabIndex = 1 },
            text = { Text("حافظه (${uiState.memoryFacts.size})", maxLines = 1) },
            modifier = Modifier.testTag("history_tab_memory"),
          )
          Tab(
            selected = selectedTabIndex == 2,
            onClick = { selectedTabIndex = 2 },
            text = { Text("تصاویر (${uiState.generatedImages.size})", maxLines = 1) },
            modifier = Modifier.testTag("history_tab_images"),
          )
        }

        if (uiState.backupStatusMessage != null) {
          val bannerColor = if (uiState.backupStatusIsError) NeonError else NeonGreen
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("history_backup_status_banner"),
            shape = RoundedCornerShape(14.dp),
            color = bannerColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.50f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = uiState.backupStatusMessage,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = onClearBackupStatus,
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Rounded.Close, contentDescription = "بستن پیام پشتیبان")
              }
            }
          }
        }

        if (selectedTabIndex == 0 || selectedTabIndex == 1) {
          EncryptedBackupCompactCard(
            isProcessing = uiState.isBackupProcessing,
            accentColor = primary,
            onExportClick = { showExportBackupDialog = true },
            onRestoreClick = { backupImportLauncher.launch(arrayOf("*/*")) },
          )
        }

        when (selectedTabIndex) {
          0 ->
            ConversationsTab(
              conversations = uiState.filteredConversations,
              searchQuery = uiState.searchQuery,
              bottomBarPadding = bottomBarPadding,
              accentColor = primary,
              onSearchQueryChange = onSearchQueryChange,
              onOpenConversation = onOpenConversation,
              onTogglePinConversation = onTogglePinConversation,
              onRenameConversation = { renamingConversation = it },
              onDeleteConversation = onDeleteConversation,
            )
          1 ->
            SmartMemoryTab(
              smartMemoryEnabled = uiState.smartMemoryEnabled,
              facts = uiState.memoryFacts,
              bottomBarPadding = bottomBarPadding,
              accentColor = primary,
              onToggleSmartMemory = onToggleSmartMemory,
              onAddNewClick = {
                editingFact = null
                showMemoryDialog = true
              },
              onEditFact = {
                editingFact = it
                showMemoryDialog = true
              },
              onToggleFactEnabled = { fact, enabled ->
                onUpdateMemoryFact(fact.copy(isEnabled = enabled))
              },
              onDeleteFact = onDeleteMemoryFact,
            )
          else ->
            GeneratedImagesArchiveTab(
              images = uiState.filteredGeneratedImages,
              searchQuery = uiState.searchQuery,
              statusMessage = uiState.imageStatusMessage,
              bottomBarPadding = bottomBarPadding,
              accentColor = primary,
              onSearchQueryChange = onSearchQueryChange,
              onOpenImageGenerator = onOpenImageGenerator,
              onPreviewImage = { previewImage = it },
              onSaveToGallery = onSaveImageToGallery,
              onShareImage = onShareImage,
              onDeleteImage = onDeleteImage,
              onClearStatus = onClearImageStatus,
            )
        }
      }
    }
  }

  previewImage?.let { selectedImg ->
    GeneratedImageFullPreviewDialog(
      image = selectedImg,
      accentColor = primary,
      onDismiss = { previewImage = null },
      onSaveToGallery = { onSaveImageToGallery(selectedImg) },
      onShare = { onShareImage(selectedImg) },
      onCopyPrompt = {
        clipboardManager.setText(
          AnnotatedString(selectedImg.enhancedPrompt.ifBlank { selectedImg.originalPrompt })
        )
      },
      onDelete = {
        previewImage = null
        onDeleteImage(selectedImg)
      },
    )
  }

  if (showMemoryDialog) {
    MemoryFactEditorDialog(
      existing = editingFact,
      onDismiss = { showMemoryDialog = false },
      onSave = { content, category ->
        val existing = editingFact
        if (existing == null) {
          onAddMemoryFact(content, category)
        } else {
          onUpdateMemoryFact(existing.copy(content = content, category = category))
        }
        showMemoryDialog = false
      },
    )
  }

  if (showExportBackupDialog) {
    ExportBackupPassphraseDialog(
      onDismiss = { showExportBackupDialog = false },
      onConfirmPassphrase = { passphrase ->
        showExportBackupDialog = false
        pendingExportPassphrase = passphrase
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        backupExportLauncher.launch("zirak_backup_$dateStamp.zirakbak")
      },
    )
  }

  pendingImportUri?.let { importUri ->
    ImportBackupPassphraseDialog(
      onDismiss = { pendingImportUriString = null },
      onConfirmRestore = { passphrase, replaceExisting ->
        pendingImportUriString = null
        onImportEncryptedBackup(importUri, passphrase, replaceExisting)
      },
    )
  }

  renamingConversation?.let { target ->
    RenameConversationDialog(
      currentTitle = target.title,
      onDismiss = { renamingConversation = null },
      onConfirmRename = { newTitle ->
        onRenameConversation(target.id, newTitle)
        renamingConversation = null
      },
    )
  }
}

@Composable
private fun EncryptedBackupCompactCard(
  isProcessing: Boolean,
  accentColor: Color,
  onExportClick: () -> Unit,
  onRestoreClick: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    shape = RoundedCornerShape(16.dp),
    color = ZirakSurface.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Icon(Icons.Rounded.EnhancedEncryption, contentDescription = null, tint = NeonGreen)
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text("پشتیبان‌گیری رمزنگاری‌شده (AES-256)", style = MaterialTheme.typography.labelLarge)
            Text(
              text = "گفت‌وگوها و حافظه هوشمند با رمز دلخواه (بدون کلیدهای API)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        if (isProcessing) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accentColor)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onExportClick,
          enabled = !isProcessing,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("backup_export_button"),
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ZirakBgDeep),
        ) {
          Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("خروجی رمزنگاری", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
          onClick = onRestoreClick,
          enabled = !isProcessing,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("backup_restore_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("بازیابی فایل")
        }
      }
    }
  }
}

@Composable
private fun ExportBackupPassphraseDialog(
  onDismiss: () -> Unit,
  onConfirmPassphrase: (String) -> Unit,
) {
  var passphrase by remember { mutableStateOf("") }
  var confirmPassphrase by remember { mutableStateOf("") }
  val validationErr = EncryptedBackupManager.validatePassphrase(passphrase)
  val mismatch = passphrase.isNotEmpty() && confirmPassphrase.isNotEmpty() && passphrase != confirmPassphrase
  val canProceed = validationErr == null && passphrase == confirmPassphrase

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurface,
    title = { Text("رمزگذاری فایل پشتیبان", style = MaterialTheme.typography.titleMedium) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text =
            "فایل .zirakbak با رمز عبور شما رمزنگاری می‌شود تا روی هر گوشی قابل بازیابی باشد. کلیدهای API برای امنیت داخل پشتیبان قرار نمی‌گیرند.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = passphrase,
          onValueChange = { passphrase = it },
          label = { Text("رمز پشتیبان (حداقل ۶ کاراکتر)") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("backup_export_passphrase"),
        )
        OutlinedTextField(
          value = confirmPassphrase,
          onValueChange = { confirmPassphrase = it },
          label = { Text("تکرار رمز پشتیبان") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          isError = mismatch,
          modifier = Modifier.fillMaxWidth().testTag("backup_export_confirm"),
        )
        if (mismatch) {
          Text("رمز عبور و تکرار آن یکسان نیستند.", color = NeonError, style = MaterialTheme.typography.labelSmall)
        } else if (passphrase.isNotEmpty() && validationErr != null) {
          Text(validationErr, color = NeonError, style = MaterialTheme.typography.labelSmall)
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirmPassphrase(passphrase.trim()) },
        enabled = canProceed,
        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ZirakBgDeep),
      ) {
        Text("انتخاب محل ذخیره", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
  )
}

@Composable
private fun ImportBackupPassphraseDialog(
  onDismiss: () -> Unit,
  onConfirmRestore: (passphrase: String, replaceExisting: Boolean) -> Unit,
) {
  var passphrase by remember { mutableStateOf("") }
  var replaceExisting by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurface,
    title = { Text("بازیابی پشتیبان رمزنگاری‌شده", style = MaterialTheme.typography.titleMedium) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = passphrase,
          onValueChange = { passphrase = it },
          label = { Text("رمز فایل پشتیبان") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("backup_import_passphrase"),
        )

        Text("نحوه بازیابی:", style = MaterialTheme.typography.labelLarge)
        Row(
          modifier = Modifier.fillMaxWidth().clickable { replaceExisting = false },
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RadioButton(selected = !replaceExisting, onClick = { replaceExisting = false })
          Column {
            Text("ادغام با تاریخچه فعلی (پیشنهادی)", style = MaterialTheme.typography.bodyMedium)
            Text(
              "گفت‌وگوها و حافظه‌های جدید بدون حذف موارد فعلی اضافه می‌شوند",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().clickable { replaceExisting = true },
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RadioButton(selected = replaceExisting, onClick = { replaceExisting = true })
          Column {
            Text("جایگزینی کامل تاریخچه و حافظه", style = MaterialTheme.typography.bodyMedium, color = NeonError)
            Text(
              "تاریخچه و حافظه فعلی پاک شده و با نسخه پشتیبان جایگزین می‌شوند",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirmRestore(passphrase.trim(), replaceExisting) },
        enabled = passphrase.isNotBlank(),
      ) {
        Text("شروع بازیابی", color = ZirakBgDeep, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
  )
}

@Composable
private fun GeneratedImagesArchiveTab(
  images: List<GeneratedImageEntity>,
  searchQuery: String,
  statusMessage: String?,
  bottomBarPadding: Dp,
  accentColor: Color,
  onSearchQueryChange: (String) -> Unit,
  onOpenImageGenerator: () -> Unit,
  onPreviewImage: (GeneratedImageEntity) -> Unit,
  onSaveToGallery: (GeneratedImageEntity) -> Unit,
  onShareImage: (GeneratedImageEntity) -> Unit,
  onDeleteImage: (GeneratedImageEntity) -> Unit,
  onClearStatus: () -> Unit,
) {
  val dateFormatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text("جست‌وجو در آرشیو تصاویر ساخته‌شده...") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("history_images_search_input"),
      )
    }

    if (!statusMessage.isNullOrBlank()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = accentColor.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = statusMessage,
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = onClearStatus,
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = "بستن")
            }
          }
        }
      }
    }

    if (images.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = ZirakSurface.copy(alpha = 0.88f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Rounded.Image,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(40.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("آرشیو تصاویر خالی است", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                "تصاویری که در بخش تصویرساز خلق می‌کنید به‌صورت محلی روی گوشی اینجا آرشیو می‌شوند.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
              onClick = onOpenImageGenerator,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ZirakBgDeep)
              Spacer(modifier = Modifier.width(6.dp))
              Text("رفتن به تصویرساز", color = ZirakBgDeep)
            }
          }
        }
      }
    } else {
      items(images, key = { it.id }) { img ->
        val style = ImageStylePreset.fromId(img.styleId)
        val ratio = ImageAspectRatio.fromLabel(img.aspectRatioId)

        Surface(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .clickable { onPreviewImage(img) }
              .testTag("history_image_item_${img.id}"),
          shape = RoundedCornerShape(18.dp),
          color = ZirakSurface.copy(alpha = 0.90f),
          border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AsyncImage(
              model = File(img.localFilePath),
              contentDescription = img.originalPrompt,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(82.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(ZirakBgDeep),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = img.originalPrompt.ifBlank { "تصویر ساخته‌شده" },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ImageMetaChip(text = style.labelFa, color = accentColor)
                ImageMetaChip(text = ratio.ratioLabel, color = accentColor)
                ImageMetaChip(
                  text = if (img.isFreeTierModel) "رایگان" else "پولی",
                  color = if (img.isFreeTierModel) NeonGreen else NeonAmber,
                )
              }
              Text(
                text = "${img.modelUsed} • ${dateFormatter.format(Date(img.createdAt))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              IconButton(
                onClick = { onSaveToGallery(img) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Rounded.Download, contentDescription = "ذخیره در گالری", tint = accentColor)
              }
              IconButton(
                onClick = { onShareImage(img) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Rounded.Share, contentDescription = "اشتراک", tint = accentColor)
              }
              IconButton(
                onClick = { onDeleteImage(img) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = NeonError)
              }
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(bottomBarPadding + 32.dp)) }
  }
}

@Composable
private fun RenameConversationDialog(
  currentTitle: String,
  onDismiss: () -> Unit,
  onConfirmRename: (String) -> Unit,
) {
  var title by remember(currentTitle) { mutableStateOf(currentTitle) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurface,
    title = { Text("تغییر نام گفت‌وگو", style = MaterialTheme.typography.titleMedium) },
    text = {
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("عنوان جدید") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("rename_conversation_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirmRename(title) },
        enabled = title.trim().isNotEmpty(),
      ) {
        Text("ذخیره", color = ZirakBgDeep, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
  )
}

@Composable
private fun ConversationsTab(
  conversations: List<ConversationSessionSummary>,
  searchQuery: String,
  bottomBarPadding: Dp,
  accentColor: Color,
  onSearchQueryChange: (String) -> Unit,
  onOpenConversation: (Long) -> Unit,
  onTogglePinConversation: (Long, Boolean) -> Unit,
  onRenameConversation: (ConversationSessionSummary) -> Unit,
  onDeleteConversation: (Long) -> Unit,
) {
  val dateFormatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val showScrollToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 2 } }

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("history_conversations_list"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text("جست‌وجو در عنوان، مدل و متن پیام‌های گذشته...") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = "پاک کردن جست‌وجو")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
        )
      }

      if (conversations.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Rounded.ChatBubbleOutline,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(40.dp),
              )
              Spacer(modifier = Modifier.height(10.dp))
              Text(
                text =
                  if (searchQuery.isBlank()) "هنوز گفت‌وگویی ذخیره نشده است"
                  else "گفت‌وگویی با این عبارت پیدا نشد",
                style = MaterialTheme.typography.titleMedium,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text =
                  "تمام جلسات گفت‌وگو به‌صورت خودکار در پایگاه داده محلی Room ذخیره می‌شوند و هر زمان قابل مرور و ادامه هستند.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(conversations, key = { it.id }) { conv ->
          ConversationSessionSummaryCard(
            session = conv,
            accentColor = accentColor,
            formattedDate = dateFormatter.format(Date(conv.updatedAt)),
            onClick = { onOpenConversation(conv.id) },
            onTogglePin = { onTogglePinConversation(conv.id, conv.isPinned) },
            onRename = { onRenameConversation(conv) },
            onDelete = { onDeleteConversation(conv.id) },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(bottomBarPadding + 32.dp)) }
    }

    if (showScrollToTop) {
      Surface(
        onClick = { scope.launch { listState.animateScrollToItem(0) } },
        shape = RoundedCornerShape(50),
        color = ZirakSurface.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
        tonalElevation = 6.dp,
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(end = 20.dp, bottom = bottomBarPadding + 22.dp)
            .testTag("history_scroll_to_top"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            Icons.Rounded.KeyboardArrowUp,
            contentDescription = "بازگشت به بالا",
            tint = accentColor,
            modifier = Modifier.size(18.dp),
          )
          Text("بالا", style = MaterialTheme.typography.labelMedium, color = accentColor)
        }
      }
    }
  }
}

@Composable
private fun SmartMemoryTab(
  smartMemoryEnabled: Boolean,
  facts: List<MemoryFactEntity>,
  bottomBarPadding: Dp,
  accentColor: Color,
  onToggleSmartMemory: (Boolean) -> Unit,
  onAddNewClick: () -> Unit,
  onEditFact: (MemoryFactEntity) -> Unit,
  onToggleFactEnabled: (MemoryFactEntity, Boolean) -> Unit,
  onDeleteFact: (Long) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ZirakSurface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.35f)),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Icon(Icons.Rounded.Psychology, contentDescription = null, tint = NeonPurple)
              Spacer(modifier = Modifier.width(8.dp))
              Column {
                Text("حافظه هوشمند با اجازه کاربر", style = MaterialTheme.typography.titleMedium)
                Text(
                  "ترجیحات تاییدشده شما فقط روی گوشی ذخیره می‌شوند.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Switch(
              checked = smartMemoryEnabled,
              onCheckedChange = onToggleSmartMemory,
              modifier = Modifier.testTag("smart_memory_master_switch"),
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          Button(
            onClick = onAddNewClick,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("افزودن ترجیح یا یادداشت به حافظه")
          }
        }
      }
    }

    if (facts.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = ZirakSurface.copy(alpha = 0.85f),
        ) {
          Text(
            text =
              "حافظه هوشمند خالی است. می‌توانید ترجیحاتی مثل سبک پاسخ‌گویی یا تخصص خود را اینجا ثبت کنید تا دستیار همیشه رعایت کند.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(facts, key = { it.id }) { fact ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = ZirakSurface.copy(alpha = 0.90f),
          border =
            BorderStroke(
              1.dp,
              if (fact.isEnabled) accentColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline,
            ),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.clip(RoundedCornerShape(8.dp))
                    .background(NeonPurple.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
              ) {
                Text(fact.category, style = MaterialTheme.typography.labelSmall, color = NeonPurple)
              }
              Switch(
                checked = fact.isEnabled,
                onCheckedChange = { onToggleFactEnabled(fact, it) },
              )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = fact.content,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.End,
            ) {
              IconButton(
                onClick = { onEditFact(fact) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Rounded.Edit, contentDescription = "ویرایش حافظه", tint = accentColor)
              }
              IconButton(
                onClick = { onDeleteFact(fact.id) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Rounded.Delete, contentDescription = "حذف حافظه", tint = NeonError)
              }
            }
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(bottomBarPadding + 32.dp)) }
  }
}

@Composable
private fun MemoryFactEditorDialog(
  existing: MemoryFactEntity?,
  onDismiss: () -> Unit,
  onSave: (content: String, category: String) -> Unit,
) {
  var content by remember { mutableStateOf(existing?.content.orEmpty()) }
  var category by remember { mutableStateOf(existing?.category ?: "ترجیح کاربر") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurface,
    title = { Text(if (existing == null) "افزودن به حافظه هوشمند" else "ویرایش حافظه") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = category,
          onValueChange = { category = it },
          label = { Text("دسته‌بندی") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          label = { Text("متن ترجیح یا نکته (مثلاً: پاسخ‌ها را کوتاه بنویس)") },
          minLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("memory_fact_content_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { if (content.isNotBlank()) onSave(content.trim(), category.trim().ifBlank { "ترجیح کاربر" }) },
        enabled = content.isNotBlank(),
      ) {
        Text("ذخیره", color = ZirakBgDeep)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } },
  )
}
