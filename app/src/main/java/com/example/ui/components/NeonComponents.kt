package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantSection
import com.example.ui.theme.NeonError
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import com.example.ui.theme.ZirakTextSecondary

enum class BottomNavTab {
  HOME,
  TEXT_CHAT,
  VOICE_FAB,
  HISTORY,
  SETTINGS,
}

@Composable
fun ZirakAtmosphericBackground(
  accentColor: Color,
  secondaryColor: Color,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(ZirakBgDeep)
        .drawBehind {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.10f),
                radius = size.minDimension * 0.85f,
              ),
            center = Offset(size.width * 0.85f, size.height * 0.10f),
            radius = size.minDimension * 0.85f,
          )
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.2f, size.height * 0.88f),
                radius = size.minDimension * 0.75f,
              ),
            center = Offset(size.width * 0.2f, size.height * 0.88f),
            radius = size.minDimension * 0.75f,
          )
        }
  ) {
    content()
  }
}

@Composable
fun NeonSectionCard(
  section: AssistantSection,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = true,
) {
  val shape = RoundedCornerShape(20.dp)
  val cardBorder =
    Brush.linearGradient(
      colors = listOf(section.neonColor.copy(alpha = 0.55f), section.neonColor.copy(alpha = 0.14f))
    )

  Surface(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag(section.testTag),
    shape = shape,
    color = ZirakSurface.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, cardBorder),
    tonalElevation = 2.dp,
  ) {
    if (compact) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier.size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(section.neonColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = section.icon,
              contentDescription = stringResource(section.titleRes),
              tint = section.neonColor,
              modifier = Modifier.size(22.dp),
            )
          }

          StageStatusPill(
            text = if (section.isReady) "فعال" else "مرحله ${section.stageNumber}",
            color = section.neonColor,
            isActive = section.isReady,
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
          text = stringResource(section.titleRes),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = stringResource(section.descRes),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(46.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(section.neonColor.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = section.icon,
            contentDescription = stringResource(section.titleRes),
            tint = section.neonColor,
            modifier = Modifier.size(24.dp),
          )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(section.titleRes),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = stringResource(section.descRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(modifier = Modifier.width(8.dp))

        StageStatusPill(
          text = if (section.isReady) "فعال" else "مرحله ${section.stageNumber}",
          color = section.neonColor,
          isActive = section.isReady,
        )
      }
    }
  }
}

@Composable
fun StageStatusPill(text: String, color: Color, isActive: Boolean, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = if (isActive) color.copy(alpha = 0.18f) else color.copy(alpha = 0.10f),
    border = BorderStroke(0.8.dp, color.copy(alpha = if (isActive) 0.7f else 0.35f)),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
      color = color,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
    )
  }
}

/**
 * BottomNavigationBar with 4 symmetrical RTL tabs (خانه، چت متنی | FAB | تاریخچه، تنظیمات)
 * and a large protruding circular FloatingActionButton with multi-layer neon glow in the center.
 */
