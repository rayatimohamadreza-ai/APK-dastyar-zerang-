package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConversationSessionSummary
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConversationSessionSummaryCard(
  session: ConversationSessionSummary,
  accentColor: Color,
  isSelected: Boolean = false,
  formattedDate: String? = null,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
  onDelete: () -> Unit,
  onRename: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val dateLabel =
    formattedDate
      ?: remember(session.updatedAt) {
        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(session.updatedAt))
      }

  val (typeLabel, typeColor, typeIcon) =
    when (session.sessionType.uppercase(Locale.ROOT)) {
      "VOICE" -> Triple("صوتی", NeonGreen, Icons.Rounded.Mic)
      "LIVE" -> Triple("مکالمه زنده", NeonPurple, Icons.Rounded.GraphicEq)
      else -> Triple("متنی", accentColor, Icons.Rounded.ChatBubbleOutline)
    }

  val borderColor =
    when {
      isSelected -> accentColor.copy(alpha = 0.85f)
      session.isPinned -> NeonAmber.copy(alpha = 0.55f)
      else -> accentColor.copy(alpha = 0.25f)
    }

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .testTag("conversation_item_${session.id}"),
    shape = RoundedCornerShape(18.dp),
    color = if (isSelected) ZirakSurfaceElevated else ZirakSurface.copy(alpha = 0.92f),
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = typeColor.copy(alpha = 0.16f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(typeIcon, contentDescription = null, tint = typeColor, modifier = Modifier.size(13.dp))
              Text(typeLabel, style = MaterialTheme.typography.labelSmall, color = typeColor)
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          ) {
            Text(
              text = "${session.messageCount} پیام",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }

          if (isSelected) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = accentColor.copy(alpha = 0.18f),
            ) {
              Text(
                text = "فعال",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              )
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onTogglePin,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("pin_conversation_${session.id}"),
          ) {
            Icon(
              imageVector =
                if (session.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
              contentDescription = if (session.isPinned) "برداشتن سنجاق" else "سنجاق کردن",
              tint = if (session.isPinned) NeonAmber else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
          if (onRename != null) {
            IconButton(
              onClick = onRename,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("rename_conversation_${session.id}"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "تغییر نام گفت‌وگو",
                tint = accentColor,
                modifier = Modifier.size(18.dp),
              )
            }
          }
          IconButton(
            onClick = onDelete,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_conversation_${session.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Delete,
              contentDescription = "حذف گفت‌وگو",
              tint = NeonError,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Text(
        text = session.title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      if (session.lastMessagePreview.isNotBlank()) {
        val rolePrefix = if (session.lastMessageRole == "USER") "شما: " else "زرنگ: "
        Text(
          text = "$rolePrefix${session.lastMessagePreview.replace('\n', ' ')}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Text(
        text = "${session.modelId.ifBlank { "مدل پیش‌فرض" }} • $dateLabel",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PastConversationsSheet(
  sessions: List<ConversationSessionSummary>,
  activeConversationId: Long?,
  accentColor: Color,
  onSelectConversation: (Long) -> Unit,
  onNewConversation: () -> Unit,
  onTogglePin: (Long, Boolean) -> Unit,
  onDeleteConversation: (Long) -> Unit,
  onOpenFullHistory: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }

  val filtered =
    remember(sessions, query) {
      val q = query.trim()
      if (q.isEmpty()) sessions
      else {
        sessions.filter {
          it.title.contains(q, ignoreCase = true) ||
            it.lastMessagePreview.contains(q, ignoreCase = true) ||
            it.modelId.contains(q, ignoreCase = true)
        }
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = ZirakSurface,
    modifier = Modifier.testTag("past_conversations_sheet"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().fillMaxHeight(0.86f).padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.History, contentDescription = null, tint = accentColor)
          Column {
            Text(
              text = "گفت‌وگوهای قبلی (${sessions.size})",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "ذخیره‌شده به‌صورت محلی در پایگاه داده Room",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Rounded.Close, contentDescription = "بستن")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = {
            onNewConversation()
            onDismiss()
          },
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = ZirakBgDeep),
        ) {
          Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("گفت‌وگوی جدید", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenFullHistory()
          },
          modifier = Modifier.minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text("تاریخچه کامل")
        }
      }

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("جست‌وجو در عنوان یا آخرین پیام...") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("past_conversations_search"),
      )

      if (filtered.isEmpty()) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = ZirakSurfaceElevated,
        ) {
          Text(
            text =
              if (sessions.isEmpty()) "هنوز گفت‌وگویی در پایگاه داده محلی ثبت نشده است."
              else "موردی مطابق جست‌وجو پیدا نشد.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp),
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth().testTag("past_conversations_list"),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filtered, key = { it.id }) { session ->
            ConversationSessionSummaryCard(
              session = session,
              accentColor = accentColor,
              isSelected = session.id == activeConversationId,
              onClick = {
                onSelectConversation(session.id)
                onDismiss()
              },
              onTogglePin = { onTogglePin(session.id, session.isPinned) },
              onDelete = { onDeleteConversation(session.id) },
            )
          }
          item { Spacer(modifier = Modifier.height(20.dp)) }
        }
      }
    }
  }
}
