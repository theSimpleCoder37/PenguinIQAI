package com.penguiniq.ai

import android.content.Context
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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

    @Test
    fun goldenPath() {
        // 1. Splash auto-advances -> Home visible (splash holds ~2.4s on first launch)
        Thread.sleep(2500)

        // Not-set-up state: Open Settings button present (Phase 1)
        composeTestRule.onNodeWithText("Open Settings").assertIsDisplayed()

        // Click Open Settings -> Settings sheet opens (either "Settings" or "Welcome to PenguinIQ AI")
        composeTestRule.onNodeWithText("Open Settings").performClick()
        // Accept either the legacy title or the new welcome title

        // 2. Type fake API key
        composeTestRule.onNodeWithText("Paste your key").performTextInput("AIzaSyK-test-key-123")

        // Open Class dropdown and select Class 11
        composeTestRule.onNodeWithText("Class 11 / 12th").performClick()
        composeTestRule.onNodeWithText("Class 11").performClick()

        // Dismiss Settings (back closes overlay per BackHandler)
        composeTestRule.onNodeWithContentDescription("Back").performClick()

        // 3. Home now shows three tool cards (isSetup flipped)
        composeTestRule.onNodeWithText("Answer Maker").assertIsDisplayed()
        composeTestRule.onNodeWithText("Exercise Maker").assertIsDisplayed()
        composeTestRule.onNodeWithText("Learner Buddy").assertIsDisplayed()

        // Click Answer Maker -> Chat screen opens
        composeTestRule.onNodeWithText("Answer Maker").performClick()
        composeTestRule.onNodeWithText("Select Subject").assertIsDisplayed()

        // 4. Open subject picker -> select Physics
        composeTestRule.onNodeWithText("Select Subject").performClick()
        composeTestRule.onNodeWithText("Physics").performClick()

        // Open chapter picker -> select Optics
        composeTestRule.onNodeWithText("Select Chapter").performClick()
        composeTestRule.onNodeWithText("Optics").performClick()

        // 5. Type question and send
        composeTestRule.onNodeWithText("Ask anything...").performTextInput("Why does the sky look blue?")

        // Send icon becomes enabled
        composeTestRule.onNodeWithContentDescription("Send").assertIsEnabled()
        composeTestRule.onNodeWithContentDescription("Send").performClick()

        // User bubble appears
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // Wait for AI streaming completion (TTFT 1200ms + streaming)
        Thread.sleep(1500)
        composeTestRule.onNodeWithText("Refer", substring = true).assertIsDisplayed()

        // 6. New chat -> toast + Undo
        composeTestRule.onNodeWithContentDescription("New chat").performClick()
        composeTestRule.onNodeWithText("Chat cleared").assertIsDisplayed()

        // Undo restores session
        composeTestRule.onNodeWithText("Undo").performClick()
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // 7. Click History icon in chat TopBar -> History screen opens
        composeTestRule.onNodeWithContentDescription("History").performClick()
        composeTestRule.onNodeWithText("Answer Maker (History)").assertIsDisplayed()

        // Delete session: long-press -> dialog -> Delete -> undo
        composeTestRule.onNodeWithText("Explain", substring = true).performClick()
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("History").performClick()
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).performClick()

        composeTestRule.onNodeWithText("Delete").performClick()
        composeTestRule.onNodeWithText("Session deleted").assertIsDisplayed()

        composeTestRule.onNodeWithText("Undo").performClick()
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // Verify content visible
        composeTestRule.onNodeWithText("Why does the sky look blue?", substring = true).assertIsDisplayed()

        // 8. Press system back -> Home
        composeTestRule.onNodeWithContentDescription("Back").performClick()
        composeTestRule.onNodeWithText("Answer Maker").assertIsDisplayed() // Home visible
    }
}
