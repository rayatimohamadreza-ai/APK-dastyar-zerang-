package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Deep cyber-dark canvas optimized for Redmi Note 8 readability and low power draw
val ZirakBgDeep = Color(0xFF070B14)
val ZirakSurface = Color(0xFF0E1525)
val ZirakSurfaceElevated = Color(0xFF141E33)
val ZirakSurfaceBorder = Color(0xFF233252)

val ZirakTextPrimary = Color(0xFFF1F5F9)
val ZirakTextSecondary = Color(0xFF94A3B8)
val ZirakTextMuted = Color(0xFF64748B)

// Core Neon Palette (Cyan, Blue, Purple, Green, Pink, Amber)
val NeonCyan = Color(0xFF00E5FF)
val NeonBlue = Color(0xFF2979FF)
val NeonPurple = Color(0xFFB388FF)
val NeonGreen = Color(0xFF00E676)
val NeonPink = Color(0xFFFF2E93)
val NeonAmber = Color(0xFFFFB300)
val NeonError = Color(0xFFFF5252)

enum class NeonAccent(
  val key: String,
  val labelFa: String,
  val primary: Color,
  val secondary: Color,
  val container: Color,
) {
  CYAN(
    key = "cyan",
    labelFa = "فیروزه‌ای نئونی",
    primary = NeonCyan,
    secondary = NeonBlue,
    container = Color(0xFF072B38),
  ),
  BLUE(
    key = "blue",
    labelFa = "آبی الکتریک",
    primary = NeonBlue,
    secondary = NeonCyan,
    container = Color(0xFF0B224D),
  ),
  PURPLE(
    key = "purple",
    labelFa = "بنفش کیهانی",
    primary = NeonPurple,
    secondary = NeonCyan,
    container = Color(0xFF251647),
  ),
  GREEN(
    key = "green",
    labelFa = "سبز نئونی",
    primary = NeonGreen,
    secondary = NeonCyan,
    container = Color(0xFF083320),
  ),
  PINK(
    key = "pink",
    labelFa = "صورتی سایبر",
    primary = NeonPink,
    secondary = NeonCyan,
    container = Color(0xFF3B0C27),
  ),
  AMBER(
    key = "amber",
    labelFa = "کهربایی نئونی",
    primary = NeonAmber,
    secondary = NeonPink,
    container = Color(0xFF3A2404),
  );

  companion object {
    fun fromKey(key: String?): NeonAccent = entries.firstOrNull { it.key == key } ?: CYAN
  }
}
