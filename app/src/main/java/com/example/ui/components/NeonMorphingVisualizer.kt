package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class VisualizerVoiceState(val labelFa: String) {
  IDLE("آماده شنیدن صدای شما"),
  LISTENING("در حال گوش دادن..."),
  THINKING("در حال پردازش پاسخ..."),
  SPEAKING("در حال خواندن پاسخ..."),
}

enum class NeonVisualizerStyle(val key: String, val labelFa: String) {
  WAVE_BLOB("wave_blob", "حباب موج‌دار"),
  RADIAL_SPECTRUM("radial_spectrum", "طیف نئونی"),
  ORBITAL_FLUX("orbital_flux", "مدار پلاسما"),
}

@Composable
fun NeonMorphingVisualizer(
  voiceState: VisualizerVoiceState,
  audioLevel: Float,
  style: NeonVisualizerStyle,
  primaryColor: Color,
  secondaryColor: Color,
  tertiaryColor: Color,
  animate: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "neon_visualizer")

  val continuousPhase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis =
                when (voiceState) {
                  VisualizerVoiceState.LISTENING -> 2600
                  VisualizerVoiceState.THINKING -> 1900
                  VisualizerVoiceState.SPEAKING -> 2200
                  VisualizerVoiceState.IDLE -> 5400
                },
              easing = LinearEasing,
            ),
          repeatMode = RepeatMode.Restart,
        ),
      label = "visualizer_phase",
    )

  val breathingPulse by
    transition.animateFloat(
      initialValue = 0.88f,
      targetValue = 1.08f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "visualizer_breath",
    )

  val effectiveRawLevel =
    when (voiceState) {
      VisualizerVoiceState.LISTENING -> audioLevel.coerceIn(0.05f, 1f)
      VisualizerVoiceState.SPEAKING -> (0.34f + 0.26f * sin(continuousPhase * 3f)).coerceIn(0.12f, 0.85f)
      VisualizerVoiceState.THINKING -> 0.30f
      VisualizerVoiceState.IDLE -> 0.06f
    }

  val smoothedLevel by
    animateFloatAsState(
      targetValue = effectiveRawLevel,
      animationSpec =
        spring(
          dampingRatio = 0.55f,
          stiffness = Spring.StiffnessMediumLow,
        ),
      label = "visualizer_rms_spring",
    )

  val activePrimary =
    when (voiceState) {
      VisualizerVoiceState.LISTENING -> primaryColor
      VisualizerVoiceState.SPEAKING -> tertiaryColor
      VisualizerVoiceState.THINKING -> secondaryColor
      VisualizerVoiceState.IDLE -> primaryColor
    }

  val phase = if (animate) continuousPhase else 0.7f
  val pulse = if (animate) breathingPulse else 1f

  Box(
    modifier =
      modifier
        .clip(CircleShape)
        .minimumInteractiveComponentSize()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onClick,
        )
        .testTag("visualizer_main_orb"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val maxRadius = size.minDimension * 0.46f

      // Ambient reactive neon aura
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                activePrimary.copy(alpha = (0.16f + smoothedLevel * 0.34f).coerceIn(0f, 0.55f)),
                secondaryColor.copy(alpha = (0.08f + smoothedLevel * 0.16f).coerceIn(0f, 0.30f)),
                Color.Transparent,
              ),
            center = center,
            radius = maxRadius * (0.95f + smoothedLevel * 0.22f),
          ),
        center = center,
        radius = maxRadius * (0.95f + smoothedLevel * 0.22f),
      )

      when (style) {
        NeonVisualizerStyle.WAVE_BLOB ->
          drawMorphingWaveBlob(
            center = center,
            maxRadius = maxRadius,
            level = smoothedLevel,
            phase = phase,
            pulse = pulse,
            primary = activePrimary,
            secondary = secondaryColor,
          )
        NeonVisualizerStyle.RADIAL_SPECTRUM ->
          drawRadialNeonSpectrum(
            center = center,
            maxRadius = maxRadius,
            level = smoothedLevel,
            phase = phase,
            primary = activePrimary,
            secondary = secondaryColor,
          )
        NeonVisualizerStyle.ORBITAL_FLUX ->
          drawOrbitalPlasmaFlux(
            center = center,
            maxRadius = maxRadius,
            level = smoothedLevel,
            phase = phase,
            primary = activePrimary,
            secondary = secondaryColor,
            tertiary = tertiaryColor,
          )
      }
    }

    // Center interactive icon badge
    val centerIcon =
      when (voiceState) {
        VisualizerVoiceState.IDLE -> Icons.Rounded.Mic
        VisualizerVoiceState.LISTENING -> Icons.Rounded.GraphicEq
        VisualizerVoiceState.THINKING -> Icons.Rounded.Psychology
        VisualizerVoiceState.SPEAKING -> Icons.Rounded.RecordVoiceOver
      }

    Icon(
      imageVector = centerIcon,
      contentDescription = voiceState.labelFa,
      tint = Color.White.copy(alpha = 0.94f),
      modifier = Modifier.size(38.dp),
    )
  }
}

