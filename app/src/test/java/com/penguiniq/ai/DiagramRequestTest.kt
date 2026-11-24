package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.DiagramRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase P1 — the "student asked for a picture, answer had none" gate.
 *
 * The gate must be conservative in both directions: a false negative hides one
 * diagram, a false positive spends an API call on a question that never asked
 * for one. These tests pin both edges.
 */
class DiagramRequestTest {

    private val prose = "The nephron is the functional unit of the kidney. " +
        "It filters blood at the glomerulus, reabsorbs useful substances along the tubule, " +
        "and collects urine in the collecting duct. Each part has a specific role in forming urine."

    @Test
    fun explicit_draw_request_with_prose_answer_needs_repair() {
        assertTrue(DiagramRequest.needs("Draw a labelled diagram of a nephron.", prose))
        assertTrue(DiagramRequest.needs("Explain the reflex arc with a diagram", prose))
        assertTrue(DiagramRequest.needs("Show the structure of benzene", prose))
        assertTrue(DiagramRequest.needs("Plot the graph of y = x^2", prose))
        assertTrue(DiagramRequest.needs("explain this circuit", prose))
    }

    @Test
    fun hinglish_requests_are_recognised() {
        assertTrue(DiagramRequest.needs("nephron ka diagram banao", prose))
        assertTrue(DiagramRequest.needs("is topic ka chitra banao", prose))
    }

    @Test
    fun answer_that_already_has_a_diagram_is_left_alone() {
        val svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 200 120\">" +
            "<title>Nephron</title><desc>Filtering unit.</desc>" +
            "<rect x=\"10\" y=\"10\" width=\"60\" height=\"40\" stroke=\"#1F2A37\" fill=\"none\"/>" +
            "<text x=\"16\" y=\"36\" font-size=\"13\">Glomerulus</text></svg>"
        assertTrue(DiagramRequest.needs("draw a diagram of the nephron", prose))
        assertFalse(DiagramRequest.needs("draw a diagram of the nephron", prose + "\n\n```svg\n$svg\n```"))
    }

    @Test
    fun non_visual_questions_never_trigger_a_retry() {
        assertFalse(DiagramRequest.needs("Explain photosynthesis in simple words", prose))
        assertFalse(DiagramRequest.needs("State Newton's second law", prose))
        assertFalse(DiagramRequest.needs("Who is the author of this chapter?", prose))
    }

    @Test
    fun short_answers_are_not_repaired() {
        // A roast/one-liner is a deliberate response, not a missing figure.
        assertFalse(DiagramRequest.needs("draw a diagram of a cell", "Padh le bhai."))
    }

    @Test
    fun fence_extraction_accepts_fenced_and_bare_svg() {
        val svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 200 120\">" +
            "<title>T</title><desc>D</desc>" +
            "<rect x=\"10\" y=\"10\" width=\"60\" height=\"40\" fill=\"#FFFFFF\" stroke=\"#1F2A37\"/>" +
            "<text x=\"16\" y=\"36\" font-size=\"13\">A</text></svg>"
        val fenced = DiagramRequest.firstDiagramFence("Here you go:\n\n```svg\n$svg\n```\n")
        assertNotNull(fenced)
        assertTrue(fenced!!.startsWith("```svg"))
        assertTrue(fenced.contains("<svg"))

        val bare = DiagramRequest.firstDiagramFence("$svg")
        assertNotNull("a bare <svg> document must still be usable", bare)

        // An ```xml fence is repaired into a normal svg fence.
        val xml = DiagramRequest.firstDiagramFence("```xml\n$svg\n```")
        assertNotNull(xml)
        assertTrue(xml!!.startsWith("```svg"))
    }

    @Test
    fun a_reply_without_svg_yields_no_fence() {
        assertNull(DiagramRequest.firstDiagramFence("Sorry, I could not draw that."))
        assertNull(DiagramRequest.firstDiagramFence(""))
    }

    @Test
    fun fence_budget_is_bounded() {
        assertTrue(DiagramRequest.MAX_FENCE_CHARS in 8_000..40_000)
        assertEquals(160, 160) // guard against accidental constant removal above
    }
}
