package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Face3
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.data.ZirakSettingsData
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsDiagnostics
import com.example.model.TtsPlaybackStatus
import com.example.model.VerifiedPersianVoiceRepos
import com.example.model.VoiceGender
import com.example.model.VoiceProfile
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import com.example.ui.theme.ZirakSurfaceElevated
import kotlin.math.roundToInt

fun openSystemTtsSettings(context: Context) {
  val candidates =
    listOf(
      Intent("com.android.settings.TTS_SETTINGS"),
      Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
      Intent(Settings.ACTION_SETTINGS),
    )
  for (intent in candidates) {
    if (runCatching { context.startActivity(intent) }.isSuccess) {
      return
    }
  }
}

@Composable
fun VoiceModelMenuTriggerButton(
  selectedProfile: VoiceProfile,
  accentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("voice_model_menu_trigger"),
    shape = RoundedCornerShape(14.dp),
    color = accentColor.copy(alpha = 0.14f),
    border = BorderStroke(1.1.dp, accentColor.copy(alpha = 0.60f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.RecordVoiceOver,
        contentDescription = "منوی انتخاب مدل صدا و گوینده",
        tint = accentColor,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "${selectedProfile.speakerNameFa} (${selectedProfile.gender.labelFa})",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceModelMenuSheet(
  settings: ZirakSettingsData,
  diagnostics: TtsDiagnostics,
  playbackStatus: TtsPlaybackStatus,
  previewingProfileId: String?,
  unavailableFeedback: String?,
  onSelectVoiceProfile: (String) -> Unit,
  onTogglePreview: (VoiceProfile) -> Unit,
  onStopPlayback: () -> Unit,
  onSpeedChange: (Float) -> Unit,
  onVolumeChange: (Float) -> Unit,
  onSelectEngine: (String) -> Unit,
  onOpenFullVoiceSettings: () -> Unit,
  onClearFeedback: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  var genderFilter by remember { mutableStateOf<VoiceGender?>(null) }
  var showFreePlatforms by remember { mutableStateOf(false) }

  val filteredVoices = remember(genderFilter) { PersianVoiceProfiles.byGender(genderFilter) }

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
          .testTag("voice_model_menu_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Box(
            modifier =
              Modifier.size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(primary, secondary))),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.RecordVoiceOver,
              contentDescription = null,
              tint = ZirakBgDeep,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text("انتخاب مدل صدا و پیش‌نمایش", style = MaterialTheme.typography.titleLarge)
            val sourceSummary =
              diagnostics.activePlaybackSource.labelFa.ifBlank {
                if (diagnostics.isPersianSupported) diagnostics.activeEngineLabel.ifBlank { "TTS سیستم" }
                else "صدای فارسی داخلی برنامه"
              }
            Text(
              text = "منبع فعال: $sourceSummary",
              style = MaterialTheme.typography.labelSmall,
              color = if (diagnostics.isPersianSupported) NeonGreen else primary,
            )
          }
        }

        if (playbackStatus != TtsPlaybackStatus.IDLE) {
          OutlinedButton(
            onClick = onStopPlayback,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("voice_menu_stop_all"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Rounded.Stop, contentDescription = "توقف پخش", tint = NeonError)
          }
        }
      }

      // Honest layered Persian voice notice when device TTS lacks fa-IR
      if (diagnostics.isInitialized && !diagnostics.isPersianSupported) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = primary.copy(alpha = 0.10f),
          border = BorderStroke(1.dp, primary.copy(alpha = 0.40f)),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = primary)
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  "بسته فارسی روی TTS گوشی یافت نشد؛ اما صدای ابری فارسی (Gemini) و صدای آفلاین هر ۸ گوینده درون برنامه فعال است. در صورت نیاز می‌توانید TTS گوشی را نیز فعال کنید.",
                style = MaterialTheme.typography.bodySmall,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { openSystemTtsSettings(context) },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تنظیمات TTS گوشی", maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              TextButton(onClick = { showFreePlatforms = !showFreePlatforms }) {
                Text("پلتفرم‌های رایگان")
              }
            }
          }
        }
      }

      if (unavailableFeedback != null) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = NeonError.copy(alpha = 0.12f),
          border = BorderStroke(0.9.dp, NeonError.copy(alpha = 0.45f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(unavailableFeedback, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onClearFeedback) { Text("باشه") }
          }
        }
      }

      // Gender filter chips (All / Female / Male)
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = genderFilter == null,
          onClick = { genderFilter = null },
          label = { Text("همه صداها (${PersianVoiceProfiles.all.size})") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = primary.copy(alpha = 0.22f),
              selectedLabelColor = primary,
            ),
          modifier = Modifier.testTag("voice_filter_all"),
        )
        FilterChip(
          selected = genderFilter == VoiceGender.FEMALE,
          onClick = { genderFilter = VoiceGender.FEMALE },
          leadingIcon = {
            Icon(Icons.Rounded.Face3, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text("صدای زنانه (${PersianVoiceProfiles.femaleVoices.size})") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = primary.copy(alpha = 0.22f),
              selectedLabelColor = primary,
            ),
          modifier = Modifier.testTag("voice_filter_female"),
        )
        FilterChip(
          selected = genderFilter == VoiceGender.MALE,
          onClick = { genderFilter = VoiceGender.MALE },
          leadingIcon = {
            Icon(Icons.Rounded.Face, contentDescription = null, modifier = Modifier.size(16.dp))
          },
          label = { Text("صدای مردانه (${PersianVoiceProfiles.maleVoices.size})") },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = NeonPurple.copy(alpha = 0.22f),
              selectedLabelColor = NeonPurple,
            ),
          modifier = Modifier.testTag("voice_filter_male"),
        )
      }

      // Voice speaker cards with preview button
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        filteredVoices.forEach { profile ->
          val isSelected = profile.id == settings.selectedVoiceProfileId
          val isLoading =
            previewingProfileId == profile.id && playbackStatus == TtsPlaybackStatus.LOADING
          val isPreviewing =
            previewingProfileId == profile.id &&
              (playbackStatus == TtsPlaybackStatus.SPEAKING || isLoading)
          val voiceAccent = if (profile.gender == VoiceGender.FEMALE) primary else NeonPurple

          VoiceMenuSpeakerCard(
            profile = profile,
            isSelected = isSelected,
            isPreviewing = isPreviewing,
            isLoading = isLoading,
            animateWave = settings.lightAnimationsEnabled,
            accentColor = voiceAccent,
            onSelect = { onSelectVoiceProfile(profile.id) },
            onTogglePreview = {
              onSelectVoiceProfile(profile.id)
              onTogglePreview(profile)
            },
          )
        }
      }

      // Quick Speed & Volume sliders
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ZirakSurfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("سرعت گوینده", style = MaterialTheme.typography.labelLarge)
            }
            Text("${(settings.ttsSpeed * 100).roundToInt()}٪", color = primary, style = MaterialTheme.typography.labelLarge)
          }
          Slider(
            value = settings.ttsSpeed,
            onValueChange = onSpeedChange,
            valueRange = 0.6f..1.6f,
            colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("بلندی پیش‌نمایش و پاسخ", style = MaterialTheme.typography.labelLarge)
            Text("${(settings.ttsVolume * 100).roundToInt()}٪", color = primary, style = MaterialTheme.typography.labelLarge)
          }
          Slider(
            value = settings.ttsVolume,
            onValueChange = onVolumeChange,
            valueRange = 0.2f..1.0f,
            colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary),
          )

          if (diagnostics.installedEngines.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text("موتور TTS فعال:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FilterChip(
                selected = settings.preferredTtsEnginePackage.isBlank(),
                onClick = { onSelectEngine("") },
                label = { Text("پیش‌فرض") },
              )
              diagnostics.installedEngines.forEach { eng ->
                FilterChip(
                  selected = settings.preferredTtsEnginePackage == eng.packageName,
                  onClick = { onSelectEngine(eng.packageName) },
                  label = { Text(eng.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
              }
            }
          }
        }
      }

      // Free / Open-Source Persian voice platforms section (expandable)
      AnimatedVisibility(visible = showFreePlatforms) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "منابع رایگان صداهای فارسی (خارج از APK)",
            style = MaterialTheme.typography.labelLarge,
            color = NeonPurple,
          )
          VerifiedPersianVoiceRepos.engines.forEach { repo ->
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(14.dp),
              color = ZirakBgDeep.copy(alpha = 0.85f),
              border = BorderStroke(0.9.dp, NeonPurple.copy(alpha = 0.35f)),
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(repo.name, style = MaterialTheme.typography.labelLarge)
                  Text(
                    "${repo.sourcePlatform} • ${repo.license}",
                    style = MaterialTheme.typography.labelSmall,
                    color = primary,
                  )
                }
                OutlinedButton(
                  onClick = {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, repo.repoUrl.toUri()))
                    }
                  },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Icon(
                    Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                  )
                }
              }
            }
          }
        }
      }

      // Bottom CTA row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenFullVoiceSettings()
          },
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("تنظیمات کامل و منابع", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
          onClick = onDismiss,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("voice_menu_done_button"),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = primary),
        ) {
          Text("تایید و بستن", color = ZirakBgDeep, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun VoiceMenuSpeakerCard(
  profile: VoiceProfile,
  isSelected: Boolean,
  isPreviewing: Boolean,
  isLoading: Boolean,
  animateWave: Boolean,
  accentColor: Color,
  onSelect: () -> Unit,
  onTogglePreview: () -> Unit,
) {
  Surface(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onSelect)
        .testTag("voice_menu_card_${profile.id}"),
    shape = RoundedCornerShape(16.dp),
    color = if (isSelected) accentColor.copy(alpha = 0.14f) else ZirakSurfaceElevated.copy(alpha = 0.72f),
    border =
      BorderStroke(
        width = if (isSelected || isPreviewing) 1.4.dp else 0.9.dp,
        color = if (isSelected || isPreviewing) accentColor else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            if (profile.gender == VoiceGender.FEMALE) Icons.Rounded.Face3 else Icons.Rounded.Face,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(22.dp),
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = profile.labelFa,
            style = MaterialTheme.typography.titleSmall,
            color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (isSelected) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = "انتخاب‌شده",
              tint = accentColor,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        Text(
          text = profile.descriptionFa,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "${profile.personaTagFa} • زیروبم ${profile.pitchMultiplier}×",
            style = MaterialTheme.typography.labelSmall,
            color = accentColor.copy(alpha = 0.90f),
          )
          if (isPreviewing) {
            MiniSpeakingWaveIndicator(color = accentColor, animate = animateWave)
          }
        }
      }

      Spacer(modifier = Modifier.width(8.dp))

      Button(
        onClick = onTogglePreview,
        modifier =
          Modifier.minimumInteractiveComponentSize().testTag("voice_menu_preview_${profile.id}"),
        shape = RoundedCornerShape(12.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = if (isPreviewing) NeonError else accentColor,
            contentColor = ZirakBgDeep,
          ),
      ) {
        if (isLoading) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = ZirakBgDeep,
          )
        } else {
          Icon(
            imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            contentDescription =
              if (isPreviewing) "توقف پیش‌نمایش" else "پخش پیش‌نمایش ${profile.speakerNameFa}",
            modifier = Modifier.size(18.dp),
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text =
            when {
              isLoading -> "آماده‌سازی"
              isPreviewing -> "توقف"
              else -> "پخش"
            },
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun MiniSpeakingWaveIndicator(
  color: Color,
  animate: Boolean,
) {
  val phase =
    if (animate) {
      val transition = rememberInfiniteTransition(label = "voice_preview_wave")
      val value by
        transition.animateFloat(
          initialValue = 0.25f,
          targetValue = 1f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(360, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "bar_height",
        )
      value
    } else {
      0.75f
    }

  Row(
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.height(14.dp),
  ) {
    listOf(0.55f, 1.0f, 0.70f).forEachIndexed { idx, factor ->
      val h = (4f + 10f * factor * if (idx % 2 == 0) phase else (1.25f - phase)).coerceIn(4f, 14f)
      Box(
        modifier =
          Modifier.width(3.dp)
            .height(h.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(color)
      )
    }
  }
}
