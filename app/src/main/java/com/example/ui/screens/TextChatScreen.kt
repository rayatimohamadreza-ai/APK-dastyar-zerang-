package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.files.ImageStorageManager
import com.example.model.AiEngineMode
import com.example.model.AiModelInfo
import com.example.model.ApiProfileUi
import com.example.model.BuiltInGeminiCatalog
import com.example.model.ChatGroundingPayload
import com.example.model.KeylessPublicCatalog
import com.example.model.PersianResponseSpeedMode
import com.example.model.PromptCategory
import com.example.model.TtsPlaybackStatus
import com.example.model.WebGroundingSource
import com.example.ui.components.PastConversationsSheet
import com.example.ui.components.PromptLibrarySheet
import com.example.ui.components.StageStatusPill
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import com.example.ui.viewmodel.TextChatUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextChatScreen(
  uiState: TextChatUiState,
  bottomBarPadding: Dp,
  initialPrompt: String? = null,
  onBackClick: () -> Unit,
  onOpenApiSettings: () -> Unit,
  onNewChat: () -> Unit,
  onSendMessage: (String) -> Unit,
  onStopGenerating: () -> Unit,
  onAttachImageUri: (Uri?) -> Unit,
  onAttachDocumentUri: (Uri?, String?) -> Unit,
  onClearAttachment: () -> Unit,
  onOpenMessageAttachment: (ChatMessageEntity) -> Unit,
  onShareMessage: (ChatMessageEntity) -> Unit,
  onShareConversation: () -> Unit,
  onSelectBuiltInGemini: (String) -> Unit = {},
  onToggleWebSearch: () -> Unit = {},
  onSelectSpeedMode: (PersianResponseSpeedMode) -> Unit = {},
  onSelectKeylessModel: (String) -> Unit = {},
  onSelectProfile: (Long) -> Unit,
  onSelectModel: (Long, String) -> Unit,
  onApproveMemory: () -> Unit,
  onDismissMemory: () -> Unit,
  onSaveMessageToMemory: (String) -> Unit,
  onSaveCustomPromptTemplate: (title: String, category: PromptCategory, templateText: String) -> Unit,
  onDeleteCustomPromptTemplate: (String) -> Unit,
  onSelectConversation: (Long) -> Unit = {},
  onTogglePinConversation: (Long, Boolean) -> Unit = { _, _ -> },
  onDeleteConversation: (Long) -> Unit = {},
  onOpenFullHistory: () -> Unit = {},
  onClearTransientStatus: () -> Unit,
  onSpeakMessage: (ChatMessageEntity) -> Unit = {},
  onPauseSpeaking: () -> Unit = {},
  onResumeSpeaking: () -> Unit = {},
  onStopSpeaking: () -> Unit = {},
  onToggleAutoSpeak: () -> Unit = {},
  onOpenVoiceSettings: () -> Unit = {},
  onClearTtsFeedback: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val listState = rememberLazyListState()
  val showScrollToBottom by remember {
    derivedStateOf { listState.canScrollForward && uiState.messages.isNotEmpty() }
  }

  var draftText by rememberSaveable { mutableStateOf(initialPrompt.orEmpty()) }
  var lastAppliedInitialPrompt by rememberSaveable { mutableStateOf(initialPrompt.orEmpty()) }
  var showModelSwitcher by remember { mutableStateOf(false) }
  var showPromptLibrary by remember { mutableStateOf(false) }
  var showPastSessions by remember { mutableStateOf(false) }

  LaunchedEffect(initialPrompt) {
    if (!initialPrompt.isNullOrBlank() && initialPrompt != lastAppliedInitialPrompt) {
      draftText = initialPrompt
      lastAppliedInitialPrompt = initialPrompt
    }
  }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onAttachImageUri(uri)
      }
    }

  val documentPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val detectedMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        onAttachDocumentUri(uri, detectedMime)
      }
    }

  LaunchedEffect(uiState.messages.size, uiState.streamingReplyText.isNotEmpty()) {
    if (uiState.messages.isNotEmpty()) {
      listState.animateScrollToItem(uiState.messages.lastIndex)
    }
  }

  LaunchedEffect(uiState.transientStatus) {
    val msg = uiState.transientStatus
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      onClearTransientStatus()
    }
  }

  LaunchedEffect(uiState.ttsUnavailableFeedback) {
    val err = uiState.ttsUnavailableFeedback
    if (err != null) {
      snackbarHostState.showSnackbar(err)
      onClearTtsFeedback()
    }
  }

  val primary = MaterialTheme.colorScheme.primary

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    contentWindowInsets =
      WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    topBar = {
      TopAppBar(
        title = {
          val activeEngine =
            if (uiState.settings.aiEngineMode == AiEngineMode.CUSTOM_PROFILE && uiState.activeProfile == null) {
              AiEngineMode.BUILT_IN_GEMINI
            } else {
              uiState.settings.aiEngineMode
            }
          Column(
            modifier =
              Modifier.clip(RoundedCornerShape(10.dp))
                .clickable { showModelSwitcher = true }
                .padding(vertical = 2.dp, horizontal = 4.dp)
          ) {
            Text(
              text = stringResource(R.string.section_text_chat_title),
              style = MaterialTheme.typography.titleMedium,
            )
            val modelLabel =
              when (activeEngine) {
                AiEngineMode.BUILT_IN_GEMINI -> {
                  val effectiveModelId =
                    if (uiState.settings.responseSpeedMode == PersianResponseSpeedMode.FAST) {
                      BuiltInGeminiCatalog.LITE_TEXT_MODEL
                    } else {
                      uiState.settings.builtInGeminiModelId
                    }
                  val webStateLabel =
                    if (uiState.settings.builtInWebSearchEnabled) "جستجوی گوگل فعال"
                    else "بدون جستجوی وب"
                  "Gemini داخلی • $effectiveModelId • $webStateLabel"
                }
                AiEngineMode.KEYLESS_PUBLIC ->
                  "${KeylessPublicCatalog.findChatModel(uiState.settings.keylessChatModelId).displayName} • رایگان"
                AiEngineMode.CUSTOM_PROFILE -> {
                  val p = uiState.activeProfile!!
                  "${p.providerType.displayName} • ${p.selectedModelId.ifBlank { "انتخاب مدل" }}"
                }
              }
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = modelLabel,
                style = MaterialTheme.typography.labelSmall,
                color = primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = "تغییر مدل فعال",
                tint = primary,
                modifier = Modifier.size(14.dp),
              )
            }
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("text_chat_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          if (uiState.messages.isNotEmpty()) {
            IconButton(
              onClick = onShareConversation,
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("share_conversation_button"),
            ) {
              Icon(
                Icons.Rounded.Share,
                contentDescription = "اشتراک‌گذاری کامل گفت‌وگو",
                tint = primary,
              )
            }
          }
          IconButton(
            onClick = { showPastSessions = true },
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("chat_past_sessions_button"),
          ) {
            Icon(
              Icons.Rounded.History,
              contentDescription = "گفت‌وگوهای قبلی",
              tint = primary,
            )
          }
          IconButton(
            onClick = { showPromptLibrary = true },
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("open_prompt_library_button"),
          ) {
            Icon(
              Icons.Rounded.AutoStories,
              contentDescription = "کتابخانه پرامپت‌های فارسی",
              tint = NeonPurple,
            )
          }
          IconButton(
            onClick = onNewChat,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("new_chat_button"),
          ) {
            Icon(Icons.Rounded.AddComment, contentDescription = "گفت‌وگوی جدید", tint = primary)
          }
          IconButton(
            onClick = onToggleAutoSpeak,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("text_chat_auto_speak_toggle"),
          ) {
            Icon(
              imageVector =
                if (uiState.settings.autoSpeakTextChat) Icons.AutoMirrored.Rounded.VolumeUp
                else Icons.AutoMirrored.Rounded.VolumeOff,
              contentDescription =
                if (uiState.settings.autoSpeakTextChat) stringResource(R.string.text_chat_auto_speak_on)
                else stringResource(R.string.text_chat_auto_speak_off),
              tint =
                if (uiState.settings.autoSpeakTextChat) NeonGreen
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(
            onClick = onOpenApiSettings,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("chat_api_settings_button"),
          ) {
            Icon(Icons.Rounded.Tune, contentDescription = "تنظیمات API و مدل‌ها")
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
      modifier = Modifier.fillMaxSize().padding(innerPadding).imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 640.dp)
            .fillMaxSize()
            .padding(bottom = bottomBarPadding + 16.dp)
      ) {
        val activeEngine =
          if (uiState.settings.aiEngineMode == AiEngineMode.CUSTOM_PROFILE && uiState.activeProfile == null) {
            AiEngineMode.BUILT_IN_GEMINI
          } else {
            uiState.settings.aiEngineMode
          }

        OnlineSearchAndSpeedControlBar(
          activeEngine = activeEngine,
          webSearchEnabled = uiState.settings.builtInWebSearchEnabled,
          speedMode = uiState.settings.responseSpeedMode,
          accentColor = primary,
          onToggleWebSearch = onToggleWebSearch,
          onSelectSpeedMode = onSelectSpeedMode,
          onSwitchToBuiltInGemini = {
            onSelectBuiltInGemini(uiState.settings.builtInGeminiModelId)
          },
        )

        if (uiState.fallbackNotice != null) {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
            color = NeonPurple.copy(alpha = 0.14f),
            border = BorderStroke(0.8.dp, NeonPurple.copy(alpha = 0.45f)),
          ) {
            Text(
              text = uiState.fallbackNotice,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }

        AnimatedVisibility(visible = uiState.pendingMemorySuggestion != null) {
          val candidate = uiState.pendingMemorySuggestion.orEmpty()
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("memory_suggestion_banner"),
            shape = RoundedCornerShape(16.dp),
            color = ZirakSurfaceElevated,
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.5f)),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Psychology, contentDescription = null, tint = NeonPurple)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "ذخیره در حافظه هوشمند؟",
                  style = MaterialTheme.typography.labelLarge,
                  color = NeonPurple,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = candidate,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                TextButton(onClick = onDismissMemory) { Text("نادیده بگیر") }
                TextButton(onClick = onApproveMemory) { Text("ذخیره کن") }
              }
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
              state = listState,
              modifier = Modifier.fillMaxSize().testTag("chat_messages_list"),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (uiState.messages.isEmpty()) {
                item {
                  Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = ZirakSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.25f)),
                  ) {
                    Column(
                      modifier = Modifier.padding(18.dp),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Text("سلام! چطور کمکتان کنم؟", style = MaterialTheme.typography.titleMedium)
                      Text(
                        text =
                          "سوال بپرسید، فایل یا عکس بفرستید یا با جستجوی آنلاین گوگل پاسخ لحظه‌ای و دقیق فارسی بگیرید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      QuickOnlineSearchStarters(
                        accentColor = primary,
                        onSelectPrompt = onSendMessage,
                      )
                      OutlinedButton(
                        onClick = { showPromptLibrary = true },
                        modifier =
                          Modifier.fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("empty_state_prompt_library_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.55f)),
                      ) {
                        Icon(
                          Icons.Rounded.AutoStories,
                          contentDescription = null,
                          tint = NeonPurple,
                          modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("کتابخانه پرامپت‌ها", color = NeonPurple)
                      }
                      if (uiState.pastSessions.isNotEmpty()) {
                        OutlinedButton(
                          onClick = { showPastSessions = true },
                          modifier =
                            Modifier.fillMaxWidth()
                              .minimumInteractiveComponentSize()
                              .testTag("empty_state_past_sessions_button"),
                          shape = RoundedCornerShape(14.dp),
                          border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
                        ) {
                          Icon(
                            Icons.Rounded.History,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(18.dp),
                          )
                          Spacer(modifier = Modifier.width(8.dp))
                          Text(
                            "مرور گفت‌وگوهای قبلی (${uiState.pastSessions.size})",
                            color = primary,
                          )
                        }
                      }
                    }
                  }
                }
              } else {
                items(uiState.messages, key = { it.id }) { msg ->
                  val isThisMsgSpeaking =
                    uiState.activeSpeakingMessageId == msg.id &&
                      uiState.ttsPlaybackStatus == TtsPlaybackStatus.SPEAKING
                  val isThisMsgLoading =
                    uiState.activeSpeakingMessageId == msg.id &&
                      uiState.ttsPlaybackStatus == TtsPlaybackStatus.LOADING
                  ChatMessageBubble(
                    message = msg,
                    accentColor = primary,
                    isSpeaking = isThisMsgSpeaking,
                    isLoadingSpeech = isThisMsgLoading,
                    onCopy = {
                      clipboard.setText(AnnotatedString(msg.content))
                      scope.launch { snackbarHostState.showSnackbar("متن کپی شد.") }
                    },
                    onShare = { onShareMessage(msg) },
                    onOpenAttachment = { onOpenMessageAttachment(msg) },
                    onSaveMemory = { onSaveMessageToMemory(msg.content) },
                    onSpeak = { onSpeakMessage(msg) },
                  )
                }
              }

              if (uiState.isGenerating && uiState.streamingReplyText.isNotBlank()) {
                item(key = "streaming_assistant_bubble") {
                  ChatMessageBubble(
                    message =
                      ChatMessageEntity(
                        id = -1L,
                        conversationId = uiState.conversationId ?: 0L,
                        role = "ASSISTANT",
                        content = uiState.streamingReplyText,
                        modelUsed = uiState.streamingModelLabel,
                        isError = false,
                        groundingJson = uiState.streamingGroundingJson,
                        timestamp = 0L,
                      ),
                    accentColor = primary,
                    isSpeaking = false,
                    isLoadingSpeech = false,
                    onCopy = {
                      clipboard.setText(AnnotatedString(uiState.streamingReplyText))
                      scope.launch { snackbarHostState.showSnackbar("متن کپی شد.") }
                    },
                    onShare = {},
                    onOpenAttachment = {},
                    onSaveMemory = {},
                    onSpeak = {},
                  )
                }
              }

              if (uiState.isGenerating) {
                item {
                  val progressLabel =
                    if (activeEngine == AiEngineMode.BUILT_IN_GEMINI &&
                      uiState.settings.builtInWebSearchEnabled &&
                      uiState.streamingReplyText.isBlank()
                    ) {
                      "در حال جستجوی آنلاین گوگل و آماده‌سازی پاسخ دقیق..."
                    } else {
                      "در حال دریافت پاسخ سریع و دقیق..."
                    }
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      modifier = Modifier.weight(1f),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = primary,
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }

                    TextButton(
                      onClick = onStopGenerating,
                      modifier = Modifier.testTag("stop_generation_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.StopCircle,
                        contentDescription = "توقف پاسخ",
                        tint = NeonError,
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("توقف پاسخ", color = NeonError)
                    }
                  }
                }
              }
            }

            androidx.compose.animation.AnimatedVisibility(
              visible = showScrollToBottom,
              modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            ) {
              Surface(
                onClick = {
                  scope.launch {
                    if (uiState.messages.isNotEmpty()) {
                      listState.animateScrollToItem(uiState.messages.lastIndex)
                    }
                  }
                },
                shape = CircleShape,
                color = ZirakSurfaceElevated.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.6f)),
                tonalElevation = 6.dp,
                modifier = Modifier.size(48.dp).testTag("chat_scroll_to_bottom_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "رفتن به آخرین پیام",
                    tint = primary,
                  )
                }
              }
            }
          }

          // Active TTS Service Playback Bar
          AnimatedVisibility(visible = uiState.ttsPlaybackStatus != TtsPlaybackStatus.IDLE) {
            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 4.dp)
                  .testTag("text_chat_tts_playback_bar"),
              shape = RoundedCornerShape(14.dp),
              color = ZirakSurfaceElevated,
              border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (uiState.ttsPlaybackStatus == TtsPlaybackStatus.LOADING) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = NeonGreen,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = NeonGreen,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                  modifier =
                    Modifier.weight(1f)
                      .clip(RoundedCornerShape(8.dp))
                      .clickable(onClick = onOpenVoiceSettings)
                      .padding(vertical = 2.dp, horizontal = 4.dp)
                ) {
                  Text(
                    text =
                      when (uiState.ttsPlaybackStatus) {
                        TtsPlaybackStatus.LOADING -> "آماده‌سازی گوینده ${uiState.activeVoiceSpeakerName}..."
                        TtsPlaybackStatus.SPEAKING -> "در حال خواندن (${uiState.activeVoiceSpeakerName})"
                        TtsPlaybackStatus.PAUSED -> "پخش صدا مکث شد (${uiState.activeVoiceSpeakerName})"
                        TtsPlaybackStatus.IDLE -> ""
                      },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (uiState.activeTtsSourceLabel.isNotBlank()) {
                    Text(
                      text = "${uiState.activeTtsSourceLabel} • تنظیمات گوینده",
                      style = MaterialTheme.typography.labelSmall,
                      color = NeonGreen,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                if (uiState.ttsPlaybackStatus == TtsPlaybackStatus.SPEAKING) {
                  IconButton(
                    onClick = onPauseSpeaking,
                    modifier =
                      Modifier.minimumInteractiveComponentSize().testTag("text_chat_tts_pause"),
                  ) {
                    Icon(Icons.Rounded.Pause, contentDescription = "مکث صدا", tint = primary)
                  }
                } else if (uiState.ttsPlaybackStatus == TtsPlaybackStatus.PAUSED) {
                  IconButton(
                    onClick = onResumeSpeaking,
                    modifier =
                      Modifier.minimumInteractiveComponentSize().testTag("text_chat_tts_resume"),
                  ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "ادامه صدا", tint = NeonGreen)
                  }
                }
                IconButton(
                  onClick = onStopSpeaking,
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("text_chat_tts_stop"),
                ) {
                  Icon(Icons.Rounded.Stop, contentDescription = "توقف صدا", tint = NeonError)
                }
              }
            }
          }

          // Attached image / PDF / text document preview
          AnimatedVisibility(visible = uiState.attachedFile != null) {
            uiState.attachedFile?.let { attached ->
              Surface(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("attached_file_preview"),
                shape = RoundedCornerShape(14.dp),
                color = ZirakSurfaceElevated,
                border = BorderStroke(1.dp, primary.copy(alpha = 0.4f)),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (attached.isImage) {
                    AsyncImage(
                      model = attached.localUriString,
                      contentDescription = "تصویر پیوست‌شده",
                      contentScale = ContentScale.Crop,
                      modifier =
                        Modifier.size(54.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .background(ZirakBgDeep),
                    )
                  } else {
                    Box(
                      modifier =
                        Modifier.size(46.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .background(primary.copy(alpha = 0.16f)),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector =
                          if (attached.isPdf) Icons.Rounded.PictureAsPdf
                          else Icons.Rounded.Description,
                        contentDescription = null,
                        tint = if (attached.isPdf) NeonError else primary,
                      )
                    }
                  }
                  Spacer(modifier = Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = attached.displayName,
                      style = MaterialTheme.typography.labelLarge,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val sizeText =
                      if (attached.sizeBytes >= 1024 * 1024) {
                        String.format(java.util.Locale.US, "%.1f MB", attached.sizeBytes / (1024f * 1024f))
                      } else {
                        "${(attached.sizeBytes / 1024).coerceAtLeast(1)} KB"
                      }
                    Text(
                      text =
                        when {
                          attached.isImage -> "تصویر آماده ارسال • $sizeText"
                          attached.isPdf -> "سند PDF (تحلیل در Gemini داخلی) • $sizeText"
                          else -> "سند متنی آماده تحلیل • $sizeText"
                        },
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = onClearAttachment,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(Icons.Rounded.Close, contentDescription = "حذف فایل پیوست")
                  }
                }
              }
            }
          }

          // Input composer
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(22.dp),
            color = ZirakSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
              verticalAlignment = Alignment.Bottom,
            ) {
              IconButton(
                onClick = { showPromptLibrary = true },
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("composer_prompt_library_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoStories,
                  contentDescription = "پرامپت آماده فارسی",
                  tint = NeonPurple,
                )
              }

              IconButton(
                onClick = {
                  photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                  )
                },
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("attach_image_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Image,
                  contentDescription = "افزودن تصویر از گالری",
                  tint = primary,
                )
              }

              IconButton(
                onClick = {
                  documentPickerLauncher.launch(
                    arrayOf("application/pdf", "text/*", "application/json", "application/xml")
                  )
                },
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("attach_document_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AttachFile,
                  contentDescription = "افزودن فایل PDF یا سند متنی",
                  tint = NeonGreen,
                )
              }

              OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                placeholder = { Text("پیام خود را به فارسی بنویسید...") },
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("chat_message_input"),
              )

              Spacer(modifier = Modifier.width(4.dp))

              IconButton(
                onClick = {
                  val toSend = draftText
                  draftText = ""
                  onSendMessage(toSend)
                },
                enabled =
                  !uiState.isGenerating &&
                    (draftText.isNotBlank() || uiState.attachedFile != null),
                modifier =
                  Modifier.size(48.dp)
                    .clip(CircleShape)
                    .background(
                      if (!uiState.isGenerating &&
                        (draftText.isNotBlank() || uiState.attachedFile != null)
                      ) {
                        primary
                      } else {
                        ZirakSurfaceElevated
                      }
                    )
                    .testTag("send_message_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Send,
                  contentDescription = "ارسال پیام",
                  tint = ZirakBgDeep,
                )
              }
            }
          }
        }
      }
    }

  if (showModelSwitcher) {
    val activeEngine =
      if (uiState.settings.aiEngineMode == AiEngineMode.CUSTOM_PROFILE && uiState.activeProfile == null) {
        AiEngineMode.BUILT_IN_GEMINI
      } else {
        uiState.settings.aiEngineMode
      }
    QuickModelSwitcherDialog(
      activeEngineMode = activeEngine,
      builtInModelId = uiState.settings.builtInGeminiModelId,
      keylessChatModelId = uiState.settings.keylessChatModelId,
      profiles = uiState.profiles,
      activeProfile = uiState.activeProfile,
      models = uiState.availableModels,
      onSelectBuiltInGemini = { modelId ->
        onSelectBuiltInGemini(modelId)
        showModelSwitcher = false
      },
      onSelectKeylessModel = { modelId ->
        onSelectKeylessModel(modelId)
        showModelSwitcher = false
      },
      onSelectProfile = onSelectProfile,
      onSelectModel = { profileId, modelId ->
        onSelectModel(profileId, modelId)
        showModelSwitcher = false
      },
      onOpenFullApiSettings = {
        showModelSwitcher = false
        onOpenApiSettings()
      },
      onDismiss = { showModelSwitcher = false },
    )
  }

  if (showPromptLibrary) {
    PromptLibrarySheet(
      customTemplates = uiState.customPromptTemplates,
      onInsertPrompt = { inserted ->
        draftText =
          if (draftText.isBlank()) inserted else "${draftText.trimEnd()}\n\n$inserted"
      },
      onSaveCustomTemplate = onSaveCustomPromptTemplate,
      onDeleteCustomTemplate = onDeleteCustomPromptTemplate,
      onDismiss = { showPromptLibrary = false },
    )
  }

  if (showPastSessions) {
    PastConversationsSheet(
      sessions = uiState.pastSessions,
      activeConversationId = uiState.conversationId,
      accentColor = primary,
      onSelectConversation = onSelectConversation,
      onNewConversation = onNewChat,
      onTogglePin = onTogglePinConversation,
      onDeleteConversation = onDeleteConversation,
      onOpenFullHistory = onOpenFullHistory,
      onDismiss = { showPastSessions = false },
    )
  }
}

