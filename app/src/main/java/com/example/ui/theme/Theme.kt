package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ZirakShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun ZirakTheme(
  accent: NeonAccent = NeonAccent.CYAN,
  content: @Composable () -> Unit,
) {
  val animatedPrimary by
    animateColorAsState(
      targetValue = accent.primary,
      animationSpec = tween(durationMillis = 320),
      label = "theme_primary",
    )
  val animatedSecondary by
    animateColorAsState(
      targetValue = accent.secondary,
      animationSpec = tween(durationMillis = 320),
      label = "theme_secondary",
    )
  val animatedContainer by
    animateColorAsState(
      targetValue = accent.container,
      animationSpec = tween(durationMillis = 320),
      label = "theme_primary_container",
    )

  val colorScheme =
    darkColorScheme(
      primary = animatedPrimary,
      onPrimary = ZirakBgDeep,
      primaryContainer = animatedContainer,
      onPrimaryContainer = animatedPrimary,
      secondary = animatedSecondary,
      onSecondary = ZirakBgDeep,
      secondaryContainer = ZirakSurfaceElevated,
      onSecondaryContainer = ZirakTextPrimary,
      tertiary = NeonPurple,
      onTertiary = ZirakBgDeep,
      background = ZirakBgDeep,
      onBackground = ZirakTextPrimary,
      surface = ZirakSurface,
      onSurface = ZirakTextPrimary,
      surfaceVariant = ZirakSurfaceElevated,
      onSurfaceVariant = ZirakTextSecondary,
      outline = ZirakSurfaceBorder,
      outlineVariant = Color(0xFF1A2640),
      error = NeonError,
      onError = ZirakBgDeep,
    )

  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = ZirakTypography,
      shapes = ZirakShapes,
      content = content,
    )
  }
}