@Composable
fun ZirakNeonBottomBar(
  activeTab: BottomNavTab,
  accentColor: Color,
  secondaryColor: Color,
  animateGlow: Boolean,
  onSelectTab: (BottomNavTab) -> Unit,
  modifier: Modifier = Modifier,
  isRecording: Boolean = false,
  isRecordingBusy: Boolean = false,
  recordingAmplitude: Float = 0f,
  onVoiceFabClick: () -> Unit = { onSelectTab(BottomNavTab.VOICE_FAB) },
) {
  val barShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
  val borderBrush =
    Brush.horizontalGradient(
      colors =
        listOf(
          accentColor.copy(alpha = 0.20f),
          accentColor.copy(alpha = 0.55f),
          secondaryColor.copy(alpha = 0.55f),
          secondaryColor.copy(alpha = 0.20f),
        )
    )

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .background(ZirakBgDeep.copy(alpha = 0.94f))
        .navigationBarsPadding(),
    contentAlignment = Alignment.BottomCenter,
  ) {
    // Docked BottomNavigationBar surface
    Surface(
      modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
      shape = barShape,
      color = ZirakSurface.copy(alpha = 0.97f),
      border = BorderStroke(1.dp, borderBrush),
      tonalElevation = 6.dp,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        // Right side in RTL: Home & Text Chat
        BottomNavTabItem(
          label = stringResource(R.string.nav_home),
          selectedIcon = Icons.Rounded.Home,
          unselectedIcon = Icons.Outlined.Home,
          selected = activeTab == BottomNavTab.HOME,
          accentColor = accentColor,
          testTag = "bottom_nav_home",
          onClick = { onSelectTab(BottomNavTab.HOME) },
          modifier = Modifier.weight(1f),
        )
        BottomNavTabItem(
          label = stringResource(R.string.nav_text_chat),
          selectedIcon = Icons.Rounded.ChatBubble,
          unselectedIcon = Icons.Outlined.ChatBubbleOutline,
          selected = activeTab == BottomNavTab.TEXT_CHAT,
          accentColor = accentColor,
          testTag = "bottom_nav_text_chat",
          onClick = { onSelectTab(BottomNavTab.TEXT_CHAT) },
          modifier = Modifier.weight(1f),
        )

        // Reserved cradle gap for the protruding central FAB
        Spacer(modifier = Modifier.width(84.dp))

        // Left side in RTL: History & Settings
        BottomNavTabItem(
          label = stringResource(R.string.nav_history),
          selectedIcon = Icons.Rounded.History,
          unselectedIcon = Icons.Outlined.History,
          selected = activeTab == BottomNavTab.HISTORY,
          accentColor = accentColor,
          testTag = "bottom_nav_history",
          onClick = { onSelectTab(BottomNavTab.HISTORY) },
          modifier = Modifier.weight(1f),
        )
        BottomNavTabItem(
          label = stringResource(R.string.nav_settings),
          selectedIcon = Icons.Rounded.Settings,
          unselectedIcon = Icons.Outlined.Settings,
          selected = activeTab == BottomNavTab.SETTINGS,
          accentColor = accentColor,
          testTag = "bottom_nav_settings",
          onClick = { onSelectTab(BottomNavTab.SETTINGS) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Protruding central circular FloatingActionButton with Neon Glow & AudioRecord state
    NeonVoiceCenterFab(
      isSelected = activeTab == BottomNavTab.VOICE_FAB || isRecording,
      isRecording = isRecording,
      isBusy = isRecordingBusy,
      audioLevel = recordingAmplitude,
      accentColor = accentColor,
      secondaryColor = secondaryColor,
      animateGlow = animateGlow,
      onClick = onVoiceFabClick,
      modifier = Modifier.align(Alignment.TopCenter).offset(y = (-24).dp),
    )
  }
}

@Composable
private fun BottomNavTabItem(
  label: String,
  selectedIcon: ImageVector,
  unselectedIcon: ImageVector,
  selected: Boolean,
  accentColor: Color,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val contentColor by
    animateColorAsState(
      targetValue = if (selected) accentColor else ZirakTextSecondary,
      animationSpec = tween(durationMillis = 180),
      label = "tab_color",
    )

  Column(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp, horizontal = 2.dp)
        .testTag(testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier.height(28.dp)
          .width(46.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(if (selected) accentColor.copy(alpha = 0.16f) else Color.Transparent),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = if (selected) selectedIcon else unselectedIcon,
        contentDescription = label,
        tint = contentColor,
        modifier = Modifier.size(22.dp),
      )
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = contentColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun NeonVoiceCenterFab(
  isSelected: Boolean,
  accentColor: Color,
  secondaryColor: Color,
  animateGlow: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isRecording: Boolean = false,
  isBusy: Boolean = false,
  audioLevel: Float = 0f,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by
    animateFloatAsState(
      targetValue =
        when {
          isPressed -> 0.92f
          isRecording -> 1.0f + (audioLevel.coerceIn(0f, 1f) * 0.09f)
          else -> 1f
        },
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
      label = "fab_press_scale",
    )

  val activePrimary = if (isRecording) NeonError else accentColor
  val activeSecondary = if (isRecording) accentColor else secondaryColor

  val glowIntensity =
    if (animateGlow || isRecording) {
      val transition = rememberInfiniteTransition(label = "fab_neon_pulse")
      val pulse by
        transition.animateFloat(
          initialValue = if (isRecording) 0.68f else if (isSelected) 0.55f else 0.38f,
          targetValue = if (isRecording) 1.0f else if (isSelected) 0.92f else 0.72f,
          animationSpec =
            infiniteRepeatable(
              animation =
                tween(
                  durationMillis = if (isRecording) 650 else 1500,
                  easing = FastOutSlowInEasing,
                ),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "fab_pulse_alpha",
        )
      pulse
    } else {
      if (isSelected) 0.72f else 0.50f
    }

  Box(
    modifier =
      modifier
        .size(92.dp)
        .scale(pressScale)
        .drawBehind {
          // Outer soft neon aura
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    activePrimary.copy(alpha = glowIntensity * 0.58f),
                    activeSecondary.copy(alpha = glowIntensity * 0.28f),
                    Color.Transparent,
                  )
              ),
            radius = size.minDimension * (0.54f + if (isRecording) audioLevel * 0.08f else 0f),
          )
          // Crisp glowing neon ring around the protruding FAB
          drawCircle(
            brush = Brush.sweepGradient(listOf(activePrimary, activeSecondary, activePrimary)),
            radius = size.minDimension * 0.39f,
            alpha = glowIntensity * 0.88f,
            style = Stroke(width = (if (isRecording) 2.8.dp else 2.2.dp).toPx()),
          )
        },
    contentAlignment = Alignment.Center,
  ) {
    // Dark cradle ring separating the FAB cleanly from the bottom bar
    Box(
      modifier =
        Modifier.size(72.dp)
          .clip(CircleShape)
          .background(ZirakBgDeep)
          .padding(4.dp),
      contentAlignment = Alignment.Center,
    ) {
      FloatingActionButton(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        containerColor = ZirakSurfaceElevated,
        contentColor = ZirakBgDeep,
        elevation =
          FloatingActionButtonDefaults.elevation(
            defaultElevation = 10.dp,
            pressedElevation = 14.dp,
          ),
        modifier =
          Modifier.fillMaxSize()
            .minimumInteractiveComponentSize()
            .testTag("center_voice_fab"),
      ) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.linearGradient(
                  colors = listOf(activePrimary, activeSecondary),
                  start = Offset.Zero,
                  end = Offset(160f, 160f),
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          when {
            isBusy ->
              CircularProgressIndicator(
                modifier = Modifier.size(26.dp),
                strokeWidth = 2.6.dp,
                color = ZirakBgDeep,
              )
            isRecording ->
              Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = "توقف ضبط و ارسال به Gemini",
                tint = ZirakBgDeep,
                modifier = Modifier.size(31.dp),
              )
            else ->
              Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = stringResource(R.string.center_mic_cd),
                tint = ZirakBgDeep,
                modifier = Modifier.size(31.dp),
              )
          }
        }
      }
    }
  }
}
