package com.penguiniq.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Phase 6 — prompt asset contract.
 *
 * The three prompt assets are sent byte-for-byte as `system_instruction`.
 * These tests pin the properties the renderer depends on:
 *
 *   1. The shared OUTPUT CONTRACT block is present, identical, and complete
 *      in all three files (the app has no include mechanism, so the contract
 *      is duplicated verbatim — any drift is a real bug).
 *   2. Existing task-specific instructions are preserved (spot checks on
 *      each file's distinctive rules).
 *   3. No file is truncated and each remains within the validator's
 *      MAX_PROMPT_CHARS bound.
 *
 * Byte-level SHA changes are expected and handled at runtime: bundledPayload()
 * recomputes the hash, and Phase7RcPayloadTest prints the new Firebase value.
 */
class PromptContractTest {

    private val answer: String = asset("answer_maker_v2.txt")
    private val buddy: String = asset("buddy_prompt_v2.txt")
    private val exercise: String = asset("exercise_prompt_v2.txt")
    private val all = mapOf(
        "answer_maker_v2.txt" to answer,
        "buddy_prompt_v2.txt" to buddy,
        "exercise_prompt_v2.txt" to exercise,
    )

    private fun asset(name: String): String {
        val f = File("src/main/assets/prompts/$name")
        assertTrue("missing asset: $name", f.exists())
        return f.readText()
    }

    /** The contract body, identical in every asset (header numbering differs). */
    private fun contractBody(text: String): String? {
        val start = text.indexOf("## Mathematics")
        if (start < 0) return null
        val end = text.indexOf("# ", text.indexOf("Headings only when they aid navigation."))
        return if (end > start) text.substring(start, end).trim() else null
    }

    @Test
    fun contract_section_present_in_all_three() {
        for ((name, text) in all) {
            assertTrue(
                "$name must contain the OUTPUT CONTRACT section",
                text.contains("OUTPUT CONTRACT — MARKDOWN + LATEX"),
            )
        }
    }

    @Test
    fun contract_body_is_byte_identical_across_assets() {
        val bodies = all.mapValues { (name, text) ->
            contractBody(text) ?: throw AssertionError("$name has no contract body")
        }
        val reference = bodies.getValue("answer_maker_v2.txt")
        assertEquals(
            "buddy contract body must match answer's exactly",
            reference,
            bodies.getValue("buddy_prompt_v2.txt"),
        )
        assertEquals(
            "exercise contract body must match answer's exactly",
            reference,
            bodies.getValue("exercise_prompt_v2.txt"),
        )
    }

    @Test
    fun contract_covers_every_required_rule() {
        val reference = contractBody(answer) ?: throw AssertionError("no contract body")
        val required = listOf(
            // Mathematics
            "Inline math: `\$...\$`",
            "Display math: `\$\$...\$\$`",
            "Never use `\\(...\\)` or `\\[...\\]`",
            "Every delimiter must be closed",
            "\\begin{aligned}",
            "\\begin{cases}",
            // Tables
            "Valid GFM",
            "Never place display math",
            // Currency
            "Use ₹ for Indian rupees",
            "Never use `\$` for currency",
            // Code
            "Fenced code blocks",
            "Never wrap code in `\$` delimiters",
            // Readability
            "Bold keywords only",
            // Diagrams (SVG) — the renderer's contract. A missing rule here
            // means the model may emit ASCII art or an unsupported element
            // that the sanitizer drops, so the student loses the diagram.
            "## Diagrams (SVG)",
            "info string is exactly `svg`",
            "The block contains exactly ONE `<svg>` element",
            "`viewBox=\"0 0 W H\"`",
            "Always close the fence",
            "Self-close empty elements",
            "Escape `&` as `&amp;`",
            "Names are case-sensitive: `<linearGradient>`",
            "Elements ONLY",
            "NEVER use: `script`, `style`, `image`, `foreignObject`",
            "Never write `http://`, `https://` or `data:`",
            "`fill=\"none\"`",
            "`font-size` between 12 and 16",
            "Every `<text>` needs `x`, `y`, and `font-family=\"sans-serif\"`",
            "marker-end=\"url(#a)\"",
            "Plan the layout before drawing",
            "Every SVG starts with `<title>` (at most 60 characters)",
            "At most 90 drawn elements and at most 14000 characters",
            "NEVER use ASCII art",
            "refer to the textbook diagram instead",
        )
        for (rule in required) {
            assertTrue(
                "contract must state: $rule",
                reference.contains(rule),
            )
        }
    }

    @Test
    fun contract_does_not_contradict_existing_math_rules() {
        // Every asset already forbids \( \) and \[ \]. The contract repeats
        // that prohibition, so no contradiction is introduced — but assert it
        // explicitly so a future edit to either side is caught.
        for ((name, text) in all) {
            assertTrue(
                "$name must still forbid backslash-paren delimiters",
                text.contains("\\( ... \\)") || text.contains("\\(...\\)"),
            )
        }
    }

    @Test
    fun existing_instructions_preserved_answer() {
        // Distinctive answer-maker rules that must survive the edit.
        assertTrue(answer.contains("Brutal Desi Mentor"))
        assertTrue(answer.contains("MEMORY TRICK"))
        assertTrue(answer.contains("Maharashtra State Board HSC"))
        assertTrue(answer.contains("OUTPUT FORMAT"))
    }

    @Test
    fun answer_prompt_forbids_internal_source_ids() {
        // The answer body used to end with raw `source_id=CLS11_...` lines
        // duplicated by the app's citation chips. The prompt now asks for
        // labels only; the renderer supplies the full source details.
        assertTrue(answer.contains("Citation labels only"))
        assertTrue(answer.contains("Never print source_id="))
    }

    @Test
    fun existing_instructions_preserved_buddy() {
        assertTrue(buddy.contains("Brutal Desi Mentor"))
        assertTrue(buddy.contains("Simple Hinglish"))
        assertTrue(buddy.contains("DO NOT INVENT CONVERSATION MEMORY"))
        assertTrue(buddy.contains("Learner Buddy"))
    }

    @Test
    fun existing_instructions_preserved_exercise() {
        assertTrue(exercise.contains("Exercise Maker"))
        assertTrue(exercise.contains("Section A — Fundamentals"))
        assertTrue(exercise.contains("HSC STYLE"))
        assertTrue(exercise.contains("QUESTION WORDING"))
    }

    @Test
    fun assets_are_not_truncated_and_within_validator_bound() {
        val maxChars = 200_000 // MAX_PROMPT_CHARS in RemoteConfig.kt
        for ((name, text) in all) {
            assertTrue("$name must be non-trivial", text.length > 5_000)
            assertTrue("$name within validator bound", text.length <= maxChars)
            assertTrue(
                "$name must end with its final checklist marker",
                text.trimEnd().endsWith("Never expose this checklist."),
            )
        }
    }

    @Test
    fun final_check_section_is_last_and_renumbered() {
        assertEquals(1, Regex("# 24\\. FINAL INTERNAL CHECK").findAll(answer).count())
        assertEquals(1, Regex("# 22\\. FINAL INTERNAL CHECK").findAll(buddy).count())
        assertEquals(1, Regex("# 21\\. FINAL INTERNAL CHECK").findAll(exercise).count())
        // The contract must precede the final check in every file.
        for ((name, text) in all) {
            val contractIdx = text.indexOf("OUTPUT CONTRACT")
            val finalIdx = text.lastIndexOf("FINAL INTERNAL CHECK")
            assertTrue("$name: contract must precede final check", contractIdx in 0 until finalIdx)
        }
    }

    @Test
    fun contract_uses_no_include_directive() {
        // Sanity: the assets are loaded byte-for-byte; an include/import
        // directive would be sent to the model verbatim and do nothing.
        for ((name, text) in all) {
            assertFalse("$name must not use include directives", text.contains("{{include:"))
            assertFalse("$name must not use import directives", text.contains("{{import "))
        }
    }
}