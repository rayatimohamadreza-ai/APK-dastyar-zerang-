package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AssistantSectionId
import com.example.model.ZirakSectionsCatalog
import com.example.ui.viewmodel.HomeViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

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
}
