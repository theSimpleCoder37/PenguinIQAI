package com.penguiniq.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.penguiniq.ai.ui.markdown.AiRichText
import com.penguiniq.ai.ui.markdown.KsvgDiagramRenderer
import kotlinx.coroutines.runBlocking
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.ThemePref
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase SVG-M3/M5 — device evidence that AI markdown containing ```svg fences
 * renders as real diagrams.
 *
 * These tests deliberately bypass the network: they render `AiRichText` with a
 * fixed message body, which is exactly what the chat bubble renders after a
 * stream settles. Pixel assertions prove KSVG actually drew ink, not just a
 * placeholder card.
 */
@RunWith(AndroidJUnit4::class)
class DiagramRenderTest {

    @get:Rule
    val compose = createComposeRule()

    private val svg = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 180">
          <title>Flow</title>
          <desc>Box A points to box B</desc>
          <rect x="8" y="40" width="120" height="70" rx="8" fill="#E8F1FF" stroke="#1F2A37" stroke-width="2"/>
          <text x="24" y="82" font-family="sans-serif" font-size="16" fill="#1F2A37">A</text>
          <line x1="132" y1="75" x2="188" y2="75" stroke="#1F2A37" stroke-width="3"/>
          <polygon points="188,75 176,69 176,81" fill="#1F2A37"/>
          <rect x="192" y="40" width="120" height="70" rx="8" fill="#FFFFFF" stroke="#2563EB" stroke-width="2"/>
          <text x="208" y="82" font-family="sans-serif" font-size="16" fill="#2563EB">B</text>
        </svg>
    """.trimIndent()

    private fun show(markdown: String, streaming: Boolean = false) {
        compose.setContent {
            PenguinIQTheme(themePref = ThemePref.LIGHT) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(12.dp),
                ) {
                    AiRichText(text = markdown, streaming = streaming)
                }
            }
        }
    }

    private fun fenced(body: String) = "```svg\n$body\n```"

    @Test
    fun diagram_after_text_renders_and_draws_ink() {
        show("The signal travels from A to B.\n\n${fenced(svg)}\n\nThat is the whole path.")
        compose.waitForIdle()

        compose.onNodeWithText("The signal travels from A to B.", substring = true).assertExists()
        compose.onNodeWithTag("diagram-0").assertExists()
        compose.onNodeWithContentDescription("Flow").assertExists()

        val pixels = compose.onNodeWithTag("diagram-0").captureToImage().toPixelMap()
        var dark = 0
        var total = 0
        for (y in 0 until pixels.height step 2) {
            for (x in 0 until pixels.width step 2) {
                total++
                val c = pixels[x, y]
                if (c.red < 0.75f && c.green < 0.75f && c.blue < 0.85f) dark++
            }
        }
        // Measured on TB336FU: ~3700 ink pixels for this fixture. A blank card
        // (parse failure / placeholder) has ~0 because only the 1 dp border and
        // the muted note draw, so a 0.25% floor still proves real vector ink.
        assertTrue("expected KSVG ink inside the card (dark=$dark/$total)", dark > total / 400)
    }

    @Test
    fun dense_diagram_with_gradients_clip_and_reuse_draws_ink() {
        // The prompt allows gradients, clipPath, <use> and transforms. This is
        // the "complex svg renders seamlessly" guard: if KSVG silently no-ops
        // on one of these, the card would look empty and the student loses the
        // figure with no error.
        val complex = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 480 260">
              <title>Photosynthesis</title>
              <desc>Light energy reaches the chloroplast and sugar is formed.</desc>
              <defs>
                <radialGradient id="sun"><stop offset="0" stop-color="#0EA5E9"/><stop offset="1" stop-color="#E8F1FF"/></radialGradient>
                <marker id="a" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="6" markerHeight="6" orient="auto"><path d="M0,0 L10,5 L0,10 z" fill="#1F2A37"/></marker>
                <clipPath id="clip"><rect x="8" y="8" width="464" height="244" rx="10"/></clipPath>
              </defs>
              <g clip-path="url(#clip)">
                <rect x="8" y="8" width="464" height="244" rx="10" fill="#FFFFFF" stroke="#1F2A37" stroke-width="2"/>
                <circle cx="80" cy="70" r="38" fill="url(#sun)" stroke="#1F2A37" stroke-width="2"/>
                <line x1="120" y1="70" x2="176" y2="70" stroke="#1F2A37" stroke-width="2" marker-end="url(#a)"/>
                <rect id="leaf" x="180" y="40" width="150" height="60" rx="8" fill="#E8F1FF" stroke="#1F2A37" stroke-width="2"/>
                <text x="194" y="68" font-family="sans-serif" font-size="14" fill="#1F2A37">Chloroplast</text>
                <text x="194" y="88" font-family="sans-serif" font-size="12" fill="#6B7280"><tspan x="194">6CO2 + 6H2O</tspan></text>
                <use href="#leaf" transform="translate(0 90)"/>
                <text x="420" y="220" font-family="sans-serif" font-size="12" fill="#1F2A37" transform="rotate(-90 420 220)">Oxygen</text>
                <rect x="24" y="180" width="120" height="40" rx="6" fill="#E8F1FF" stroke="#2563EB" stroke-width="1.5"/>
                <text x="40" y="206" font-family="sans-serif" font-size="13" fill="#2563EB">Glucose</text>
              </g>
            </svg>
        """.trimIndent()
        show("Energy flow:\n\n${fenced(complex)}")
        compose.waitForIdle()
        compose.onNodeWithTag("diagram-0").assertExists()
        compose.onNodeWithContentDescription("Photosynthesis").assertExists()

        val pixels = compose.onNodeWithTag("diagram-0").captureToImage().toPixelMap()
        var dark = 0
        var total = 0
        for (y in 0 until pixels.height step 2) {
            for (x in 0 until pixels.width step 2) {
                total++
                val c = pixels[x, y]
                if (c.red < 0.75f && c.green < 0.75f && c.blue < 0.85f) dark++
            }
        }
        assertTrue("complex diagram drew no ink (dark=$dark/$total)", dark > total / 400)
    }

    @Test
    fun diagram_letterboxes_instead_of_stretching() = runBlocking {
        // A 2:1 document drawn into a square viewport must keep that ratio and
        // letterbox (default xMidYMid meet). This guards the drawable path:
        // a wrong viewport would stretch or clip the figure even though the
        // ink-count tests above still pass.
        val wide = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 50">
              <rect x="0" y="0" width="100" height="50" fill="#000000"/>
            </svg>
        """.trimIndent()
        val parsed = KsvgDiagramRenderer.parse(wide)!!
        val bitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        KsvgDiagramRenderer.draw(parsed, Canvas(bitmap))

        // The rendered band is 200 x 100, centred vertically: y = 50..150.
        assertTrue("top letterbox must stay transparent", bitmap.getPixel(100, 10) == 0)
        assertTrue("diagram centre must be drawn", bitmap.getPixel(100, 100) != 0)
        assertTrue("bottom letterbox must stay transparent", bitmap.getPixel(100, 190) == 0)
    }

    @Test
    fun diagram_at_start_and_multiple_diagrams_keep_order() {
        show("${fenced(svg)}\n\nBetween the two.\n\n${fenced(svg)}")
        compose.waitForIdle()
        compose.onNodeWithTag("diagram-0").assertExists()
        compose.onNodeWithTag("diagram-1").assertExists()
    }

    @Test
    fun open_fence_while_streaming_shows_pending_card_not_xml() {
        // AiRichText intentionally requests one frame at a time while streaming.
        // Auto-advancing the test clock therefore never reaches idle; drive it
        // manually and assert the synchronously-composed pending card.
        compose.mainClock.autoAdvance = false
        show("Look at this:\n\n```svg\n<svg xmlns=\"http://www.w3.org/2000/svg\"><rect", streaming = true)
        compose.onNodeWithText("Drawing diagram…").assertExists()
        compose.onNodeWithText("<svg", substring = true).assertDoesNotExist()
    }

    @Test
    fun malformed_diagram_shows_friendly_card() {
        show("Broken:\n\n${fenced("<svg xmlns=\"http://www.w3.org/2000/svg\"><rect x=\"1\"</svg>")}")
        compose.waitForIdle()
        compose.onNodeWithText("This diagram couldn't be drawn.").assertExists()
        compose.onNodeWithText("<rect", substring = true).assertDoesNotExist()
    }

    @Test
    fun unclosed_diagram_at_settle_says_incomplete() {
        show("Truncated:\n\n```svg\n<svg xmlns=\"http://www.w3.org/2000/svg\"><rect")
        compose.waitForIdle()
        compose.onNodeWithText("Diagram incomplete — try regenerating.").assertExists()
    }

    @Test
    fun tapping_the_diagram_opens_fullscreen() {
        show("${fenced(svg)}\n\nAfter.")
        compose.waitForIdle()
        compose.onNodeWithTag("diagram-0").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Close diagram").assertExists()
    }
}
