package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.files.ImageStorageManager
import com.example.model.AssistantSectionId
import com.example.model.PersianVoiceProfiles
import com.example.model.ZirakSectionsCatalog
import com.example.ui.viewmodel.HomeViewModel
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `app name matches zirak assistant`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("دستیار زرنگ", appName)
  }

  @Test
  fun `home catalog exposes all seven sections`() {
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
    assertTrue(ZirakSectionsCatalog.findById(AssistantSectionId.SETTINGS).isReady)
  }

  @Test
  fun `home view model exposes initial offline ready state`() {
    val viewModel = HomeViewModel()
    val state = viewModel.uiState.value
    assertTrue(state.isOfflineReady)
    assertEquals(7, state.sections.size)
  }

  @Test
  fun `merged manifest complies with Play policy and omits notification listener`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    @Suppress("DEPRECATION")
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES,
      )

    val permissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertTrue(permissions.contains(android.Manifest.permission.INTERNET))
    assertTrue(permissions.contains(android.Manifest.permission.RECORD_AUDIO))
    assertTrue(permissions.contains(android.Manifest.permission.POST_NOTIFICATIONS))

    val forbiddenPermissions =
      setOf(
        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.READ_MEDIA_IMAGES",
        "android.permission.READ_MEDIA_VIDEO",
        "android.permission.SEND_SMS",
        "android.permission.READ_CONTACTS",
      )
    assertTrue(permissions.intersect(forbiddenPermissions).isEmpty())

    val services = pkgInfo.services?.toList().orEmpty()
    assertTrue(services.none { it.name.contains("ZirakNotificationListenerService") })
    assertTrue(services.none { it.permission == "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" })
    assertTrue(services.any { it.name.endsWith("ZirakTtsService") })
    assertTrue(services.any { it.name.endsWith("ZirakWakeWordService") })
  }

  @Test
  fun `imageStorageManager streams attachment cleanly from file uri`() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val storage = ImageStorageManager(context)

      val sourceFile = File(context.cacheDir, "sample_doc_test.txt")
      val payload = "سلام دستیار زرنگ! متن آزمایشی برای پیوست.".toByteArray(Charsets.UTF_8)
      sourceFile.writeBytes(payload)

      val persisted = storage.importAttachmentFromUri(Uri.fromFile(sourceFile)).getOrThrow()
      assertTrue(persisted.localFilePath.contains("chat_attachments"))
      assertEquals(payload.size.toLong(), persisted.sizeBytes)

      val savedFile = File(persisted.localFilePath)
      assertTrue(savedFile.exists())
      assertArrayEquals(payload, savedFile.readBytes())
      savedFile.delete()
      sourceFile.delete()
    }
  }

  @Test
  fun `endUserCuj_homeAndNavigationRenderAllCoreScreensWithoutBlockers`() {
    composeTestRule.waitForIdle()

    // Home shows all 7 feature cards and bottom navigation
    composeTestRule.onNodeWithTag("section_card_text_chat").assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_card_voice_chat").assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_card_live_talk").assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_card_image_gen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_card_phone_commands").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_card_history").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_card_settings").performScrollTo().assertIsDisplayed()

    // Voice Chat opens ready to talk without false API-profile blocker
    composeTestRule.onNodeWithTag("section_card_voice_chat").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      0,
      composeTestRule.onAllNodesWithText("ابتدا یک پروفایل API تنظیم کنید").fetchSemanticsNodes().size,
    )
    composeTestRule.onNodeWithTag("voice_chat_back_button").performClick()
    composeTestRule.waitForIdle()

    // Phone Commands opens cleanly with 3 tabs (no Notifications tab) and mandatory SMS dialog
    composeTestRule.onNodeWithTag("section_card_phone_commands").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("phone_cmd_tab_SMS_COMMAND").assertIsDisplayed()
    composeTestRule.onNodeWithTag("phone_cmd_tab_ALARM_MEDIA").assertIsDisplayed()
    composeTestRule.onNodeWithTag("phone_cmd_tab_APPS").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("اعلان‌ها").fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("sms_phone_input").performTextInput("09123456789")
    composeTestRule.onNodeWithTag("sms_body_input").performTextInput("سلام تست")
    composeTestRule.onNodeWithTag("sms_review_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_sms_dialog_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("لغو").performClick()
    composeTestRule.waitForIdle()

    // Switch to Alarm & Media tab and test Persian digit entry in Alarm fields
    composeTestRule.onNodeWithTag("phone_cmd_tab_ALARM_MEDIA").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("alarm_hour_input").performTextInput("۸")
    composeTestRule.onNodeWithTag("set_alarm_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("phone_cmd_back_button").performClick()
    composeTestRule.waitForIdle()

    // History screen opens, shows Encrypted Backup card, and switches tabs cleanly
    composeTestRule.onNodeWithTag("section_card_history").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("history_tab_conversations").assertIsDisplayed()
    composeTestRule.onNodeWithTag("backup_export_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("backup_restore_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("history_tab_memory").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("smart_memory_master_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("history_tab_images").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("history_images_search_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("history_back_button").performClick()
    composeTestRule.waitForIdle()

    // Settings screen opens and switches between General Settings and Prompt Templates
    composeTestRule.onNodeWithTag("section_card_settings").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_tab_general").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_tab_prompts").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun `endUserCuj_textChatLiveTalkAndImageGeneratorRenderCleanly`() {
    composeTestRule.waitForIdle()

    // Text Chat screen opens cleanly with online search controls, speed modes, and attachment controls
    composeTestRule.onNodeWithTag("section_card_text_chat").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("web_search_toggle_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("speed_mode_fast").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("speed_mode_balanced").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("web_search_toggle_chip").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("web_search_toggle_chip").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_online_search_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("chat_message_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("attach_image_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("send_message_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("text_chat_back_button").performClick()
    composeTestRule.waitForIdle()

    // Live Talk opens cleanly without false API-profile blocker
    composeTestRule.onNodeWithTag("section_card_live_talk").performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      0,
      composeTestRule.onAllNodesWithText("پروفایل API تنظیم نشده است").fetchSemanticsNodes().size,
    )
    composeTestRule.onNodeWithTag("new_live_chat_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("live_talk_back_button").performClick()
    composeTestRule.waitForIdle()

    // Image Generator opens cleanly and accepts prompt input + offers keyless free engine chip
    composeTestRule.onNodeWithTag("section_card_image_gen").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("keyless_image_engine_chip").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("builtin_image_engine_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("image_prompt_input").performTextInput("کویر ایران در شب")
    composeTestRule.onNodeWithTag("generate_image_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("image_gen_back_button").performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun `endUserCuj_voicePipelineVisualizerSettingsDiagnosticsAndNoKeyEnginesWork`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    // 1. Verify all 8 bundled offline Persian speaker WAV files exist and have valid RIFF WAV bytes
    assertEquals(8, PersianVoiceProfiles.all.size)
    PersianVoiceProfiles.all.forEach { profile ->
      val resId =
        context.resources.getIdentifier(profile.bundledSampleFileKey, "raw", context.packageName)
      assertTrue("Missing raw audio for ${profile.id}", resId != 0)
      context.resources.openRawResource(resId).use { input ->
        val header = ByteArray(48)
        val read = input.read(header)
        assertTrue("Invalid WAV header for ${profile.id}", read > 44)
        assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(header, 8, 4, Charsets.US_ASCII))
      }
    }

    composeTestRule.waitForIdle()

    // 2. Center voice mic FAB and no-key engine switcher in API Settings
    composeTestRule.onNodeWithTag("center_voice_fab").assertIsDisplayed()
    composeTestRule.onNodeWithTag("section_card_settings").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_api_manager_card").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("engine_mode_chip_built_in_gemini").assertIsDisplayed()
    composeTestRule.onNodeWithTag("engine_mode_chip_keyless_public").assertIsDisplayed()
    composeTestRule.onNodeWithTag("api_settings_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()

    // 3. Voice Chat -> Neon Visualizer -> Voice Settings (8 speakers) -> TTS Diagnostics
    composeTestRule.onNodeWithTag("section_card_voice_chat").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_chat_mic_orb").assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_transcript_input").performTextInput("سلام دستیار صوتی")
    composeTestRule.onNodeWithTag("send_voice_transcript_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("open_voice_visualizer_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("visualizer_mic_trigger").assertIsDisplayed()
    composeTestRule.onNodeWithTag("visualizer_voice_settings").performClick()
    composeTestRule.waitForIdle()

    PersianVoiceProfiles.all.forEach { profile ->
      composeTestRule.onNode(hasScrollToNodeAction())
        .performScrollToNode(hasTestTag("voice_profile_card_${profile.id}"))
      composeTestRule.onNodeWithTag("voice_profile_card_${profile.id}").assertIsDisplayed()
    }
    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("open_tts_diagnostics_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tts_diag_selftest_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tts_diag_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_settings_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("visualizer_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_chat_back_button").performClick()
    composeTestRule.waitForIdle()

    // 4. Live Talk controls + wake word mode chips + Phone Commands natural command bar
    composeTestRule.onNodeWithTag("section_card_live_talk").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("live_start_btn").assertIsDisplayed()
    composeTestRule.onNode(hasScrollToNodeAction())
      .performScrollToNode(hasTestTag("wake_word_service_switch"))
    composeTestRule.onNodeWithTag("wake_word_service_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("live_talk_back_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("section_card_phone_commands").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("phone_cmd_mic_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("phone_cmd_text_input").performTextInput("آهنگ بعدی")
    composeTestRule.onNodeWithTag("phone_cmd_run_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("phone_cmd_back_button").performClick()
    composeTestRule.waitForIdle()
  }
}
