package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.normalizeMathDelimiters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11R T-norm — conservative delimiter repair (§7), settled segments
 * only. Never touches fences, tables, balanced-$, currency, URLs, prose.
 * Idempotent: normalize(normalize(x)) == normalize(x).
 */
class Phase11RNormalizerTest {

    private fun idem(x: String) {
        assertEquals(normalizeMathDelimiters(x), normalizeMathDelimiters(normalizeMathDelimiters(x)))
    }

    @Test
    fun paren_bracket_delimiters_converted() {
        assertEquals(
            "Evaluate \$x^2\$ now",
            normalizeMathDelimiters("Evaluate \\(x^2\\) now"),
        )
        assertEquals(
            "See \$\$x^2\$\$ below",
            normalizeMathDelimiters("See \\[x^2\\] below"),
        )
    }

    @Test
    fun str_raw_int_line_wrapped() {
        // The reported shape: bare LaTeX with no $ delimiters.
        val got = normalizeMathDelimiters("Evaluate \\int_0^1 x^2\\,dx")
        assertTrue("got=[$got]", got.contains("\$\\int_0^1 x^2\\,dx\$"))
        idem("Evaluate \\int_0^1 x^2\\,dx")
    }

    @Test
    fun trig_identity_line_wrapped() {
        val got = normalizeMathDelimiters("Show that \\tan(3x)\\tan(2x) = 1")
        assertTrue("got=[$got]", '$' in got)
        idem("Show that \\tan(3x)\\tan(2x) = 1")
    }

    @Test
    fun currency_untouched() {
        assertEquals("\$5 and \$10", normalizeMathDelimiters("\$5 and \$10"))
        assertEquals("It costs \$5 today", normalizeMathDelimiters("It costs \$5 today"))
    }

    @Test
    fun code_fence_untouched() {
        val fence = "```\n\\int_0^1 x^2\\,dx\n```"
        assertEquals(fence, normalizeMathDelimiters(fence))
    }

    @Test
    fun already_delimited_untouched() {
        val s = "Evaluate \$x^2\$ and \$\$y_1\$\$ now"
        assertEquals(s, normalizeMathDelimiters(s))
    }

    @Test
    fun ambiguous_prose_untouched() {
        // No ^/_/= signal -> leave raw (false-positive worse than raw).
        assertEquals(
            "Recall \\alpha particles",
            normalizeMathDelimiters("Recall \\alpha particles"),
        )
        // Quoted prose -> ambiguous, leave raw.
        assertEquals(
            "He said \"\\sin x = 1\" loudly",
            normalizeMathDelimiters("He said \"\\sin x = 1\" loudly"),
        )
    }

    @Test
    fun table_rows_and_urls_untouched() {
        assertEquals(
            "| \\sin x | 1 |",
            normalizeMathDelimiters("| \\sin x | 1 |"),
        )
        assertEquals(
            "see https://x.y/\\int?a=1_2",
            normalizeMathDelimiters("see https://x.y/\\int?a=1_2"),
        )
    }

    @Test
    fun plain_text_identity_and_idempotent() {
        assertEquals("plain text", normalizeMathDelimiters("plain text"))
        idem("plain text")
        idem("Evaluate \$x^2\$ now")
        idem("10. Evaluate \\int_0^1 x^2\\,dx today")
    }
}