@Composable
private fun ChatMessageBubble(
  message: ChatMessageEntity,
  accentColor: Color,
  isSpeaking: Boolean,
  isLoadingSpeech: Boolean,
  onCopy: () -> Unit,
  onShare: () -> Unit,
  onOpenAttachment: () -> Unit,
  onSaveMemory: () -> Unit,
  onSpeak: () -> Unit,
) {
  val isUser = message.role == "USER"
  val isSpeechActive = isSpeaking || isLoadingSpeech
  val bubbleColor =
    when {
      message.isError -> NeonError.copy(alpha = 0.14f)
      isUser -> accentColor.copy(alpha = 0.16f)
      else -> ZirakSurface.copy(alpha = 0.94f)
    }
  val borderColor =
    when {
      message.isError -> NeonError.copy(alpha = 0.55f)
      isSpeechActive -> NeonGreen.copy(alpha = 0.8f)
      isUser -> accentColor.copy(alpha = 0.45f)
      else -> MaterialTheme.colorScheme.outline
    }

  val hasAttachment = !message.imageUri.isNullOrBlank()
  val isImage =
    hasAttachment &&
      ImageStorageManager.isImageAttachment(
        message.attachmentMimeType,
        message.attachmentDisplayName,
      )
  val isPdf =
    hasAttachment &&
      ImageStorageManager.isPdfAttachment(
        message.attachmentMimeType,
        message.attachmentDisplayName,
      )

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (isUser) Alignment.Start else Alignment.End,
  ) {
    Surface(
      modifier = Modifier.widthIn(max = 520.dp),
      shape = RoundedCornerShape(18.dp),
      color = bubbleColor,
      border = BorderStroke(1.dp, borderColor),
    ) {
      Column(modifier = Modifier.padding(14.dp)) {
        if (!isUser && message.modelUsed.isNotBlank()) {
          StageStatusPill(
            text = message.modelUsed,
            color = if (message.isError) NeonError else accentColor,
            isActive = !message.isError,
          )
          Spacer(modifier = Modifier.height(6.dp))
        }

        if (hasAttachment && isImage) {
          AsyncImage(
            model = message.imageUri,
            contentDescription = message.attachmentDisplayName ?: "تصویر پیوست‌شده",
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenAttachment),
          )
          if (message.content.isNotBlank()) Spacer(modifier = Modifier.height(8.dp))
        } else if (hasAttachment) {
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenAttachment),
            shape = RoundedCornerShape(12.dp),
            color = ZirakBgDeep.copy(alpha = 0.65f),
            border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.45f)),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector =
                  if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description,
                contentDescription = null,
                tint = if (isPdf) NeonError else accentColor,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = message.attachmentDisplayName ?: "فایل پیوست",
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "برای باز کردن ضربه بزنید",
                  style = MaterialTheme.typography.labelSmall,
                  color = accentColor,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "باز کردن فایل",
                tint = accentColor,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          if (message.content.isNotBlank()) Spacer(modifier = Modifier.height(8.dp))
        }

        if (message.content.isNotBlank()) {
          Text(
            text = message.content,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        val groundingPayload =
          remember(message.groundingJson) {
            if (!isUser && !message.isError) ChatGroundingPayload.decode(message.groundingJson)
            else null
          }
        if (groundingPayload != null &&
          (groundingPayload.usedWebSearch ||
            groundingPayload.sources.isNotEmpty() ||
            !groundingPayload.searchEntryPointHtml.isNullOrBlank())
        ) {
          Spacer(modifier = Modifier.height(10.dp))
          GroundingSourcesSection(
            messageId = message.id,
            payload = groundingPayload,
            accentColor = accentColor,
          )
        }

        if ((message.content.isNotBlank() || hasAttachment) && !message.isError) {
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (!isUser && message.id > 0L && message.content.isNotBlank()) {
              IconButton(
                onClick = onSpeak,
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .testTag("speak_message_button_${message.id}"),
              ) {
                when {
                  isLoadingSpeech ->
                    CircularProgressIndicator(
                      modifier = Modifier.size(16.dp),
                      strokeWidth = 2.dp,
                      color = NeonGreen,
                    )
                  isSpeaking ->
                    Icon(
                      imageVector = Icons.Rounded.StopCircle,
                      contentDescription = stringResource(R.string.text_chat_stop_speaking),
                      tint = NeonError,
                      modifier = Modifier.size(18.dp),
                    )
                  else ->
                    Icon(
                      imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                      contentDescription = stringResource(R.string.text_chat_speak_reply),
                      tint = accentColor,
                      modifier = Modifier.size(18.dp),
                    )
                }
              }
            }
            if (message.content.isNotBlank()) {
              IconButton(onClick = onCopy, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = "کپی پیام",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
            IconButton(onClick = onShare, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "اشتراک‌گذاری پیام یا فایل",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
            }
            if (isUser && message.content.isNotBlank()) {
              IconButton(onClick = onSaveMemory, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                  imageVector = Icons.Rounded.BookmarkAdd,
                  contentDescription = "ذخیره در حافظه",
                  tint = NeonPurple,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OnlineSearchAndSpeedControlBar(
  activeEngine: AiEngineMode,
  webSearchEnabled: Boolean,
  speedMode: PersianResponseSpeedMode,
  accentColor: Color,
  onToggleWebSearch: () -> Unit,
  onSelectSpeedMode: (PersianResponseSpeedMode) -> Unit,
  onSwitchToBuiltInGemini: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (activeEngine == AiEngineMode.BUILT_IN_GEMINI) {
      FilterChip(
        selected = webSearchEnabled,
        onClick = onToggleWebSearch,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("web_search_toggle_chip"),
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Public,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = {
          Text(
            text = if (webSearchEnabled) "جستجوی آنلاین گوگل: روشن" else "جستجوی آنلاین گوگل: خاموش",
            style = MaterialTheme.typography.labelMedium,
          )
        },
        colors =
          FilterChipDefaults.filterChipColors(
            selectedContainerColor = NeonGreen.copy(alpha = 0.18f),
            selectedLabelColor = NeonGreen,
            selectedLeadingIconColor = NeonGreen,
          ),
      )

      PersianResponseSpeedMode.entries.forEach { mode ->
        val selected = mode == speedMode
        val icon =
          when (mode) {
            PersianResponseSpeedMode.FAST -> Icons.Rounded.Bolt
            PersianResponseSpeedMode.BALANCED -> Icons.Rounded.Speed
            PersianResponseSpeedMode.DEEP -> Icons.Rounded.Psychology
          }
        FilterChip(
          selected = selected,
          onClick = { onSelectSpeedMode(mode) },
          modifier =
            Modifier.minimumInteractiveComponentSize().testTag("speed_mode_${mode.id}"),
          leadingIcon = {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text(text = mode.labelFa, style = MaterialTheme.typography.labelMedium) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = accentColor.copy(alpha = 0.18f),
              selectedLabelColor = accentColor,
              selectedLeadingIconColor = accentColor,
            ),
        )
      }
    } else {
      FilterChip(
        selected = false,
        onClick = onSwitchToBuiltInGemini,
        modifier =
          Modifier.minimumInteractiveComponentSize().testTag("switch_to_builtin_search_chip"),
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Public,
            contentDescription = null,
            tint = NeonGreen,
            modifier = Modifier.size(16.dp),
          )
        },
        label = {
          Text(
            text = "فعال‌سازی Gemini + جستجوی آنلاین گوگل",
            style = MaterialTheme.typography.labelMedium,
            color = NeonGreen,
          )
        },
      )
    }
  }
}

@Composable
private fun QuickOnlineSearchStarters(
  accentColor: Color,
  onSelectPrompt: (String) -> Unit,
) {
  val quickQueries =
    remember {
      listOf(
        "قیمت روز طلا و ارز امروز در بازار ایران چقدر است؟",
        "مهم‌ترین اخبار فناوری و هوش مصنوعی امروز را خلاصه کن",
        "وضعیت آب‌وهوای امروز تهران و پیش‌بینی فردا چیست؟",
      )
    }

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Rounded.Public,
        contentDescription = null,
        tint = NeonGreen,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "جستجوی سریع آنلاین با گوگل:",
        style = MaterialTheme.typography.labelLarge,
        color = NeonGreen,
      )
    }
    quickQueries.forEachIndexed { index, query ->
      Surface(
        onClick = { onSelectPrompt(query) },
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("quick_online_search_$index"),
        shape = RoundedCornerShape(12.dp),
        color = ZirakSurfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.3f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = query,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroundingSourcesSection(
  messageId: Long,
  payload: ChatGroundingPayload,
  accentColor: Color,
) {
  val context = LocalContext.current

  Surface(
    modifier = Modifier.fillMaxWidth().testTag("grounding_sources_card_$messageId"),
    shape = RoundedCornerShape(14.dp),
    color = ZirakBgDeep.copy(alpha = 0.72f),
    border = BorderStroke(0.9.dp, NeonGreen.copy(alpha = 0.4f)),
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.Public,
          contentDescription = null,
          tint = NeonGreen,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "پاسخ مستند با جستجوی آنلاین گوگل",
          style = MaterialTheme.typography.labelLarge,
          color = NeonGreen,
        )
      }

      if (payload.searchQueries.isNotEmpty()) {
        Text(
          text = "عبارت‌های جستجو: ${payload.searchQueries.joinToString(" • ")}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (payload.sources.isNotEmpty()) {
        Text(
          text = "منابع آنلاین (${payload.sources.size}):",
          style = MaterialTheme.typography.labelMedium,
          color = accentColor,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          payload.sources.forEachIndexed { idx, source ->
            GroundingSourceChip(
              source = source,
              accentColor = accentColor,
              onOpen = {
                runCatching {
                  val intent =
                    Intent(Intent.ACTION_VIEW, source.uri.toUri()).apply {
                      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                  context.startActivity(intent)
                }
              },
              modifier = Modifier.testTag("grounding_source_${messageId}_$idx"),
            )
          }
        }
      }

      val entryHtml = payload.searchEntryPointHtml
      if (!entryHtml.isNullOrBlank()) {
        GoogleSearchSuggestionsWebView(renderedHtml = entryHtml)
      }
    }
  }
}

@Composable
private fun GroundingSourceChip(
  source: WebGroundingSource,
  accentColor: Color,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val label = source.title.ifBlank { source.domain.ifBlank { "منبع وب" } }
  Surface(
    onClick = onOpen,
    modifier = modifier.minimumInteractiveComponentSize(),
    shape = RoundedCornerShape(10.dp),
    color = ZirakSurfaceElevated.copy(alpha = 0.9f),
    border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.42f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.widthIn(max = 220.dp)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (source.domain.isNotBlank()) {
          Text(
            text = source.domain,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Spacer(modifier = Modifier.width(6.dp))
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
        contentDescription = "باز کردن منبع در مرورگر",
        tint = accentColor,
        modifier = Modifier.size(14.dp),
      )
    }
  }
}

@Composable
private fun GoogleSearchSuggestionsWebView(renderedHtml: String) {
  val context = LocalContext.current
  AndroidView(
    factory = { ctx ->
      WebView(ctx).apply {
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        settings.javaScriptEnabled = false
        settings.loadsImagesAutomatically = true
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView?,
              request: WebResourceRequest?,
            ): Boolean {
              val url = request?.url ?: return false
              runCatching {
                val intent =
                  Intent(Intent.ACTION_VIEW, url).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  }
                context.startActivity(intent)
              }
              return true
            }
          }
      }
    },
    update = { webView ->
      webView.loadDataWithBaseURL(
        "https://www.google.com",
        renderedHtml,
        "text/html",
        "UTF-8",
        null,
      )
    },
    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp, max = 140.dp),
  )
}

