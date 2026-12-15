package com.example

import android.media.AudioManager
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.example.audio.DeviceTtsEnvironmentHelper
import com.example.audio.LiveConversationCoordinator
import com.example.audio.PersianSttManager
import com.example.audio.PersianTtsManager
import com.example.audio.TtsDiagnosticsRecorder
import com.example.audio.WavAudioUtils
import com.example.data.AiRepository
import com.example.data.ZirakSettingsData
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.ConversationSessionSummary
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.ZirakDatabase
import com.example.data.remote.AiProviderClient
import com.example.data.remote.PromptMessagePayload
import com.example.files.ImageStorageManager
import com.example.model.AiEngineMode
import com.example.model.AiProviderType
import com.example.model.AssistantSectionId
import com.example.model.BuiltInGeminiCatalog
import com.example.model.ChatGroundingPayload
import com.example.model.FeatureStageRoute
import com.example.model.ImageAspectRatio
import com.example.model.ImagePromptBuilder
import com.example.model.ImageStylePreset
import com.example.model.KeylessPublicCatalog
import com.example.model.MediaAction
import com.example.model.ModelCategory
import com.example.model.ParsedPhoneCommand
import com.example.model.PersianPromptLibraryCatalog
import com.example.model.PersianResponseSpeedMode
import com.example.model.PersianVoiceProfiles
import com.example.model.PhoneCommandParser
import com.example.model.PhoneCommandTab
import com.example.model.PromptCategory
import com.example.model.PromptTemplateItem
import com.example.model.TtsDiagnosticCategory
import com.example.model.TtsDiagnosticsRoute
import com.example.model.TtsPlaybackStatus
import com.example.model.TtsRuntimeTelemetry
import com.example.model.TtsSelfTestPhase
import com.example.model.TtsSelfTestReport
import com.example.model.VerifiedPersianVoiceRepos
import com.example.model.VoiceGender
import com.example.model.VoicePlaybackSource
import com.example.model.WakeWordMatcher
import com.example.model.WakeWordMode
import com.example.model.WebGroundingSource
import com.example.model.ZirakSectionsCatalog
import com.example.security.BackupConversation
import com.example.security.BackupMemoryFact
import com.example.security.BackupMessage
import com.example.security.EncryptedBackupManager
import com.example.security.KeystoreCryptoManager
import com.example.security.ZirakBackupPayload
import com.example.ui.viewmodel.TextChatViewModel
import com.example.security.ZirakEncryptedEnvelope
import com.example.service.ZirakTtsService
import com.example.ui.components.BottomNavTab
import com.example.ui.components.NeonVisualizerStyle
import com.example.ui.components.VisualizerVoiceState
import com.example.ui.theme.NeonAccent
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.LiveTalkUiState
import com.example.ui.viewmodel.VoiceChatUiState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun catalog_containsAllSevenSections() {
    val sections = ZirakSectionsCatalog.allSections
    assertEquals(7, sections.size)
    assertEquals(
      setOf(
        AssistantSectionId.TEXT_CHAT,
        AssistantSectionId.VOICE_CHAT,
        AssistantSectionId.LIVE_TALK,
        AssistantSectionId.IMAGE_GENERATOR,
        AssistantSectionId.PHONE_COMMANDS,
        AssistantSectionId.HISTORY,
        AssistantSectionId.SETTINGS,
      ),
      sections.map { it.id }.toSet(),
    )
  }

  @Test
  fun catalog_marksAllStageOneToSixSectionsReady() {
    assertTrue(ZirakSectionsCatalog.allSections.all { it.isReady })
  }

  @Test
  fun neonAccent_resolvesKeySafelyWithFallback() {
    assertEquals(6, NeonAccent.entries.size)
    assertEquals(NeonAccent.BLUE, NeonAccent.fromKey("blue"))
    assertEquals(NeonAccent.PURPLE, NeonAccent.fromKey("purple"))
    assertEquals(NeonAccent.GREEN, NeonAccent.fromKey("green"))
    assertEquals(NeonAccent.PINK, NeonAccent.fromKey("pink"))
    assertEquals(NeonAccent.AMBER, NeonAccent.fromKey("amber"))
    assertEquals(NeonAccent.CYAN, NeonAccent.fromKey("unknown_key"))
    assertEquals(NeonAccent.CYAN, NeonAccent.fromKey(null))
    assertEquals(6, NeonAccent.entries.map { it.key }.toSet().size)
    assertTrue(NeonAccent.entries.all { it.labelFa.isNotBlank() })
  }

  @Test
  fun homeViewModel_exposesOfflineStageSixState() {
    val viewModel = HomeViewModel()
    val state = viewModel.uiState.value
    assertTrue(state.isOfflineReady)
    assertEquals("نسخه ۱.۰", state.currentStageLabel)
    assertEquals(7, state.sections.size)
  }

  @Test
  fun bottomNav_and_voiceFabRoute_areConsistent() {
    assertEquals(5, BottomNavTab.entries.size)
    val defaultRoute = FeatureStageRoute(AssistantSectionId.VOICE_CHAT.name)
    assertFalse(defaultRoute.voiceReadyHighlight)
    val fabRoute =
      FeatureStageRoute(AssistantSectionId.VOICE_CHAT.name, voiceReadyHighlight = true)
    assertTrue(fabRoute.voiceReadyHighlight)
    assertEquals(AssistantSectionId.VOICE_CHAT, AssistantSectionId.fromName(fabRoute.sectionId))
  }

  @Test
  fun aiProviderAndClassifier_categorizeAccurately() {
    assertEquals(ModelCategory.CODING, AiProviderClient.classifyModel("qwen-2.5-coder-32b", false))
    assertEquals(ModelCategory.REASONING, AiProviderClient.classifyModel("deepseek-r1:free", false))
    assertEquals(ModelCategory.VISION, AiProviderClient.classifyModel("pixtral-12b", true))
    assertEquals(ModelCategory.CHAT, AiProviderClient.classifyModel("llama-3.3-70b", false))
    assertEquals(AiProviderType.GEMINI, AiProviderType.fromId("gemini"))
    assertFalse(AiProviderType.DEEPSEEK.hasOfficialFreeTier)
    assertTrue(AiProviderType.OPENROUTER.hasOfficialFreeTier)
  }

  @Test
  fun endpointUrlValidation_enforcesHttpsOrLocalLanOnly() {
    assertEquals(
      "https://api.openai.com/v1",
      AiProviderClient.validateEndpointUrl(" https://api.openai.com/v1/ "),
    )
    assertEquals(
      "http://localhost:11434/v1",
      AiProviderClient.validateEndpointUrl("http://localhost:11434/v1/"),
    )
    assertEquals(
      "http://192.168.1.25:1234/v1",
      AiProviderClient.validateEndpointUrl("http://192.168.1.25:1234/v1"),
    )
    assertNull(AiProviderClient.validateEndpointUrl("http://example.com/v1"))
    assertNull(AiProviderClient.validateEndpointUrl(""))
  }

  @Test
  fun memoryAndKeyMasking_behaveSafely() {
    assertEquals("sk-a••••9f2z", KeystoreCryptoManager.maskKey("sk-abc123459f2z"))
    assertEquals("••••", KeystoreCryptoManager.maskKey("1234"))
    assertNotNull(AiRepository.detectMemoryCandidate("من برنامه‌نویس اندروید هستم"))
    assertNull(AiRepository.detectMemoryCandidate("سلام خوبی؟"))
    assertEquals(
      ModelCategory.CODING,
      AiRepository.detectPromptCategory("یک کد کاتلین برای مرتب‌سازی بنویس"),
    )
  }

  @Test
  fun persianVoiceProfiles_and_ttsChunker_workProperly() {
    assertEquals(8, PersianVoiceProfiles.all.size)
    assertEquals(4, PersianVoiceProfiles.femaleVoices.size)
    assertEquals(4, PersianVoiceProfiles.maleVoices.size)
    assertEquals(4, PersianVoiceProfiles.byGender(VoiceGender.FEMALE).size)
    assertEquals(4, PersianVoiceProfiles.byGender(VoiceGender.MALE).size)
    assertEquals(8, PersianVoiceProfiles.byGender(null).size)
    assertEquals(8, PersianVoiceProfiles.all.map { it.id }.toSet().size)
    assertEquals(8, PersianVoiceProfiles.all.map { it.speakerNameFa }.toSet().size)
    assertTrue(
      PersianVoiceProfiles.all.all { profile ->
        profile.pitchMultiplier in 0.65f..1.35f &&
          profile.rateMultiplier in 0.80f..1.20f &&
          profile.sampleTextFa.isNotBlank() &&
          profile.sourcePlatformFa.isNotBlank() &&
          profile.personaTagFa.isNotBlank() &&
          profile.voiceMatchKeywords.isNotEmpty()
      }
    )
    assertEquals(PersianVoiceProfiles.all.first(), PersianVoiceProfiles.findById("non_existent"))

    val chunks =
      PersianTtsManager.splitIntoSpeechChunks("سلام! امروز چطور هستید؟ من آماده کمک به شما هستم.")
    assertEquals(3, chunks.size)

    assertEquals(4, VerifiedPersianVoiceRepos.engines.size)
    assertTrue(
      VerifiedPersianVoiceRepos.engines.all {
        it.license.isNotBlank() && it.creator.isNotBlank() && it.repoUrl.startsWith("https://")
      }
    )
  }

  @Test
  fun wakeWordMatcher_handlesPersianVariantsModesAndFollowUp() {
    assertEquals(
      "مشتی چه خبر؟",
      WakeWordMatcher.matchesWakeWord("مشتي چه خبر؟", WakeWordMode.BOTH),
    )
    assertEquals(
      "مشتی چه خبر؟",
      WakeWordMatcher.matchesWakeWord("مشتی چخبر", WakeWordMode.MASHTI),
    )
    assertNull(WakeWordMatcher.matchesWakeWord("مشتی چه خبر؟", WakeWordMode.DASTYAR))

    assertEquals("دستیار", WakeWordMatcher.matchesWakeWord("دستیار ساعت چنده", WakeWordMode.DASTYAR))
    assertEquals("دستیار زرنگ", WakeWordMatcher.matchesWakeWord("دستیار زرنگ کمک کن", WakeWordMode.BOTH))
    assertNull(WakeWordMatcher.matchesWakeWord("سلام دنیا", WakeWordMode.BOTH))

    assertEquals(
      "ساعت چنده",
      WakeWordMatcher.extractFollowUpCommand("مشتی چه خبر؟ ساعت چنده", "مشتی چه خبر؟"),
    )
  }

  @Test
  fun neonVisualizerStylesAndStates_areComplete() {
    assertEquals(3, NeonVisualizerStyle.entries.size)
    assertEquals(4, VisualizerVoiceState.entries.size)
    assertTrue(NeonVisualizerStyle.entries.all { it.labelFa.isNotBlank() && it.key.isNotBlank() })
  }

  @Test
  fun phoneCommandParser_handlesPersianCommandsAndTabsSafely() {
    assertEquals(
      listOf(PhoneCommandTab.SMS_COMMAND, PhoneCommandTab.ALARM_MEDIA, PhoneCommandTab.APPS),
      PhoneCommandTab.entries,
    )
    assertEquals("17:45", PhoneCommandParser.normalizeDigits("۱۷:۴۵"))

    val alarm = PhoneCommandParser.parse("ساعت ۷:۳۰ شب آلارم بذار برای ورزش")
    assertTrue(alarm is ParsedPhoneCommand.SetAlarm)
    alarm as ParsedPhoneCommand.SetAlarm
    assertEquals(19, alarm.hour)
    assertEquals(30, alarm.minute)

    val midnightAlarm = PhoneCommandParser.parse("ساعت 12 صبح آلارم بذار")
    assertTrue(midnightAlarm is ParsedPhoneCommand.SetAlarm)
    midnightAlarm as ParsedPhoneCommand.SetAlarm
    assertEquals(0, midnightAlarm.hour)
    assertEquals(0, midnightAlarm.minute)

    val sms = PhoneCommandParser.parse("پیامک بده به 09123456789 الان میرسم")
    assertTrue(sms is ParsedPhoneCommand.PrepareSms)
    sms as ParsedPhoneCommand.PrepareSms
    assertEquals("09123456789", sms.phoneNumber)
    assertEquals("الان میرسم", sms.message)

    val smsNoRecipient = PhoneCommandParser.parse("پیامک بده الان میام")
    assertTrue(smsNoRecipient is ParsedPhoneCommand.PrepareSms)
    smsNoRecipient as ParsedPhoneCommand.PrepareSms
    assertEquals("", smsNoRecipient.phoneNumber)
    assertEquals("", smsNoRecipient.recipientHint)
    assertEquals("الان میام", smsNoRecipient.message)

    assertEquals(
      ParsedPhoneCommand.MediaControl(MediaAction.NEXT),
      PhoneCommandParser.parse("آهنگ بعدی"),
    )
    assertEquals(
      ParsedPhoneCommand.MediaControl(MediaAction.PLAY_PAUSE),
      PhoneCommandParser.parse("پخش موسیقی"),
    )
    assertEquals(
      ParsedPhoneCommand.MediaControl(MediaAction.STOP),
      PhoneCommandParser.parse("توقف موسیقی"),
    )

    val app = PhoneCommandParser.parse("برنامه واتساپ رو باز کن")
    assertTrue(app is ParsedPhoneCommand.LaunchApp)
    assertEquals("واتساپ", (app as ParsedPhoneCommand.LaunchApp).appQuery)

    assertTrue(VoiceChatUiState().hasAnyProfile)
    assertTrue(LiveTalkUiState().hasAnyProfile)
  }

  @Test
  fun imageGeneratorModels_and_providerDisclosure_workCorrectly() {
    assertEquals(6, ImageStylePreset.entries.size)
    assertEquals(5, ImageAspectRatio.entries.size)

    val built =
      ImagePromptBuilder.buildFinalPrompt(
        userPrompt = "غروب آفتاب در کویر",
        enhancedEnglishPrompt = "Golden desert sunset over sand dunes",
        style = ImageStylePreset.CINEMATIC,
        aspectRatio = ImageAspectRatio.LANDSCAPE_16_9,
      )
    assertTrue(built.contains("Golden desert sunset over sand dunes"))
    assertTrue(built.contains("cinematic film still"))
    assertTrue(built.contains("16:9"))

    val offlineBuilt =
      ImagePromptBuilder.buildOfflinePromptTemplate(
        userPrompt = "کوه دماوند در شب",
        style = ImageStylePreset.FANTASY,
        aspectRatio = ImageAspectRatio.PORTRAIT_9_16,
      )
    assertTrue(offlineBuilt.contains("کوه دماوند در شب"))
    assertTrue(offlineBuilt.contains("9:16"))
    assertEquals(
      "",
      ImagePromptBuilder.buildOfflinePromptTemplate(
        userPrompt = "   ",
        style = ImageStylePreset.REALISTIC,
        aspectRatio = ImageAspectRatio.SQUARE_1_1,
      ),
    )

    val openRouterSupport =
      ImagePromptBuilder.inspectProviderSupport(AiProviderType.OPENROUTER, emptyList())
    assertTrue(openRouterSupport.supportsImageGeneration)
    assertTrue(openRouterSupport.suggestedModels.any { it.isFreeTier })
    assertTrue(openRouterSupport.suggestedModels.any { !it.isFreeTier })

    val geminiSupport =
      ImagePromptBuilder.inspectProviderSupport(AiProviderType.GEMINI, emptyList())
    assertTrue(geminiSupport.supportsImageGeneration)
    assertTrue(geminiSupport.suggestedModels.any { "imagen" in it.modelId })

    val openAiSupport =
      ImagePromptBuilder.inspectProviderSupport(AiProviderType.OPENAI, emptyList())
    assertTrue(openAiSupport.supportsImageGeneration)
    assertTrue(openAiSupport.suggestedModels.all { !it.isFreeTier })

    val deepSeekSupport =
      ImagePromptBuilder.inspectProviderSupport(AiProviderType.DEEPSEEK, emptyList())
    assertFalse(deepSeekSupport.supportsImageGeneration)
    assertTrue(deepSeekSupport.suggestedModels.isEmpty())

    val groqSupport = ImagePromptBuilder.inspectProviderSupport(AiProviderType.GROQ, emptyList())
    assertFalse(groqSupport.supportsImageGeneration)
    assertTrue(groqSupport.suggestedModels.isEmpty())
  }

  @Test
  fun databaseMigrationAndImageEntity_specsAreValid() {
    assertEquals(1, ZirakDatabase.MIGRATION_1_2.startVersion)
    assertEquals(2, ZirakDatabase.MIGRATION_1_2.endVersion)
    assertEquals(2, ZirakDatabase.MIGRATION_2_3.startVersion)
    assertEquals(3, ZirakDatabase.MIGRATION_2_3.endVersion)

    val conv =
      ConversationEntity(
        title = "جلسه پرسش و پاسخ",
        profileId = 1L,
        modelId = "gemini-3.8-flash",
      )
    assertFalse(conv.isPinned)
    assertEquals("TEXT", conv.sessionType)

    val summary =
      ConversationSessionSummary(
        id = 10L,
        title = "مرور تاریخچه",
        profileId = 1L,
        modelId = "gemini-3.8-flash",
        isPinned = true,
        sessionType = "VOICE",
        createdAt = 100L,
        updatedAt = 200L,
        messageCount = 4,
        lastMessagePreview = "پاسخ دستیار ذخیره شد",
        lastMessageRole = "ASSISTANT",
      )
    assertTrue(summary.isPinned)
    assertEquals("VOICE", summary.sessionType)
    assertEquals(4, summary.messageCount)

    val entity =
      GeneratedImageEntity(
        originalPrompt = "کوه برفی",
        enhancedPrompt = "Snowy mountain peak at dawn",
        styleId = ImageStylePreset.REALISTIC.id,
        aspectRatioId = ImageAspectRatio.SQUARE_1_1.ratioLabel,
        providerName = "OpenRouter",
        modelUsed = "google/gemini-3-pro-image",
        isFreeTierModel = false,
        localFilePath = "/tmp/img_1.png",
      )
    assertEquals(0L, entity.id)
    assertEquals("OpenRouter", entity.providerName)
    assertFalse(entity.isFreeTierModel)
  }

  @Test
  fun persianPromptLibrary_filtersPlaceholdersAndCustomTemplates() {
    val builtIn = PersianPromptLibraryCatalog.builtInTemplates
    assertTrue(builtIn.size >= 17)
    assertEquals(builtIn.size, builtIn.map { it.id }.toSet().size)
    assertTrue(builtIn.any { it.categoryId == PromptCategory.SUMMARY.id })
    assertTrue(builtIn.any { it.categoryId == PromptCategory.TRANSLATION.id })
    assertTrue(builtIn.any { it.categoryId == PromptCategory.WRITING.id })

    val routeWithPrompt =
      com.example.model.TextChatRoute(initialPrompt = builtIn.first().templateText)
    assertEquals(builtIn.first().templateText, routeWithPrompt.initialPrompt)

    val placeholders =
      PersianPromptLibraryCatalog.extractPlaceholders(
        "برای {مخاطب} درباره «{موضوع}» بنویس؛ دوباره {مخاطب}"
      )
    assertEquals(listOf("مخاطب", "موضوع"), placeholders)

    val applied =
      PersianPromptLibraryCatalog.applyPlaceholders(
        "سلام {نام}، موضوع {عنوان}",
        mapOf("نام" to " علی ", "عنوان" to "گزارش هفتگی"),
      )
    assertEquals("سلام علی، موضوع گزارش هفتگی", applied)

    val codingMatches =
      PersianPromptLibraryCatalog.filterTemplates(builtIn, PromptCategory.CODING, "دیباگ")
    assertTrue(codingMatches.any { it.id == "coding_debug_review" })

    val customTemplate =
      PromptTemplateItem(
        id = "custom_1",
        titleFa = "پاسخ سریع مشتری",
        subtitleFa = "قالب شخصی",
        categoryId = PromptCategory.CUSTOM.id,
        templateText = "یک پاسخ محترمانه به {موضوع} بنویس.",
        isCustom = false,
      )
    val encoded = PersianPromptLibraryCatalog.encodeCustomTemplates(listOf(customTemplate))
    val decoded = PersianPromptLibraryCatalog.decodeCustomTemplates(encoded)
    assertEquals(1, decoded.size)
    assertTrue(decoded.first().isCustom)
    assertEquals("پاسخ سریع مشتری", decoded.first().titleFa)

    val customOnly =
      PersianPromptLibraryCatalog.filterTemplates(
        builtIn + decoded,
        PromptCategory.CUSTOM,
        "",
      )
    assertEquals(1, customOnly.size)
    assertEquals("custom_1", customOnly.first().id)
  }

  @Test
  fun encryptedBackupManager_roundTripsAndRejectsBadPasswordOrTampering() {
    assertNotNull(EncryptedBackupManager.validatePassphrase("12345"))
    assertNull(EncryptedBackupManager.validatePassphrase("Zirak#2026"))

    val payload =
      ZirakBackupPayload(
        exportedAtMillis = 1_760_000_000_000L,
        appVersion = "1.0",
        conversations =
          listOf(
            BackupConversation(
              title = "گفت‌وگوی تست فارسی",
              modelId = "gpt-4o-mini",
              createdAt = 1000L,
              updatedAt = 2000L,
              messages =
                listOf(
                  BackupMessage(
                    role = "user",
                    content = "سلام دستیار زرنگ!",
                    timestamp = 1100L,
                  ),
                  BackupMessage(
                    role = "assistant",
                    content = "سلام! چطور می‌توانم کمکتان کنم؟",
                    modelUsed = "gpt-4o-mini",
                    timestamp = 1200L,
                  ),
                ),
            )
          ),
        memoryFacts =
          listOf(
            BackupMemoryFact(
              content = "کاربر توسعه‌دهنده اندروید است",
              category = "شغل",
              isEnabled = true,
              createdAt = 1500L,
              updatedAt = 1500L,
            )
          ),
      )

    val encrypted1 = EncryptedBackupManager.encryptPayload(payload, "Zirak#2026").getOrThrow()
    val encrypted2 = EncryptedBackupManager.encryptPayload(payload, "Zirak#2026").getOrThrow()
    assertFalse(encrypted1.contentEquals(encrypted2))

    val decrypted = EncryptedBackupManager.decryptPayload(encrypted1, "Zirak#2026").getOrThrow()
    assertEquals(payload, decrypted)

    val wrongPassResult = EncryptedBackupManager.decryptPayload(encrypted1, "WrongPass#99")
    assertTrue(wrongPassResult.isFailure)

    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    val envelope = json.decodeFromString<ZirakEncryptedEnvelope>(encrypted1.toString(Charsets.UTF_8))
    val tamperedBytes = envelope.cipherTextBase64.toByteArray(Charsets.UTF_8)
    tamperedBytes[0] = if (tamperedBytes[0] == 'A'.code.toByte()) 'B'.code.toByte() else 'A'.code.toByte()
    val tamperedEnvelope = envelope.copy(cipherTextBase64 = tamperedBytes.toString(Charsets.UTF_8))
    val tamperedResult =
      EncryptedBackupManager.decryptPayload(
        json.encodeToString(tamperedEnvelope).toByteArray(Charsets.UTF_8),
        "Zirak#2026",
      )
    assertTrue(tamperedResult.isFailure)

    assertTrue(
      EncryptedBackupManager.decryptPayload("not-valid-backup".toByteArray(), "Zirak#2026").isFailure
    )
  }

  @Test
  fun wavAudioUtils_createsValidHeaderAndComputesRms() {
    val pcmDataSize = 32_000
    val header = WavAudioUtils.createWavHeader(pcmDataSize)
    assertEquals(44, header.size)
    assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
    assertEquals("WAVE", String(header, 8, 4, Charsets.US_ASCII))
    assertEquals("fmt ", String(header, 12, 4, Charsets.US_ASCII))
    assertEquals("data", String(header, 36, 4, Charsets.US_ASCII))

    val riffChunkSize =
      (header[4].toInt() and 0xFF) or
        ((header[5].toInt() and 0xFF) shl 8) or
        ((header[6].toInt() and 0xFF) shl 16) or
        ((header[7].toInt() and 0xFF) shl 24)
    assertEquals(pcmDataSize + 36, riffChunkSize)

    val dataChunkSize =
      (header[40].toInt() and 0xFF) or
        ((header[41].toInt() and 0xFF) shl 8) or
        ((header[42].toInt() and 0xFF) shl 16) or
        ((header[43].toInt() and 0xFF) shl 24)
    assertEquals(pcmDataSize, dataChunkSize)

    val silentPcm = ByteArray(64)
    assertEquals(0f, WavAudioUtils.computeNormalizedRmsFromPcm16Le(silentPcm, silentPcm.size), 0.0001f)
    assertEquals(0f, WavAudioUtils.computeNormalizedRmsFromPcm16Le(ByteArray(0), 0), 0.0001f)

    // 16-bit little-endian signed amplitude 8500 -> 0x2134
    val loudPcm = ByteArray(16)
    for (i in loudPcm.indices step 2) {
      loudPcm[i] = 0x34.toByte()
      loudPcm[i + 1] = 0x21.toByte()
    }
    val rms = WavAudioUtils.computeNormalizedRmsFromPcm16Le(loudPcm, loudPcm.size)
    assertTrue(rms > 0.5f && rms <= 1f)

    val audioPayload = PromptMessagePayload(role = "USER", content = "", audioBase64 = "AAAA")
    assertEquals("audio/wav", audioPayload.audioMimeType)
    assertEquals("AAAA", audioPayload.audioBase64)
  }

  @Test
  fun builtInGeminiCatalog_and_imageSupport_useCurrentModelsOnly() {
    assertEquals("gemini-4-hydrogen", BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL)
    assertEquals("gemini-3.5-flash-lite", BuiltInGeminiCatalog.LITE_TEXT_MODEL)
    assertEquals("gemini-3.8-flash", BuiltInGeminiCatalog.FLASH_TEXT_MODEL)
    assertEquals("gemini-4-argon", BuiltInGeminiCatalog.REASONING_TEXT_MODEL)
    assertEquals("gemini-nano-banana-2.1", BuiltInGeminiCatalog.DEFAULT_IMAGE_MODEL)
    assertEquals("gemini-3.1-flash-tts-preview", BuiltInGeminiCatalog.DEFAULT_TTS_MODEL)

    assertEquals(4, BuiltInGeminiCatalog.textModels.size)
    assertEquals("gemini-4-hydrogen", BuiltInGeminiCatalog.normalizeTextModel(null))
    assertEquals("gemini-4-hydrogen", BuiltInGeminiCatalog.normalizeTextModel("gemini-2.5-flash"))
    assertEquals("gemini-3.5-flash-lite", BuiltInGeminiCatalog.normalizeTextModel("gemini-3.5-flash-lite"))
    assertEquals("gemini-4-argon", BuiltInGeminiCatalog.normalizeTextModel("gemini-4-argon"))

    assertEquals("gemini-nano-banana-2.1", BuiltInGeminiCatalog.normalizeImageModel("unknown"))
    assertEquals("gemini-3-pro-image", BuiltInGeminiCatalog.normalizeImageModel("gemini-3-pro-image"))

    val builtInImgSupport = ImagePromptBuilder.builtInGeminiImageSupport()
    assertTrue(builtInImgSupport.supportsImageGeneration)
    assertEquals(3, builtInImgSupport.suggestedModels.size)

    val deprecatedPrefixes = listOf("gemini-1.5", "gemini-2.0", "gemini-2.5", "gemini-3.1-flash-image")
    val allIds =
      BuiltInGeminiCatalog.textModels.map { it.modelId } +
        BuiltInGeminiCatalog.imageModels.map { it.modelId } +
        builtInImgSupport.suggestedModels.map { it.modelId }
    assertTrue(allIds.none { id -> deprecatedPrefixes.any { prefix -> id.contains(prefix) } })
  }

  @Test
  fun googleSearchGroundingPayload_speedModes_and_persianPromptWorkProperly() {
    assertEquals(PersianResponseSpeedMode.FAST, PersianResponseSpeedMode.fromId("fast"))
    assertEquals(PersianResponseSpeedMode.BALANCED, PersianResponseSpeedMode.fromId(null))
    assertEquals(PersianResponseSpeedMode.DEEP, PersianResponseSpeedMode.fromId("deep"))

    val defaultSettings = ZirakSettingsData()
    assertTrue(defaultSettings.builtInWebSearchEnabled)
    assertEquals(PersianResponseSpeedMode.BALANCED, defaultSettings.responseSpeedMode)
    assertEquals("gemini-4-hydrogen", defaultSettings.builtInGeminiModelId)

    assertNull(ChatGroundingPayload.encode(null))
    assertNull(ChatGroundingPayload.encode(ChatGroundingPayload()))

    val samplePayload =
      ChatGroundingPayload(
        searchQueries = listOf("قیمت طلا امروز", "نرخ دلار تهران"),
        sources =
          listOf(
            WebGroundingSource(
              title = "خبرگزاری اقتصادی",
              uri = "https://example.com/gold",
              domain = "example.com",
            )
          ),
        searchEntryPointHtml = "<div class='chip'>Google Search</div>",
        usedWebSearch = true,
      )
    val encoded = ChatGroundingPayload.encode(samplePayload)
    assertNotNull(encoded)
    val decoded = ChatGroundingPayload.decode(encoded)
    assertEquals(samplePayload, decoded)
    assertNull(ChatGroundingPayload.decode("not-valid-json"))

    val fastGroundedPrompt =
      AiRepository.buildPersianSystemPrompt(
        facts = emptyList(),
        webSearchEnabled = true,
        speedMode = PersianResponseSpeedMode.FAST,
      )
    assertTrue(fastGroundedPrompt.contains("جستجوی آنلاین گوگل"))
    assertTrue(fastGroundedPrompt.contains("فوق‌سریع"))
    assertTrue(fastGroundedPrompt.contains("فارسی"))

    val deepOfflinePrompt =
      AiRepository.buildPersianSystemPrompt(
        facts = emptyList(),
        webSearchEnabled = false,
        speedMode = PersianResponseSpeedMode.DEEP,
      )
    assertTrue(deepOfflinePrompt.contains("تحلیل کامل"))
    assertFalse(deepOfflinePrompt.contains("امکان جستجوی آنلاین گوگل برای تو فعال است"))
  }

  @Test
  fun keylessPublicCatalog_and_engineModes_areComplete() {
    assertEquals(AiEngineMode.BUILT_IN_GEMINI, AiEngineMode.fromId(null))
    assertEquals(AiEngineMode.BUILT_IN_GEMINI, AiEngineMode.fromId("unknown"))
    assertEquals(AiEngineMode.KEYLESS_PUBLIC, AiEngineMode.fromId("keyless_public"))
    assertEquals(AiEngineMode.CUSTOM_PROFILE, AiEngineMode.fromId("custom_profile"))

    assertEquals("https://gen.pollinations.ai", KeylessPublicCatalog.BASE_URL)
    assertEquals("openai", KeylessPublicCatalog.DEFAULT_CHAT_MODEL)
    assertEquals("deepseek", KeylessPublicCatalog.DEEPSEEK_CHAT_MODEL)
    assertEquals("flux", KeylessPublicCatalog.DEFAULT_IMAGE_MODEL)

    assertTrue(KeylessPublicCatalog.chatModels.any { it.modelId == "openai" })
    assertTrue(KeylessPublicCatalog.chatModels.any { it.modelId == "deepseek" })
    assertTrue(KeylessPublicCatalog.chatModels.any { it.modelId == "mistral" })
    assertTrue(KeylessPublicCatalog.chatModels.any { it.modelId == "qwen-coder" })

    assertEquals("openai", KeylessPublicCatalog.normalizeChatModel("invalid"))
    assertEquals("deepseek", KeylessPublicCatalog.normalizeChatModel(" deepseek "))
    assertEquals("flux", KeylessPublicCatalog.normalizeImageModel("unknown"))
    assertEquals("turbo", KeylessPublicCatalog.normalizeImageModel("turbo"))

    val url =
      KeylessPublicCatalog.buildPollinationsImageUrl(
        encodedPrompt = "persian%20garden",
        modelId = "flux",
        aspectRatio = ImageAspectRatio.LANDSCAPE_16_9,
      )
    assertTrue(url.startsWith("https://gen.pollinations.ai/image/persian%20garden?"))
    assertTrue(url.contains("model=flux"))
    assertTrue(url.contains("width=1280"))
    assertTrue(url.contains("height=720"))

    val keylessImgSupport = ImagePromptBuilder.keylessPublicImageSupport()
    assertTrue(keylessImgSupport.supportsImageGeneration)
    assertEquals(3, keylessImgSupport.suggestedModels.size)
    assertTrue(keylessImgSupport.suggestedModels.all { it.isFreeTier })
  }

  @Test
  fun databaseV4AndV5Migrations_and_attachmentHelpers_behaveSafely() {
    assertEquals(3, ZirakDatabase.MIGRATION_3_4.startVersion)
    assertEquals(4, ZirakDatabase.MIGRATION_3_4.endVersion)
    assertEquals(4, ZirakDatabase.MIGRATION_4_5.startVersion)
    assertEquals(5, ZirakDatabase.MIGRATION_4_5.endVersion)

    val pdfMsg =
      ChatMessageEntity(
        conversationId = 1L,
        role = "USER",
        content = "خلاصه این فایل PDF را بنویس",
        imageUri = "file:///data/user/0/com.rayati.zirak/files/chat_attachments/report.pdf",
        attachmentMimeType = "application/pdf",
        attachmentDisplayName = "report.pdf",
      )
    assertEquals("application/pdf", pdfMsg.attachmentMimeType)
    assertEquals("report.pdf", pdfMsg.attachmentDisplayName)

    assertTrue(ImageStorageManager.isImageAttachment("image/png", "photo.png"))
    assertTrue(ImageStorageManager.isImageAttachment(null, "avatar.WEBP"))
    assertFalse(ImageStorageManager.isImageAttachment("application/pdf", "doc.pdf"))

    assertTrue(ImageStorageManager.isPdfAttachment("application/pdf", "doc.bin"))
    assertTrue(ImageStorageManager.isPdfAttachment(null, "contract.PDF"))
    assertFalse(ImageStorageManager.isPdfAttachment("text/plain", "notes.txt"))

    assertTrue(ImageStorageManager.isTextDocumentAttachment("text/plain", "notes.txt"))
    assertTrue(ImageStorageManager.isTextDocumentAttachment("application/json", "config.json"))
    assertTrue(ImageStorageManager.isTextDocumentAttachment(null, "Main.kt"))
    assertFalse(ImageStorageManager.isTextDocumentAttachment("application/pdf", "doc.pdf"))

    assertEquals("application/pdf", ImageStorageManager.guessMimeFromName("file.pdf"))
    assertEquals("application/json", ImageStorageManager.guessMimeFromName("data.json"))
    assertEquals("text/markdown", ImageStorageManager.guessMimeFromName("readme.md"))
    assertEquals("text/plain", ImageStorageManager.guessMimeFromName("Helper.kt"))

    assertEquals("report.pdf", ImageStorageManager.sanitizeFileName("report.pdf", "application/pdf"))
    val sanitizedNoExt = ImageStorageManager.sanitizeFileName("فایل گزارش", "application/pdf")
    assertTrue(sanitizedNoExt.endsWith(".pdf"))
  }

  @Test
  fun layeredPersianVoiceProfiles_and_playbackStates_areComplete() {
    assertEquals(4, TtsPlaybackStatus.entries.size)
    assertTrue(TtsPlaybackStatus.entries.contains(TtsPlaybackStatus.LOADING))

    assertEquals(4, VoicePlaybackSource.entries.size)
    assertTrue(VoicePlaybackSource.SYSTEM_TTS.labelFa.isNotBlank())
    assertTrue(VoicePlaybackSource.CLOUD_GEMINI.labelFa.isNotBlank())
    assertTrue(VoicePlaybackSource.BUNDLED_OFFLINE.labelFa.isNotBlank())

    val profiles = PersianVoiceProfiles.all
    assertEquals(8, profiles.map { it.geminiVoiceName }.toSet().size)
    assertEquals(8, profiles.map { it.bundledSampleFileKey }.toSet().size)
    assertTrue(profiles.all { it.bundledSampleFileKey.startsWith("voice_") })

    val msgTag = ZirakTtsService.utteranceTagForMessage(42L)
    assertEquals("msg_42", msgTag)
    assertEquals(42L, ZirakTtsService.parseMessageIdFromTag(msgTag))
    assertNull(ZirakTtsService.parseMessageIdFromTag("invalid_tag"))
    assertNull(ZirakTtsService.parseMessageIdFromTag(null))

    val defaultSettings = ZirakSettingsData()
    assertTrue(defaultSettings.autoSpeakVoiceReplies)
    assertFalse(defaultSettings.autoSpeakTextChat)
  }

  @Test
  fun ttsDiagnosticsRecorder_and_redmiNote8Classification_workProperly() {
    assertTrue(TtsDiagnosticsRecorder.isLanguageCodeSupported(TextToSpeech.LANG_AVAILABLE))
    assertTrue(TtsDiagnosticsRecorder.isLanguageCodeSupported(TextToSpeech.LANG_COUNTRY_AVAILABLE))
    assertTrue(TtsDiagnosticsRecorder.isLanguageCodeSupported(TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE))
    assertFalse(TtsDiagnosticsRecorder.isLanguageCodeSupported(TextToSpeech.LANG_MISSING_DATA))
    assertFalse(TtsDiagnosticsRecorder.isLanguageCodeSupported(TextToSpeech.LANG_NOT_SUPPORTED))

    assertTrue(
      TtsDiagnosticsRecorder.describeLanguageAvailability(TextToSpeech.LANG_COUNTRY_AVAILABLE)
        .contains("1")
    )
    assertTrue(
      TtsDiagnosticsRecorder.describeAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        .contains("AUDIOFOCUS_LOSS_TRANSIENT")
    )
    assertTrue(
      TtsDiagnosticsRecorder.describeAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        .contains("CAN_DUCK")
    )
    assertTrue(
      TtsDiagnosticsRecorder.describeTtsInitStatus(TextToSpeech.SUCCESS).contains("SUCCESS")
    )

    val recorder = TtsDiagnosticsRecorder(maxEvents = 3)
    recorder.recordEvent(TtsDiagnosticCategory.LOCALE_INIT, "اول", "1", true)
    recorder.recordEvent(TtsDiagnosticCategory.FOREGROUND_SERVICE, "دوم", "2", true)
    recorder.recordEvent(TtsDiagnosticCategory.AUDIO_FOCUS, "سوم", "3", true)
    recorder.recordEvent(TtsDiagnosticCategory.SPEAKER_SWITCH, "چهارم", "4", true)

    assertEquals(3, recorder.events.value.size)
    assertEquals("چهارم", recorder.events.value.first().titleFa)
    assertEquals("دوم", recorder.events.value.last().titleFa)

    recorder.updateTelemetry {
      it.copy(
        hasAudioFocus = true,
        speakerSwitchCount = 2,
        speakerSwitchFocusPreservedCount = 2,
      )
    }
    assertTrue(recorder.telemetry.value.hasAudioFocus)
    assertEquals(2, recorder.telemetry.value.speakerSwitchFocusPreservedCount)

    recorder.clearEvents()
    assertTrue(recorder.events.value.isEmpty())

    val redmiNote8 =
      DeviceTtsEnvironmentHelper.classifyDevice(
        manufacturer = "Xiaomi",
        model = "Redmi Note 8",
        deviceCodename = "ginkgo",
        miuiVersionName = "V12.5.2.0.RCOMIXM",
      )
    assertTrue(redmiNote8.isXiaomiOrMiui)
    assertTrue(redmiNote8.isRedmiNote8)
    assertTrue(redmiNote8.isMiui12)

    val genericPhone =
      DeviceTtsEnvironmentHelper.classifyDevice(
        manufacturer = "Google",
        model = "Pixel 8",
        deviceCodename = "shiba",
        miuiVersionName = "",
      )
    assertFalse(genericPhone.isXiaomiOrMiui)
    assertFalse(genericPhone.isRedmiNote8)
    assertFalse(genericPhone.isMiui12)

    assertEquals(TtsSelfTestPhase.IDLE, TtsSelfTestReport().phase)
    assertNotNull(TtsDiagnosticsRoute)
    assertEquals(0, TtsRuntimeTelemetry().speakerSwitchCount)
  }

  @Test
  fun sttErrorMapping_ttsMarkdownCleaning_and_builtInFallbackEligibility_workCleanly() {
    val markdownInput =
      "## خلاصه خبر\n- **نکته اول**: [مشاهده منبع](https://example.com/news) عالی بود.\n* نکته دوم `کد` بدون لینک https://test.ir/123 است."
    val cleanedChunks = PersianTtsManager.splitIntoSpeechChunks(markdownInput)
    assertTrue(cleanedChunks.isNotEmpty())
    val joined = cleanedChunks.joinToString(" ")
    assertFalse(joined.contains("https://"))
    assertFalse(joined.contains("**"))
    assertFalse(joined.contains("##"))
    assertFalse(joined.contains("`"))
    assertTrue(joined.contains("مشاهده منبع"))

    assertTrue(
      PersianSttManager.mapSpeechErrorMessageFa(SpeechRecognizer.ERROR_AUDIO).contains("میکروفون")
    )
    assertTrue(
      PersianSttManager.mapSpeechErrorMessageFa(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
        .contains("مجوز")
    )
    assertTrue(
      PersianSttManager.mapSpeechErrorMessageFa(SpeechRecognizer.ERROR_NETWORK).contains("شبکه")
    )
    assertTrue(PersianSttManager.mapSpeechErrorMessageFa(12).contains("فارسی"))
    assertTrue(PersianSttManager.mapSpeechErrorMessageFa(13).contains("فارسی"))

    val spokenPrompt =
      AiRepository.buildPersianSystemPrompt(
        facts = emptyList(),
        webSearchEnabled = true,
        speedMode = PersianResponseSpeedMode.FAST,
        spokenReplyMode = true,
      )
    assertTrue(spokenPrompt.contains("صدای دستیار"))
    assertTrue(spokenPrompt.contains("فوق‌سریع"))
    assertTrue(spokenPrompt.contains("جستجوی آنلاین گوگل"))

    assertTrue(
      AiRepository.isBuiltInQuotaOrBillingError(
        IllegalStateException("خطا", RuntimeException("HTTP 429 resource_exhausted quota exceeded"))
      )
    )
    assertTrue(
      AiRepository.isBuiltInQuotaOrBillingError(
        IllegalStateException("نیازمند فعال‌سازی پلن Blaze در Firebase")
      )
    )
    assertTrue(
      AiRepository.isBuiltInQuotaOrBillingError(
        IllegalStateException("سهمیه درخواست آنلاین موقتاً پر شده است.")
      )
    )
    assertFalse(
      AiRepository.isBuiltInQuotaOrBillingError(
        IllegalStateException("خطای احراز هویت Firebase App Check (403)")
      )
    )
    assertFalse(
      AiRepository.isBuiltInQuotaOrBillingError(
        IllegalStateException("اتصال اینترنت برقرار نیست")
      )
    )

    LiveConversationCoordinator.setLiveSessionActive(true)
    assertTrue(LiveConversationCoordinator.isLiveSessionActive.value)
    LiveConversationCoordinator.setLiveSessionActive(false)
    assertFalse(LiveConversationCoordinator.isLiveSessionActive.value)
  }

  @Test
  fun micCoordinatorMultiOwner_keylessFailoverCandidates_and_streamLabelFormatting() {
    LiveConversationCoordinator.resetForTest()
    assertFalse(LiveConversationCoordinator.shouldPauseWakeWord.value)

    LiveConversationCoordinator.setMicOwnerActive("stt_manager", true)
    assertTrue(LiveConversationCoordinator.shouldPauseWakeWord.value)
    assertFalse(LiveConversationCoordinator.isLiveSessionActive.value)

    LiveConversationCoordinator.setMicOwnerActive("center_voice_record", true)
    LiveConversationCoordinator.setMicOwnerActive("stt_manager", false)
    assertTrue(LiveConversationCoordinator.shouldPauseWakeWord.value)

    LiveConversationCoordinator.setLiveSessionActive(true)
    LiveConversationCoordinator.setMicOwnerActive("center_voice_record", false)
    assertTrue(LiveConversationCoordinator.shouldPauseWakeWord.value)
    assertTrue(LiveConversationCoordinator.isLiveSessionActive.value)

    LiveConversationCoordinator.setLiveSessionActive(false)
    assertFalse(LiveConversationCoordinator.shouldPauseWakeWord.value)

    val deepseekFirst = KeylessPublicCatalog.buildFailoverCandidates("deepseek")
    assertEquals("deepseek", deepseekFirst.first())
    assertEquals(KeylessPublicCatalog.chatModels.size, deepseekFirst.size)
    assertTrue(deepseekFirst.containsAll(listOf("openai", "deepseek", "mistral", "qwen-coder")))

    val unknownPreferred = KeylessPublicCatalog.buildFailoverCandidates("nonexistent-model")
    assertEquals(KeylessPublicCatalog.DEFAULT_CHAT_MODEL, unknownPreferred.first())
    assertEquals(KeylessPublicCatalog.chatModels.size, unknownPreferred.size)

    assertEquals(
      "Gemini داخلی: gemini-4-hydrogen",
      TextChatViewModel.formatBuiltInStreamModelLabel(BuiltInGeminiCatalog.DEFAULT_TEXT_MODEL),
    )
    assertEquals(
      "ChatGPT Free (OpenAI) (بدون کلید)",
      TextChatViewModel.formatBuiltInStreamModelLabel("ChatGPT Free (OpenAI) (بدون کلید)"),
    )
    assertTrue(PersianTtsManager.splitIntoSpeechChunks("   \n  ").isEmpty())
    val longParagraph = "این یک جمله آزمایشی فارسی است. ".repeat(14)
    val longChunks = PersianTtsManager.splitIntoSpeechChunks(longParagraph)
    assertTrue(longChunks.size > 1)
    assertTrue(longChunks.all { it.length <= 240 })
  }
}
