package com.penguiniq.ai

import android.content.Context
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Golden-path UI smoke test for the PenguinIQ AI app.
 * Walks the critical journey end-to-end as a regression net for later phases.
 *
 * Phase 11 Step 0 fixes (verified latent bugs):
 * - InputBar/key placeholders are plain Text, not the editable node → target
 *   the "chat_input" / "api_key_field" testTags instead of placeholder text
 *   (also fixes the "Ask anything..." ASCII-vs-ellipsis mismatch).
 * - Home has no clickable "Back" node → dismiss the Settings sheet with the
 *   system Back press (Compose BackHandler intercepts it). The pinned Compose
 *   BOM (ui-test 1.7.8) has no `performShortcut`, so Espresso `pressBack()`
 *   is used (documented Step-0 fallback; espresso-core already a dependency).
 * - AI streaming wait is a bounded waitUntil (TTFT 1200 ms + per-char ticks
 *   exceed any fixed sleep on slow devices).
 *
 * Run with: ./gradlew :app:connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class GoldenPathTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext

        // Wipe all persisted data at process level before each test
        runBlocking {
            context.deleteDatabase("penguiniq.db")
            context.deleteDatabase("penguiniq.prefs")
            context.filesDir.resolve("attachments").deleteRecursively()
            context.filesDir.resolve("datastore").resolve("penguiniq").deleteRecursively()
        }
    }

    @After
    fun tearDown() {
        // Ensure activity is closed
        ActivityScenario.launch(MainActivity::class.java).use { }
    }

    private fun waitForText(text: String, substring: Boolean = false, timeoutMs: Long = 10_000) {
        composeTestRule.waitUntil(timeoutMillis = timeoutMs) {
            runCatching {
                composeTestRule.onNodeWithText(text, substring = substring).assertIsDisplayed()
            }.isSuccess
        }
    }

    @Test
    fun goldenPath() {
        // 1. Splash auto-advances -> first-run Home visible
        waitForText("Set up PenguinIQ", timeoutMs = 15_000)

        // 2. Open the welcome Settings sheet
        composeTestRule.onNodeWithText("Set up PenguinIQ").performClick()

        // Type fake API key (target the editable node, not the placeholder Text)
        composeTestRule.onNodeWithTag("api_key_field").performTextInput("AIzaSyK-test-key-123")

        // Open Class dropdown and select Class 11
        composeTestRule.onNodeWithText("Choose class").performClick()
        composeTestRule.onNodeWithText("Class 11").performClick()

        // Dismiss Settings via system Back (Home's top bar has Menu, no "Back" node)
        androidx.test.espresso.Espresso.pressBack()

        // 3. Home now shows three tool cards (isSetup flipped)
        waitForText("Answer Maker")
        composeTestRule.onNodeWithText("Exercise Maker").assertIsDisplayed()
        composeTestRule.onNodeWithText("Learner Buddy").assertIsDisplayed()

        // Click Answer Maker -> Chat screen opens
        composeTestRule.onNodeWithText("Answer Maker").performClick()
        composeTestRule.onNodeWithText("Choose subject").assertIsDisplayed()

        // 4. Open subject picker -> select Physics
        composeTestRule.onNodeWithText("Choose subject").performClick()
        composeTestRule.onNodeWithText("Physics").performClick()

        // Open chapter picker -> select Optics
        composeTestRule.onNodeWithText("Choose chapter").performClick()
        composeTestRule.onNodeWithText("Optics").performClick()

        // 5. Type question and send (target the editable node, not the placeholder Text)
        composeTestRule.onNodeWithTag("chat_input").performTextInput("Why does the sky look blue?")

        // Send icon becomes enabled
        composeTestRule.onNodeWithContentDescription("Send").assertIsEnabled()
        composeTestRule.onNodeWithContentDescription("Send").performClick()

        // User bubble appears
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // Wait for AI streaming completion (TTFT 1200ms + per-char ticks)
        waitForText("Refer", substring = true, timeoutMs = 30_000)

        // 6. New chat -> toast + Undo
        composeTestRule.onNodeWithContentDescription("New chat").performClick()
        composeTestRule.onNodeWithText("Chat cleared").assertIsDisplayed()

        // Undo restores session
        composeTestRule.onNodeWithText("Undo").performClick()
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // 7. Click History icon in chat TopBar -> History screen opens
        composeTestRule.onNodeWithContentDescription("History").performClick()
        composeTestRule.onNodeWithText("Answer Maker history").assertIsDisplayed()

        // Delete session: swipe row right → left -> confirmation dialog.
        // Phase 10: the row snaps back; only the dialog deletes.
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true)
            .performTouchInput { swipeLeft() }
        composeTestRule.onNodeWithTag("delete_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Delete this session?").assertIsDisplayed()

        // Cancel path: dialog gone, session stays.
        composeTestRule.onNodeWithTag("delete_cancel").performClick()
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // Confirm path: swipe again, Delete -> toast + undo.
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true)
            .performTouchInput { swipeLeft() }
        composeTestRule.onNodeWithTag("delete_confirm").performClick()
        composeTestRule.onNodeWithText("Session deleted").assertIsDisplayed()

        composeTestRule.onNodeWithText("Undo").performClick()
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // Verify content visible
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // 8. History Back returns to the chat it came from; a second Back
        // reaches Home (no unexplained double-pop).
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.onNodeWithTag("chat_input").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        waitForText("What are you studying?") // Home visible
    }
}