private fun DrawScope.drawMorphingWaveBlob(
  center: Offset,
  maxRadius: Float,
  level: Float,
  phase: Float,
  pulse: Float,
  primary: Color,
  secondary: Color,
) {
  val baseRadius = maxRadius * (0.56f + level * 0.12f) * (0.96f + (pulse - 1f) * 0.25f)
  val amp = maxRadius * (0.05f + level * 0.24f)

  val outerPath =
    buildPolarMorphPath(
      center = center,
      baseRadius = baseRadius,
      amplitude = amp,
      phase = phase,
      harmonics = 3,
    )
  val innerPath =
    buildPolarMorphPath(
      center = center,
      baseRadius = baseRadius * 0.80f,
      amplitude = amp * 0.72f,
      phase = -phase * 1.35f,
      harmonics = 4,
    )

  // Soft bloom stroke
  drawPath(
    path = outerPath,
    brush = Brush.sweepGradient(listOf(primary, secondary, primary), center = center),
    alpha = 0.24f + level * 0.25f,
    style = Stroke(width = 14.dp.toPx()),
  )
  // Translucent neon plasma interior
  drawPath(
    path = outerPath,
    brush =
      Brush.radialGradient(
        colors = listOf(primary.copy(alpha = 0.34f + level * 0.22f), secondary.copy(alpha = 0.12f)),
        center = center,
        radius = baseRadius + amp,
      ),
  )
  // Crisp outer morphing neon ring
  drawPath(
    path = outerPath,
    brush = Brush.sweepGradient(listOf(primary, secondary, primary), center = center),
    style = Stroke(width = 2.6.dp.toPx()),
  )
  // Counter-rotating inner harmonic ribbon
  drawPath(
    path = innerPath,
    brush = Brush.sweepGradient(listOf(secondary, primary, secondary), center = center),
    alpha = 0.78f,
    style = Stroke(width = 1.8.dp.toPx()),
  )
}

private fun DrawScope.drawRadialNeonSpectrum(
  center: Offset,
  maxRadius: Float,
  level: Float,
  phase: Float,
  primary: Color,
  secondary: Color,
) {
  val barCount = 48
  val innerRing = maxRadius * (0.46f + level * 0.06f)
  val maxBarExtra = maxRadius * (0.14f + level * 0.38f)

  drawCircle(
    brush = Brush.radialGradient(listOf(primary.copy(alpha = 0.28f), secondary.copy(alpha = 0.08f))),
    radius = innerRing,
    center = center,
  )
  drawCircle(
    brush = Brush.sweepGradient(listOf(primary, secondary, primary), center = center),
    radius = innerRing,
    center = center,
    style = Stroke(width = 2.2.dp.toPx()),
  )

  for (i in 0 until barCount) {
    val angle = (2.0 * PI * i / barCount).toFloat()
    val harmonic =
      0.5f +
        0.30f * sin(angle * 4f + phase * 2f) +
        0.20f * cos(angle * 7f - phase * 1.5f)
    val barLen = maxBarExtra * harmonic.coerceIn(0.18f, 1.15f)
    val start =
      Offset(
        x = center.x + cos(angle) * (innerRing + 5.dp.toPx()),
        y = center.y + sin(angle) * (innerRing + 5.dp.toPx()),
      )
    val end =
      Offset(
        x = center.x + cos(angle) * (innerRing + 5.dp.toPx() + barLen),
        y = center.y + sin(angle) * (innerRing + 5.dp.toPx() + barLen),
      )
    val barColor = if (i % 2 == 0) primary else secondary
    drawLine(
      color = barColor.copy(alpha = (0.52f + level * 0.45f).coerceIn(0f, 1f)),
      start = start,
      end = end,
      strokeWidth = 3.dp.toPx(),
      cap = StrokeCap.Round,
    )
    drawCircle(
      color = barColor.copy(alpha = 0.9f),
      radius = 2.dp.toPx(),
      center = end,
    )
  }
}

