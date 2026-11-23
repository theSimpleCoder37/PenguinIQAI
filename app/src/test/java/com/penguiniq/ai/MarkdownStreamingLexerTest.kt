package com.penguiniq.ai

import com.penguiniq.ai.ui.markdown.normalizeMathDelimiters
import com.penguiniq.ai.ui.markdown.splitForStreaming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 2 — streaming boundary scanner. Pure JVM.
 *
 * Every test below pins a defect that existed in the pre-Phase-2 scanner:
 * fence length was ignored, dollars inside fenced code were counted as
 * math, and inline-code runs were tracked per character instead of per
 * delimiter run.
 */
class MarkdownStreamingLexerTest {

    private fun settled(input: String): List<String> = splitForStreaming(input).first
    private fun active(input: String): String = splitForStreaming(input).second

    // ---- fence length ----

    @Test
    fun four_tick_fence_is_not_closed_by_three_ticks() {
        val text = "````\ncode\n```\n\nmore\n````\nTail"
        val (s, a) = splitForStreaming(text)
        assertTrue("3-tick line must not close a 4-tick fence; settled=$s", s.isEmpty())
        assertEquals(text, a)
    }

    @Test
    fun matching_four_tick_fence_closes_normally() {
        val text = "````\ncode\n````\n\nTail live"
        assertEquals(listOf("````\ncode\n````"), settled(text))
        assertEquals("Tail live", active(text))
    }

    @Test
    fun tilde_fence_not_closed_by_backticks() {
        val text = "~~~\ncode\n```\n\nmore\n~~~\nTail"
        val (s, a) = splitForStreaming(text)
        assertTrue("backticks must not close a tilde fence; settled=$s", s.isEmpty())
        assertEquals(text, a)
    }

    @Test
    fun fence_with_info_string_opens() {
        val text = "Intro.\n\n```kotlin\nval x = 1\n```\n\nTail"
        assertEquals(
            listOf("Intro.", "```kotlin\nval x = 1\n```"),
            settled(text),
        )
        assertEquals("Tail", active(text))
    }

    // ---- dollars inside fences are not math ----

    @Test
    fun dollars_inside_fence_do_not_block_settlement() {
        val text = "Intro.\n\n```\nprice \$5\n```\nTail"
        assertEquals(listOf("Intro."), settled(text))
        assertEquals("```\nprice \$5\n```\nTail", active(text))
    }

    // ---- inline-code run lengths ----

    @Test
    fun single_backtick_inline_code_hides_dollars() {
        val text = "Intro `\$5` done\n\nTail"
        assertEquals(listOf("Intro `\$5` done"), settled(text))
        assertEquals("Tail", active(text))
    }

    @Test
    fun double_backtick_inline_code_hides_dollars() {
        val text = "Intro ``a \$ b`` done\n\nTail"
        assertEquals(listOf("Intro ``a \$ b`` done"), settled(text))
        assertEquals("Tail", active(text))
    }

    // ---- escapes ----

    @Test
    fun escaped_dollar_is_not_math() {
        val text = "Intro \\\$5 done\n\nTail"
        assertEquals(listOf("Intro \\\$5 done"), settled(text))
        assertEquals("Tail", active(text))
    }

    // ---- preserved behavior ----

    @Test
    fun unclosed_display_math_keeps_tail_active() {
        val text = "Q done.\n\nSee \$\$\\frac{a}{b}"
        assertEquals(listOf("Q done."), settled(text))
        assertEquals("See \$\$\\frac{a}{b}", active(text))
    }

    @Test
    fun ordinary_blank_line_split_still_works() {
        val (s, a) = splitForStreaming("Para one.\n\nPara two so far")
        assertEquals(listOf("Para one."), s)
        assertEquals("Para two so far", a)
    }

    // ---- normalizer shares the same lexer ----

    @Test
    fun normalizer_leaves_four_tick_fence_body_untouched() {
        val input = "````\n\\(x\\)\n```\n\\(y\\)\n````"
        // A 3-tick line inside a 4-tick fence is content, so neither \\(x\\)
        // nor \\(y\\) may be converted to math delimiters.
        assertEquals(input, normalizeMathDelimiters(input))
    }

    @Test
    fun normalizer_still_converts_outside_fences() {
        assertEquals(
            "Evaluate \$x^2\$ now",
            normalizeMathDelimiters("Evaluate \\(x^2\\) now"),
        )
    }

    @Test
    fun normalizer_currency_and_plain_behavior_preserved() {
        assertEquals("It costs \$5 today", normalizeMathDelimiters("It costs \$5 today"))
        assertEquals("plain text", normalizeMathDelimiters("plain text"))
    }
}