@Composable
private fun QuickModelSwitcherDialog(
  activeEngineMode: AiEngineMode,
  builtInModelId: String,
  keylessChatModelId: String,
  profiles: List<ApiProfileUi>,
  activeProfile: ApiProfileUi?,
  models: List<AiModelInfo>,
  onSelectBuiltInGemini: (String) -> Unit,
  onSelectKeylessModel: (String) -> Unit,
  onSelectProfile: (Long) -> Unit,
  onSelectModel: (Long, String) -> Unit,
  onOpenFullApiSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurface,
    title = { Text("انتخاب موتور و مدل فعال", style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Gemini داخلی (بدون نیاز به کلید • متن، PDF، تصویر):",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        BuiltInGeminiCatalog.textModels.forEach { spec ->
          val selected =
            activeEngineMode == AiEngineMode.BUILT_IN_GEMINI && spec.modelId == builtInModelId
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectBuiltInGemini(spec.modelId) }
                .testTag("builtin_model_${spec.modelId}"),
            color =
              if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
              else ZirakSurfaceElevated,
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(spec.displayName, style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = spec.subtitleFa,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) Icon(Icons.Rounded.Check, contentDescription = null)
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "مدل‌های رایگان عمومی بدون کلید (ChatGPT / DeepSeek / Mistral / Qwen):",
          style = MaterialTheme.typography.labelLarge,
          color = NeonGreen,
        )
        KeylessPublicCatalog.chatModels.forEach { spec ->
          val selected =
            activeEngineMode == AiEngineMode.KEYLESS_PUBLIC && spec.modelId == keylessChatModelId
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectKeylessModel(spec.modelId) }
                .testTag("quick_keyless_model_${spec.modelId}"),
            color =
              if (selected) NeonGreen.copy(alpha = 0.16f) else ZirakSurfaceElevated,
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(spec.displayName, style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = spec.subtitleFa,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = NeonGreen)
            }
          }
        }

        if (profiles.isNotEmpty()) {
          Spacer(modifier = Modifier.height(6.dp))
          Text("پروفایل‌های کلید شخصی (BYOK):", style = MaterialTheme.typography.labelLarge)
          profiles.forEach { profile ->
            val selected =
              activeEngineMode == AiEngineMode.CUSTOM_PROFILE && profile.id == activeProfile?.id
            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onSelectProfile(profile.id) },
              color =
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else ZirakSurfaceElevated,
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("${profile.name} (${profile.providerType.displayName})")
                if (selected) Icon(Icons.Rounded.Check, contentDescription = null)
              }
            }
          }
        }

        if (activeEngineMode == AiEngineMode.CUSTOM_PROFILE && activeProfile != null && models.isNotEmpty()) {
          Spacer(modifier = Modifier.height(6.dp))
          Text("مدل‌های دریافت‌شده (${models.size}):", style = MaterialTheme.typography.labelLarge)
          models.take(25).forEach { model ->
            val selected = model.modelId == activeProfile.selectedModelId
            Surface(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onSelectModel(activeProfile.id, model.modelId) },
              color =
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else ZirakSurfaceElevated,
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    model.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${if (model.isFree) "رایگان" else "پولی"} • ${model.category.labelFa}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (model.isFree) NeonGreen else NeonPurple,
                  )
                }
                if (selected) Icon(Icons.Rounded.Check, contentDescription = null)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onOpenFullApiSettings) { Text("مدیریت کامل API") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("بستن") } },
  )
}
