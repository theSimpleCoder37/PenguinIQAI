package com.penguiniq.ai

import com.penguiniq.ai.net.cleanGeneratedTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Batch 5A (#10) — pure-JVM tests for the title cleaner. These pin every
 * model-side failure mode we clean: quotes, prefixes, multi-line, overlong,
 * and blank output.
 */
class SessionTitleTest {

    @Test
    fun clean_keeps_simple_title() {
        assertEquals("Ionic vs Covalent Bonds", cleanGeneratedTitle("Ionic vs Covalent Bonds"))
    }

    @Test
    fun clean_strips_double_quotes() {
        assertEquals("Ionic vs Covalent Bonds", cleanGeneratedTitle("\"Ionic vs Covalent Bonds\""))
    }

    @Test
    fun clean_strips_single_quotes() {
        assertEquals("Trigonometry Basics", cleanGeneratedTitle("'Trigonometry Basics'"))
    }

    @Test
    fun clean_strips_curly_quotes() {
        assertEquals(
            "Ohm's Law Derivations",
            cleanGeneratedTitle("\u201COhm's Law Derivations\u201D"),
        )
    }

    @Test
    fun clean_strips_title_prefix() {
        assertEquals("Newton's Third Law", cleanGeneratedTitle("Title: Newton's Third Law"))
        assertEquals("Newton's Third Law", cleanGeneratedTitle("TITLE: Newton's Third Law"))
        assertEquals("Newton's Third Law", cleanGeneratedTitle("Title:Newton's Third Law"))
    }

    @Test
    fun clean_takes_first_non_empty_line() {
        assertEquals(
            "Mole Concept",
            cleanGeneratedTitle("Mole Concept\n\nThis question is about..."),
        )
    }

    @Test
    fun clean_strips_trailing_punctuation() {
        assertEquals("Photosynthesis Overview", cleanGeneratedTitle("Photosynthesis Overview."))
        assertEquals("Cell Structure", cleanGeneratedTitle("Cell Structure;"))
        assertEquals("Redox Reactions", cleanGeneratedTitle("Redox Reactions :"))
    }

    @Test
    fun clean_caps_at_40_chars_on_word_boundary() {
        // 60-char input: cap should trim to a word boundary near 40.
        val long = "Explain the fundamental principles of electromagnetic induction"
        val out = cleanGeneratedTitle(long)
        assertEquals(
            "Explain the fundamental principles of",
            out,
        )
        // Sanity: never over 40 chars.
        assert(out!!.length <= 40)
    }

    @Test
    fun clean_returns_null_for_blank() {
        assertNull(cleanGeneratedTitle(""))
        assertNull(cleanGeneratedTitle("   \n\n   "))
        assertNull(cleanGeneratedTitle("\"\"")) // quotes-only, strips to blank
    }

    @Test
    fun clean_handles_prefix_and_quotes_together() {
        // Model that ignores both rules at once — the cleaner must chain them.
        assertEquals(
            "Rotational Dynamics",
            cleanGeneratedTitle("Title: \"Rotational Dynamics\""),
        )
    }

    @Test
    fun clean_strips_leading_and_trailing_whitespace_and_newlines() {
        assertEquals(
            "Kinematics Basics",
            cleanGeneratedTitle("  \n  Kinematics Basics  \n  "),
        )
    }
}