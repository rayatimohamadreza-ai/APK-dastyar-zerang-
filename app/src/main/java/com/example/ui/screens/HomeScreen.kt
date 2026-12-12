package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantSection
import com.example.model.AssistantSectionId
import com.example.ui.components.NeonSectionCard
import com.example.ui.components.NeonThemeMenuSheet
import com.example.ui.components.NeonThemeMenuTriggerButton
import com.example.ui.theme.NeonAccent
import com.example.ui.theme.NeonGreen
import com.example.ui.viewmodel.HomeUiState

@Composable
fun HomeScreen(
  uiState: HomeUiState,
  selectedAccent: NeonAccent,
  lightAnimationsEnabled: Boolean,
  bottomBarPadding: Dp,
  onSectionClick: (AssistantSection) -> Unit,
  onSelectAccent: (NeonAccent) -> Unit,
  onToggleLightAnimations: (Boolean) -> Unit,
  onSettingsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var revealed by remember { mutableStateOf(!lightAnimationsEnabled) }
  var showNeonMenu by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { revealed = true }

  val primary = MaterialTheme.colorScheme.primary

  val featureSections = remember(uiState.sections) {
    uiState.sections.filter { it.id != AssistantSectionId.SETTINGS }
  }
  val settingsSection = remember(uiState.sections) {
    uiState.sections.firstOrNull { it.id == AssistantSectionId.SETTINGS }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets =
      WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
  ) { innerPadding: PaddingValues ->
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      val columnCount = if (maxWidth >= 600.dp) 3 else 2

      Column(
        modifier =
          Modifier.widthIn(max = 640.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomBarPadding + 32.dp)
      ) {
        HomeTopHeader(
          stageLabel = uiState.currentStageLabel,
          accentColor = primary,
          onOpenNeonMenu = { showNeonMenu = true },
          onSettingsClick = onSettingsClick,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
          border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.28f)),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(NeonGreen))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.status_ready_offline),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = uiState.currentStageLabel,
              style = MaterialTheme.typography.labelSmall,
              color = primary,
            )
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        AnimatedVisibility(
          visible = revealed,
          enter = fadeIn() + slideInVertically(initialOffsetY = { it / 12 }),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val rows = featureSections.chunked(columnCount)
            rows.forEach { rowItems ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                rowItems.forEach { section ->
                  NeonSectionCard(
                    section = section,
                    onClick = { onSectionClick(section) },
                    modifier = Modifier.weight(1f),
                    compact = true,
                  )
                }
                repeat(columnCount - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
              }
            }

            if (settingsSection != null) {
              NeonSectionCard(
                section = settingsSection,
                onClick = { onSectionClick(settingsSection) },
                modifier = Modifier.fillMaxWidth(),
                compact = false,
              )
            }
          }
        }
      }
    }
  }

  if (showNeonMenu) {
    NeonThemeMenuSheet(
      selectedAccent = selectedAccent,
      lightAnimationsEnabled = lightAnimationsEnabled,
      onSelectAccent = onSelectAccent,
      onToggleLightAnimations = onToggleLightAnimations,
      onDismiss = { showNeonMenu = false },
      onOpenFullSettings = onSettingsClick,
    )
  }
}

@Composable
private fun HomeTopHeader(
  stageLabel: String,
  accentColor: Color,
  onOpenNeonMenu: () -> Unit,
  onSettingsClick: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Box(
        modifier =
          Modifier.size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = stringResource(R.string.app_name),
          tint = accentColor,
          modifier = Modifier.size(24.dp),
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = stringResource(R.string.app_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      NeonThemeMenuTriggerButton(
        accentColor = accentColor,
        onClick = onOpenNeonMenu,
        modifier = Modifier.testTag("top_neon_theme_menu_button"),
      )

      IconButton(
        onClick = onSettingsClick,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("top_settings_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Settings,
          contentDescription = stringResource(R.string.section_settings_title),
          tint = MaterialTheme.colorScheme.onBackground,
        )
      }
    }
  }
}