private fun DrawScope.drawOrbitalPlasmaFlux(
  center: Offset,
  maxRadius: Float,
  level: Float,
  phase: Float,
  primary: Color,
  secondary: Color,
  tertiary: Color,
) {
  val coreRadius = maxRadius * (0.38f + level * 0.09f)
  drawCircle(
    brush = Brush.radialGradient(listOf(primary.copy(alpha = 0.40f), Color.Transparent)),
    radius = coreRadius * 1.3f,
    center = center,
  )

  val colors = listOf(primary, secondary, tertiary)
  for (ringIdx in 0 until 3) {
    val offsetPhase = phase + ringIdx * (2.0 * PI / 3.0).toFloat()
    val rx = maxRadius * (0.58f + level * 0.22f + ringIdx * 0.05f)
    val ry = maxRadius * (0.44f + level * 0.14f)
    val path = Path()
    val steps = 64
    for (i in 0..steps) {
      val t = (2.0 * PI * i / steps).toFloat()
      val wobble = 1f + (0.06f + level * 0.18f) * sin(t * 3f + offsetPhase * 2f)
      val lx = rx * wobble * cos(t)
      val ly = ry * wobble * sin(t)
      val rot = offsetPhase * 0.65f
      val px = center.x + lx * cos(rot) - ly * sin(rot)
      val py = center.y + lx * sin(rot) + ly * cos(rot)
      if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(
      path = path,
      color = colors[ringIdx].copy(alpha = 0.25f + level * 0.25f),
      style = Stroke(width = 7.dp.toPx()),
    )
    drawPath(
      path = path,
      color = colors[ringIdx].copy(alpha = 0.90f),
      style = Stroke(width = 2.2.dp.toPx()),
    )
  }
}

private fun buildPolarMorphPath(
  center: Offset,
  baseRadius: Float,
  amplitude: Float,
  phase: Float,
  harmonics: Int,
): Path {
  val pointsCount = 72
  val points = ArrayList<Offset>(pointsCount)
  for (i in 0 until pointsCount) {
    val angle = (2.0 * PI * i / pointsCount).toFloat()
    val wave =
      0.52f * sin(angle * harmonics + phase) +
        0.31f * cos(angle * (harmonics + 2) - phase * 1.4f) +
        0.17f * sin(angle * (harmonics + 5) + phase * 2.1f)
    val r = baseRadius + amplitude * wave
    points.add(Offset(center.x + r * cos(angle), center.y + r * sin(angle)))
  }

  val path = Path()
  if (points.isEmpty()) return path
  val startMid = Offset((points.last().x + points.first().x) / 2f, (points.last().y + points.first().y) / 2f)
  path.moveTo(startMid.x, startMid.y)
  for (i in points.indices) {
    val current = points[i]
    val next = points[(i + 1) % points.size]
    val mid = Offset((current.x + next.x) / 2f, (current.y + next.y) / 2f)
    path.quadraticTo(current.x, current.y, mid.x, mid.y)
  }
  path.close()
  return path
}
