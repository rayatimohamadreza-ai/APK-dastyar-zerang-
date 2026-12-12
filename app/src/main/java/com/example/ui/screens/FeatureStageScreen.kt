package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantSection
import com.example.model.AssistantSectionId
import com.example.ui.components.StageStatusPill
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureStageScreen(
  section: AssistantSection,
  voiceReadyHighlight: Boolean,
  lightAnimationsEnabled: Boolean,
  bottomBarPadding: Dp,
  hasBottomBar: Boolean,
  onBackClick: () -> Unit,
  onOpenSettingsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val contentInsets =
    if (hasBottomBar) {
      WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    } else {
      WindowInsets.safeDrawing
    }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets = contentInsets,
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(section.titleRes),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("feature_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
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
      Column(
        modifier =
          Modifier.widthIn(max = 600.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
              start = 20.dp,
              end = 20.dp,
              top = 12.dp,
              bottom = if (hasBottomBar) bottomBarPadding + 32.dp else 20.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (section.id == AssistantSectionId.VOICE_CHAT) {
          VoiceReadyNeonHaloCard(
            accentColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.secondary,
            highlightedFromFab = voiceReadyHighlight,
            animate = lightAnimationsEnabled,
            icon = section.icon,
          )
        }

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(24.dp),
          color = ZirakSurface.copy(alpha = 0.90f),
          border = BorderStroke(1.2.dp, section.neonColor.copy(alpha = 0.45f)),
        ) {
          Column(modifier = Modifier.padding(20.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(section.neonColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = section.icon,
                  contentDescription = stringResource(section.titleRes),
                  tint = section.neonColor,
                  modifier = Modifier.size(30.dp),
                )
              }

              StageStatusPill(
                text = "برنامه‌ریزی‌شده برای مرحله ${section.stageNumber} از ۶",
                color = section.neonColor,
                isActive = false,
              )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
              text = stringResource(section.titleRes),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
              text = stringResource(section.descRes),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = section.neonColor.copy(alpha = 0.08f),
              border = BorderStroke(0.8.dp, section.neonColor.copy(alpha = 0.25f)),
            ) {
              Text(
                text =
                  "در مرحله اول، اسکلت طراحی، ناوبری و تنظیمات پایه ساخته شده است. قابلیت‌های واقعی این بخش طبق نقشه راه در مرحله ${section.stageNumber} فعال و تست می‌شوند.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(22.dp),
          color = ZirakSurface.copy(alpha = 0.88f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "قابلیت‌های طراحی‌شده برای این بخش",
              style = MaterialTheme.typography.titleMedium,
              color = section.neonColor,
            )

            section.plannedCapabilities.forEach { capability ->
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircleOutline,
                  contentDescription = null,
                  tint = section.neonColor,
                  modifier = Modifier.padding(top = 2.dp).size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = capability,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Button(
            onClick = onBackClick,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("back_home_button"),
            shape = RoundedCornerShape(16.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = section.neonColor,
                contentColor = ZirakBgDeep,
              ),
          ) {
            Text(text = "بازگشت به خانه", style = MaterialTheme.typography.labelLarge)
          }

          OutlinedButton(
            onClick = onOpenSettingsClick,
            modifier =
              Modifier.weight(1f).minimumInteractiveComponentSize().testTag("goto_settings_button"),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, section.neonColor.copy(alpha = 0.6f)),
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = null,
              tint = section.neonColor,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.section_settings_title),
              style = MaterialTheme.typography.labelLarge,
              color = section.neonColor,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun VoiceReadyNeonHaloCard(
  accentColor: Color,
  secondaryColor: Color,
  highlightedFromFab: Boolean,
  animate: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
  val waveProgress =
    if (animate) {
      val transition = rememberInfiniteTransition(label = "voice_ready_halo")
      val value by
        transition.animateFloat(
          initialValue = 0.35f,
          targetValue = 1.0f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "voice_halo_wave",
        )
      value
    } else {
      0.75f
    }

  Surface(
    modifier = Modifier.fillMaxWidth().testTag("voice_ready_halo_card"),
    shape = RoundedCornerShape(24.dp),
    color = ZirakSurface.copy(alpha = 0.92f),
    border =
      BorderStroke(
        width = if (highlightedFromFab) 1.5.dp else 1.dp,
        brush = Brush.horizontalGradient(listOf(accentColor, secondaryColor)),
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier =
          Modifier.size(116.dp)
            .drawBehind {
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        accentColor.copy(alpha = 0.32f * waveProgress),
                        secondaryColor.copy(alpha = 0.14f * waveProgress),
                        Color.Transparent,
                      )
                  ),
                radius = size.minDimension * 0.52f,
              )
              drawCircle(
                color = accentColor.copy(alpha = 0.55f * waveProgress),
                radius = size.minDimension * (0.36f + 0.10f * waveProgress),
                style = Stroke(width = 1.8.dp.toPx()),
              )
              drawCircle(
                color = secondaryColor.copy(alpha = 0.35f),
                radius = size.minDimension * 0.44f,
                style = Stroke(width = 1.2.dp.toPx()),
              )
            },
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier.size(68.dp)
              .clip(CircleShape)
              .background(Brush.linearGradient(listOf(accentColor, secondaryColor))),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = stringResource(R.string.voice_ready_badge),
            tint = ZirakBgDeep,
            modifier = Modifier.size(34.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      StageStatusPill(
        text = stringResource(R.string.voice_ready_badge),
        color = accentColor,
        isActive = true,
      )

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text =
          if (highlightedFromFab) {
            "مسیر سریع صوتی آماده است؛ موتور تشخیص گفتار و پاسخ صوتی فارسی در مرحله ۳ به این دکمه متصل می‌شود."
          } else {
            "دستیار صوتی آماده اتصال به موتور گفتار و پخش فارسی در مرحله ۳."
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
