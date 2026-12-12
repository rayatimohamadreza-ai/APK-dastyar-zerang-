package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NeonAccent
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated

@Composable
fun NeonThemeMenuTriggerButton(
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(14.dp),
    color = accentColor.copy(alpha = 0.14f),
    border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.65f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.Palette,
        contentDescription = "منوی تنظیمات نئونی تم",
        tint = accentColor,
        modifier = Modifier.size(19.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "نئون",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = accentColor,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NeonThemeMenuSheet(
  selectedAccent: NeonAccent,
  lightAnimationsEnabled: Boolean,
  onSelectAccent: (NeonAccent) -> Unit,
  onToggleLightAnimations: (Boolean) -> Unit,
  onDismiss: () -> Unit,
  onOpenFullSettings: (() -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val animatedPrimary by
    animateColorAsState(
      targetValue = selectedAccent.primary,
      animationSpec = tween(260),
      label = "menu_preview_primary",
    )
  val animatedSecondary by
    animateColorAsState(
      targetValue = selectedAccent.secondary,
      animationSpec = tween(260),
      label = "menu_preview_secondary",
    )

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
          .testTag("neon_theme_menu_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier.size(42.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(
                Brush.linearGradient(listOf(animatedPrimary, animatedSecondary))
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = null,
            tint = ZirakBgDeep,
            modifier = Modifier.size(22.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "منوی تنظیمات نئونی تم",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = "انتخاب فوری رنگ نئونی رابط کاربری و میزان درخشش",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Live Mini Neon Preview Card
      val previewBorder =
        Brush.linearGradient(
          colors = listOf(animatedPrimary, animatedSecondary, animatedPrimary.copy(alpha = 0.55f))
        )
      Surface(
        modifier =
          Modifier.fillMaxWidth()
            .drawBehind {
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors = listOf(animatedPrimary.copy(alpha = 0.22f), Color.Transparent)
                  ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.2f, size.height * 0.5f),
              )
            },
        shape = RoundedCornerShape(20.dp),
        color = ZirakBgDeep,
        border = BorderStroke(1.4.dp, previewBorder),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
              modifier =
                Modifier.size(38.dp)
                  .clip(CircleShape)
                  .background(
                    Brush.linearGradient(listOf(animatedPrimary, animatedSecondary))
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = ZirakBgDeep,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "پیش‌نمایش زنده: ${selectedAccent.labelFa}",
                style = MaterialTheme.typography.titleSmall,
                color = animatedPrimary,
              )
              Text(
                text = "حاشیه‌های نئونی، دکمه میکروفون و کارت‌ها",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(50),
            color = animatedPrimary.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, animatedPrimary.copy(alpha = 0.65f)),
          ) {
            Text(
              text = "فعال",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = animatedPrimary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      Text(
        text = "پالت‌های نئونی برنامه",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NeonAccent.entries.chunked(2).forEach { pair ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            pair.forEach { accent ->
              NeonMenuAccentCard(
                accent = accent,
                selected = accent == selectedAccent,
                onClick = { onSelectAccent(accent) },
                modifier = Modifier.weight(1f),
              )
            }
            if (pair.size == 1) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Glow & Animations Switch
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ZirakSurfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "افکت درخشش و انیمیشن‌های زنده",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              text = "خاموش کردن این گزینه برای Redmi Note 8 مصرف باتری را کاهش می‌دهد.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Switch(
            checked = lightAnimationsEnabled,
            onCheckedChange = onToggleLightAnimations,
            modifier = Modifier.testTag("neon_menu_animations_switch"),
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = ZirakBgDeep,
                checkedTrackColor = animatedPrimary,
              ),
          )
        }
      }

      // Bottom Actions
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (onOpenFullSettings != null) {
          OutlinedButton(
            onClick = {
              onDismiss()
              onOpenFullSettings()
            },
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
            shape = RoundedCornerShape(14.dp),
          ) {
            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("تنظیمات کامل")
          }
        }
        Button(
          onClick = onDismiss,
          modifier =
            Modifier.weight(1f).minimumInteractiveComponentSize().testTag("neon_menu_done_button"),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = animatedPrimary),
        ) {
          Text("اعمال و بستن", color = ZirakBgDeep, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun NeonMenuAccentCard(
  accent: NeonAccent,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(16.dp)
  Surface(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag("neon_menu_accent_${accent.key}"),
    shape = shape,
    color = if (selected) accent.container else ZirakSurfaceElevated.copy(alpha = 0.72f),
    border =
      BorderStroke(
        width = if (selected) 1.6.dp else 0.9.dp,
        color = if (selected) accent.primary else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        Box(
          modifier =
            Modifier.size(24.dp)
              .clip(CircleShape)
              .background(Brush.linearGradient(listOf(accent.primary, accent.secondary)))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = accent.labelFa,
          style = MaterialTheme.typography.labelLarge,
          color = if (selected) accent.primary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (selected) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = "انتخاب‌شده",
          tint = accent.primary,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}
