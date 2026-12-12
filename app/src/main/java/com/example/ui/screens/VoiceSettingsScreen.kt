package com.example.ui.screens

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Face3
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ZirakSettingsData
import com.example.model.PersianVoiceProfiles
import com.example.model.TtsDiagnostics
import com.example.model.TtsPlaybackStatus
import com.example.model.VerifiedPersianVoiceRepos
import com.example.model.VoiceGender
import com.example.model.VoiceProfile
import com.example.ui.components.StageStatusPill
import com.example.ui.components.openSystemTtsSettings
import com.example.ui.theme.NeonError
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ZirakBgDeep
import com.example.ui.theme.ZirakSurface
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSettingsScreen(
  settings: ZirakSettingsData,
  diagnostics: TtsDiagnostics,
  playbackStatus: TtsPlaybackStatus,
  previewingProfileId: String?,
  unavailableFeedback: String?,
  onBackClick: () -> Unit,
  onSelectVoiceProfile: (String) -> Unit,
  onPlaySample: (VoiceProfile) -> Unit,
  onStopPlayback: () -> Unit,
  onSpeedChange: (Float) -> Unit,
  onVolumeChange: (Float) -> Unit,
  onSelectEngine: (String) -> Unit,
  onRefreshDiagnostics: () -> Unit,
  onToggleAutoSpeak: (Boolean) -> Unit,
  onToggleAutoSend: (Boolean) -> Unit,
  onOpenDiagnostics: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val primary = MaterialTheme.colorScheme.primary
  var genderFilter by remember { mutableStateOf<VoiceGender?>(null) }
  val visibleVoices = remember(genderFilter) { PersianVoiceProfiles.byGender(genderFilter) }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        title = { Text("تنظیمات صوتی و صداهای فارسی", style = MaterialTheme.typography.titleLarge) },
        navigationIcon = {
          IconButton(
            onClick = onBackClick,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("voice_settings_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.nav_back),
            )
          }
        },
        actions = {
          IconButton(
            onClick = onRefreshDiagnostics,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "بررسی مجدد موتور صدا", tint = primary)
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
      LazyColumn(
        modifier = Modifier.widthIn(max = 640.dp).fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // 1. Real Device & Layered Persian Audio Diagnostics
        item {
          val statusColor = if (diagnostics.isPersianSupported) NeonGreen else primary
          Surface(
            modifier = Modifier.fillMaxWidth().testTag("tts_diagnostics_card"),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.2.dp, statusColor.copy(alpha = 0.50f)),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Icon(
                    imageVector =
                      if (diagnostics.isPersianSupported) Icons.Rounded.CheckCircle
                      else Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = statusColor,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("وضعیت پخش صدای فارسی", style = MaterialTheme.typography.titleMedium)
                }

                StageStatusPill(
                  text = if (diagnostics.isPersianSupported) "TTS گوشی آماده" else "صدای داخلی فعال",
                  color = statusColor,
                  isActive = true,
                )
              }

              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = diagnostics.statusNoteFa,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              if (diagnostics.activePlaybackSource.labelFa.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = "منبع پخش فعال: ${diagnostics.activePlaybackSource.labelFa}",
                  style = MaterialTheme.typography.labelMedium,
                  color = NeonGreen,
                )
              }

              if (diagnostics.activeEngineLabel.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "موتور سیستمی فعلی: ${diagnostics.activeEngineLabel}",
                  style = MaterialTheme.typography.labelSmall,
                  color = primary,
                )
              }

              if (diagnostics.installedEngines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text("موتورهای نصب‌شده روی گوشی:", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  FilterChip(
                    selected = settings.preferredTtsEnginePackage.isBlank(),
                    onClick = { onSelectEngine("") },
                    label = { Text("پیش‌فرض گوشی") },
                  )
                  diagnostics.installedEngines.forEach { engine ->
                    FilterChip(
                      selected = settings.preferredTtsEnginePackage == engine.packageName,
                      onClick = { onSelectEngine(engine.packageName) },
                      label = { Text(engine.label) },
                    )
                  }
                }
              }

              if (!diagnostics.isPersianSupported) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      val installIntent =
                        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                      runCatching { context.startActivity(installIntent) }
                        .onFailure { openSystemTtsSettings(context) }
                    },
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("install_persian_tts_data_button"),
                    shape = RoundedCornerShape(14.dp),
                  ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("نصب صدای فارسی")
                  }
                  OutlinedButton(
                    onClick = { openSystemTtsSettings(context) },
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_tts_settings_button"),
                    shape = RoundedCornerShape(14.dp),
                  ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تنظیمات TTS")
                  }
                }
              }

              Spacer(modifier = Modifier.height(10.dp))
              OutlinedButton(
                onClick = onOpenDiagnostics,
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_tts_diagnostics_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.65f)),
              ) {
                Icon(
                  imageVector = Icons.Rounded.VerifiedUser,
                  contentDescription = null,
                  tint = primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.tts_diagnostics_open_button), color = primary)
              }
            }
          }
        }

        if (unavailableFeedback != null) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = NeonError.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, NeonError.copy(alpha = 0.55f)),
            ) {
              Text(
                text = unavailableFeedback,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }

        // 2. Selectable Male & Female Voice Profiles with Sample Playback
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "انتخاب گوینده (زن و مرد) و پخش نمونه",
                style = MaterialTheme.typography.titleMedium,
                color = primary,
              )
              if (playbackStatus != TtsPlaybackStatus.IDLE) {
                OutlinedButton(
                  onClick = onStopPlayback,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(Icons.Rounded.Stop, contentDescription = "توقف پخش", tint = NeonError)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("توقف نمونه", color = NeonError)
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = genderFilter == null,
                onClick = { genderFilter = null },
                label = { Text("همه (${PersianVoiceProfiles.all.size})") },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = primary.copy(alpha = 0.22f),
                    selectedLabelColor = primary,
                  ),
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
              )
            }
          }
        }

        items(visibleVoices, key = { it.id }) { profile ->
          val isSelected = profile.id == settings.selectedVoiceProfileId
          val isLoading =
            previewingProfileId == profile.id && playbackStatus == TtsPlaybackStatus.LOADING
          val isPreviewing =
            previewingProfileId == profile.id &&
              (playbackStatus == TtsPlaybackStatus.SPEAKING || isLoading)
          val accent = if (profile.gender == VoiceGender.FEMALE) primary else NeonPurple
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable { onSelectVoiceProfile(profile.id) }
                .testTag("voice_profile_card_${profile.id}"),
            shape = RoundedCornerShape(18.dp),
            color = if (isSelected) accent.copy(alpha = 0.14f) else ZirakSurface.copy(alpha = 0.90f),
            border =
              BorderStroke(
                width = if (isSelected || isPreviewing) 1.4.dp else 0.9.dp,
                color = if (isSelected || isPreviewing) accent else MaterialTheme.colorScheme.outline,
              ),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector =
                    if (profile.gender == VoiceGender.FEMALE) Icons.Rounded.Face3
                    else Icons.Rounded.Face,
                  contentDescription = null,
                  tint = accent,
                )
              }

              Spacer(modifier = Modifier.width(12.dp))

              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = profile.labelFa,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = profile.descriptionFa,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "${profile.sourcePlatformFa} • ${profile.personaTagFa}",
                  style = MaterialTheme.typography.labelSmall,
                  color = accent.copy(alpha = 0.90f),
                )
              }

              Spacer(modifier = Modifier.width(8.dp))

              Button(
                onClick = {
                  onSelectVoiceProfile(profile.id)
                  onPlaySample(profile)
                },
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("play_sample_${profile.id}"),
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = if (isPreviewing) NeonError else accent,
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
                      if (isPreviewing) "توقف نمونه ${profile.labelFa}"
                      else "پخش نمونه ${profile.labelFa}",
                    modifier = Modifier.size(18.dp),
                  )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text =
                    when {
                      isLoading -> "آماده‌سازی"
                      isPreviewing -> "توقف"
                      else -> "نمونه"
                    },
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }
          }
        }

        // 3. Speed, Volume & Voice Chat Behavior
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ZirakSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.25f)),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("سرعت، بلندی صدا و رفتار چت صوتی", style = MaterialTheme.typography.titleMedium)
              }

              Spacer(modifier = Modifier.height(14.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("سرعت گفتار", style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = "${(settings.ttsSpeed * 100).roundToInt()}٪",
                  style = MaterialTheme.typography.labelLarge,
                  color = primary,
                )
              }
              Slider(
                value = settings.ttsSpeed,
                onValueChange = onSpeedChange,
                valueRange = 0.6f..1.6f,
                colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary),
                modifier = Modifier.testTag("tts_speed_slider"),
              )

              Spacer(modifier = Modifier.height(8.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("بلندی صدای پاسخ", style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = "${(settings.ttsVolume * 100).roundToInt()}٪",
                  style = MaterialTheme.typography.labelLarge,
                  color = primary,
                )
              }
              Slider(
                value = settings.ttsVolume,
                onValueChange = onVolumeChange,
                valueRange = 0.2f..1.0f,
                colors = SliderDefaults.colors(thumbColor = primary, activeTrackColor = primary),
                modifier = Modifier.testTag("tts_volume_slider"),
              )

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Spacer(modifier = Modifier.height(10.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("پخش خودکار پاسخ هوش مصنوعی", style = MaterialTheme.typography.bodyLarge)
                  Text(
                    "خواندن فوری پاسخ پس از دریافت از مدل",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = settings.autoSpeakVoiceReplies,
                  onCheckedChange = onToggleAutoSpeak,
                )
              }

              Spacer(modifier = Modifier.height(10.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("ارسال خودکار متن گفتار", style = MaterialTheme.typography.bodyLarge)
                  Text(
                    "ارسال خودکار به مدل بلافاصله پس از پایان صحبت",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Switch(
                  checked = settings.autoSendVoiceTranscript,
                  onCheckedChange = onToggleAutoSend,
                )
              }
            }
          }
        }

        // 4. Optional Open-Source Persian TTS Engines
        item {
          Text(
            text = "موتورهای متن‌باز فارسی (اختیاری)",
            style = MaterialTheme.typography.titleMedium,
            color = NeonPurple,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "در صورت نبود صدای فارسی روی گوشی، می‌توانید موتورهای معتبر زیر را جداگانه نصب کنید:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        items(VerifiedPersianVoiceRepos.engines, key = { it.name }) { repo ->
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = ZirakSurface.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.30f)),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = repo.name,
                  style = MaterialTheme.typography.titleMedium,
                  modifier = Modifier.weight(1f),
                )
                StageStatusPill(text = repo.license, color = NeonPurple, isActive = false)
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "سازنده: ${repo.creator} • بستر: ${repo.sourcePlatform} • حجم: ${repo.estimatedSize}",
                style = MaterialTheme.typography.labelSmall,
                color = primary,
              )
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = repo.descriptionFa,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(modifier = Modifier.height(8.dp))
              OutlinedButton(
                onClick = {
                  runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, repo.repoUrl.toUri()))
                  }
                },
                modifier = Modifier.minimumInteractiveComponentSize(),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  Icons.AutoMirrored.Rounded.OpenInNew,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("مشاهده صفحه رسمی (${repo.sourcePlatform})")
              }
            }
          }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
      }
    }
  }
}
