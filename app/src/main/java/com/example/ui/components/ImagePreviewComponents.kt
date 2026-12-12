package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.GeneratedImageEntity
import com.example.model.ImageAspectRatio
import com.example.model.ImageStylePreset
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeneratedImageDetailCard(
  image: GeneratedImageEntity,
  accentColor: Color,
  onSaveToGallery: () -> Unit,
  onShare: () -> Unit,
  onCopyPrompt: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val style = ImageStylePreset.fromId(image.styleId)
  val ratio = ImageAspectRatio.fromLabel(image.aspectRatioId)

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = ZirakSurface.copy(alpha = 0.94f),
    border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.45f)),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      AsyncImage(
        model = File(image.localFilePath),
        contentDescription = image.originalPrompt.ifBlank { "تصویر ساخته‌شده" },
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxWidth()
            .aspectRatio(ratio.aspectFloat.coerceIn(0.55f, 1.85f))
            .clip(RoundedCornerShape(16.dp))
            .background(ZirakBgDeep),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ImageMetaChip(text = style.labelFa, color = accentColor)
        ImageMetaChip(text = ratio.labelFa, color = accentColor)
        ImageMetaChip(
          text = if (image.isFreeTierModel) "رایگان / آزمایشی" else "پولی / اعتباری",
          color = if (image.isFreeTierModel) NeonGreen else NeonAmber,
        )
        ImageMetaChip(text = "${image.providerName} • ${image.modelUsed}", color = Color.LightGray)
      }

      if (image.originalPrompt.isNotBlank()) {
        Text(
          text = image.originalPrompt,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      if (image.enhancedPrompt.isNotBlank() && image.enhancedPrompt != image.originalPrompt) {
        Text(
          text = "پرامپت انگلیسی: ${image.enhancedPrompt}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onSaveToGallery,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = accentColor),
        ) {
          Icon(
            Icons.Rounded.Download,
            contentDescription = null,
            tint = ZirakBgDeep,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("ذخیره در گالری", color = ZirakBgDeep)
        }

        OutlinedButton(
          onClick = onShare,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("اشتراک")
        }

        IconButton(
          onClick = onCopyPrompt,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی پرامپت", tint = accentColor)
        }

        IconButton(
          onClick = onDelete,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(Icons.Rounded.Delete, contentDescription = "حذف تصویر", tint = NeonError)
        }
      }
    }
  }
}

@Composable
fun GeneratedImageFullPreviewDialog(
  image: GeneratedImageEntity,
  accentColor: Color,
  onDismiss: () -> Unit,
  onSaveToGallery: () -> Unit,
  onShare: () -> Unit,
  onCopyPrompt: () -> Unit,
  onDelete: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ZirakSurface,
    title = { Text("جزئیات تصویر ساخته‌شده") },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        GeneratedImageDetailCard(
          image = image,
          accentColor = accentColor,
          onSaveToGallery = onSaveToGallery,
          onShare = onShare,
          onCopyPrompt = onCopyPrompt,
          onDelete = {
            onDelete()
            onDismiss()
          },
        )
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } },
  )
}

@Composable
fun ImageMetaChip(text: String, color: Color) {
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(8.dp))
        .background(color.copy(alpha = 0.14f))
        .padding(horizontal = 8.dp, vertical = 4.dp)
  ) {
    Text(text = text, style = MaterialTheme.typography.labelSmall, color = color)
  }
}
