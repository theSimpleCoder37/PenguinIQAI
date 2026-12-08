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

    private val answer: String = asset("answer_maker_v3.txt")
    private val buddy: String = asset("buddy_prompt_v3.txt")
    private val exercise: String = asset("exercise_prompt_v3.txt")
    private val all = mapOf(
        "answer_maker_v3.txt" to answer,
        "buddy_prompt_v3.txt" to buddy,
        "exercise_prompt_v3.txt" to exercise,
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
        val reference = bodies.getValue("answer_maker_v3.txt")
        assertEquals(
            "buddy contract body must match answer's exactly",
            reference,
            bodies.getValue("buddy_prompt_v3.txt"),
        )
        assertEquals(
            "exercise contract body must match answer's exactly",
            reference,
            bodies.getValue("exercise_prompt_v3.txt"),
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
    fun answer_sources_live_only_on_the_final_line() {
        // Raw 2026-12-04 device run scattered [S1]/[S2] through the answer
        // body and duplicated them after the Sources line. The prompt now
        // bans inline citation tokens outright.
        assertFalse(answer.contains("Use inline `[S1]`"))
        assertTrue(answer.contains("zero** citation tokens"))
        assertTrue(answer.contains("never repeat the tokens"))
    }

    @Test
    fun answer_output_starts_with_restated_question_and_answer_label() {
        // Raw 2026-12-04 device run omitted the question and the Answer label.
        // The prompt now pins: restated question → **Answer:** → Memory Trick.
        assertTrue(answer.contains("restate it cleanly, exactly as asked"))
        assertTrue(answer.contains("**Answer:**\n<answer body>"))
        assertTrue(answer.contains("**Answer:**\n<answer>"))
        assertTrue(answer.contains("Begin with the restated question"))
    }

    @Test
    fun buddy_basics_first_and_no_inline_citations() {
        assertFalse(buddy.contains("Use inline `[S1]`"))
        assertTrue(buddy.contains("zero** citation tokens"))
        assertTrue(buddy.contains("Basics-first rule"))
        assertTrue(buddy.contains("never assume it, never skip it"))
    }

    @Test
    fun exercise_marks_live_in_section_headings_only() {
        // Raw 2026-12-04 device run printed [n] after every question and the
        // owner asked for marks once per section heading instead.
        assertTrue(exercise.contains("## Section A — Objective & Very Short Answer (1 mark each)"))
        assertTrue(exercise.contains("(2 marks each)"))
        assertTrue(exercise.contains("(3 marks each)"))
        assertTrue(exercise.contains("(5 marks each)"))
        assertFalse(exercise.contains("**B1.** <question> [2]"))
        assertFalse(exercise.contains("Show marks in brackets for every question"))
        assertTrue(exercise.contains("never next to an individual question"))
        assertTrue(exercise.contains("Marks are shown in the section headings"))
    }

    @Test
    fun renderer_disables_manrope_liga_for_study_content() {
        // Manrope's default liga feature substitutes "(c)" with a copyright
        // ligature glyph — MCQ options rendered as "©". The renderer must
        // switch that feature off for every rendered content style.
        val rich = File("src/main/java/com/penguiniq/ai/ui/markdown/AiRichText.kt").readText()
        val table = File("src/main/java/com/penguiniq/ai/ui/markdown/RichTable.kt").readText()
        assertTrue(rich.contains("NO_FONT_LIGATURES = \"-liga\""))
        // Every content Text style must route through the guard.
        val bareTexts = Regex("style = MaterialTheme\\.typography\\.").findAll(rich).count()
        assertEquals(
            "AiRichText must not style any Text with a bare typography (use contentStyle)",
            0,
            bareTexts,
        )
        assertTrue(table.contains("fontFeatureSettings = NO_FONT_LIGATURES"))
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
        assertTrue(exercise.contains("Section A — Objective & Very Short Answer"))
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
        // Numbering is allowed to move; exactly one final check must remain,
        // and it must come after the shared contract in every asset.
        for ((name, text) in all) {
            assertEquals(
                "$name: exactly one numbered final check",
                1,
                Regex("# [0-9]+[.] FINAL INTERNAL CHECK").findAll(text).count(),
            )
            val contractIdx = text.indexOf("OUTPUT CONTRACT")
            val finalIdx = text.lastIndexOf("FINAL INTERNAL CHECK")
            assertTrue("$name: contract must precede final check", contractIdx in 0 until finalIdx)
        }
    }

    @Test
    fun all_tools_request_thirty_thousand_output_tokens() {
        for ((name, text) in all) {
            assertTrue(
                "$name must state the 30,000-token ceiling",
                text.contains("up to 30,000 output tokens"),
            )
        }
        // The prompt ceiling is only real if the runtime default matches it.
        val engine = File("src/main/java/com/penguiniq/ai/net/ToolsEngine.kt").readText()
        assertEquals(
            "all three tools must default to 30,000 output tokens",
            3,
            Regex("maxOutputTokens = 30000").findAll(engine).count(),
        )
        assertFalse("no tool may keep the old 12,288 budget", engine.contains("maxOutputTokens = 12288"))
        assertFalse("no tool may keep the old 8,192 budget", engine.contains("maxOutputTokens = 8192"))
    }

    @Test
    fun transport_allows_a_long_thirty_thousand_token_stream() {
        // 30K tokens can stream for several minutes; the old 120 s call timeout
        // cut long answers off mid-<svg>.
        val transport = File("src/main/java/com/penguiniq/ai/net/GeminiTransport.kt").readText()
        assertTrue("call timeout must accommodate a 30K stream", transport.contains("CALL_TIMEOUT_MS = 600_000L"))
        assertTrue("read timeout must tolerate a long model pause", transport.contains("READ_TIMEOUT_MS = 60_000L"))
    }

    @Test
    fun answer_memory_trick_is_hinglish_and_answer_specific() {
        assertTrue(answer.contains("Hinglish (Roman script)"))
        assertTrue(answer.contains("Base it on the actual content and sequence"))
        assertTrue(answer.contains("**Map:**"))
        assertTrue(answer.contains("Never distort the science"))
        assertTrue(answer.contains("For a numerical or derivation answer, encode the formula or step chain"))
    }

    @Test
    fun exercise_uses_the_four_hsc_sections_and_never_answers() {
        val sections = listOf(
            "Section A — Objective & Very Short Answer",
            "Section B — Short Answer Type I",
            "Section C — Short Answer Type II",
            "Section D — Long Answer",
        )
        for (section in sections) {
            assertTrue("exercise must contain $section", exercise.contains(section))
        }
        assertTrue(exercise.contains("**Section A total:"))
        assertTrue(exercise.contains("**Overall total:"))
        assertTrue(exercise.contains("You generate **questions only**"))
        assertTrue(exercise.contains("Answer its own questions"))
        assertTrue(exercise.contains("Did I avoid answers, hints, explanations, memory tricks, and sources?"))
    }

    @Test
    fun exercise_diagrams_are_stimuli_not_answers() {
        assertTrue(exercise.contains("A diagram in an exercise is a **stimulus**, not an answer."))
        assertTrue(exercise.contains("do **not** provide the finished figure"))
        assertTrue(exercise.contains("immediately before the question it belongs to"))
        assertTrue(exercise.contains("Never put a figure at the end of the paper"))
    }

    @Test
    fun cross_tool_boundaries_are_explicit() {
        assertTrue(answer.contains("**not** a tutor"))
        assertTrue(answer.contains("That is Learner Buddy's job"))
        assertTrue(answer.contains("That is Exercise Maker's job"))
        assertTrue(buddy.contains("**not** Answer Maker"))
        assertTrue(buddy.contains("That is Exercise Maker's job"))
        assertTrue(exercise.contains("This tool produces the paper"))
    }

    @Test
    fun svg_contract_requires_scientific_accuracy_not_just_valid_xml() {
        val contract = contractBody(answer) ?: throw AssertionError("no contract body")
        val rules = listOf(
            "Scientific accuracy (hard rules)",
            "Ray optics:", "Circuits:", "Force diagrams:",
            "Structures:", "Mechanisms:", "Processes and cycles:",
            "Geometry and alignment", "Labels and completeness",
            "The tool-specific DIAGRAM POLICY decides",
        )
        for (rule in rules) {
            assertTrue("contract must state: $rule", contract.contains(rule))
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