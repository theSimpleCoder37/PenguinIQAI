package com.penguiniq.ai

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.penguiniq.ai.ui.markdown.Inline
import com.penguiniq.ai.ui.markdown.MAX_MARKDOWN_CHARS
import com.penguiniq.ai.ui.markdown.MdBlock
import com.penguiniq.ai.ui.markdown.MdTextStyle
import com.penguiniq.ai.ui.markdown.parseInline
import com.penguiniq.ai.ui.markdown.parseMarkdown
import com.penguiniq.ai.ui.markdown.plainText
import com.penguiniq.ai.ui.markdown.renderTableText
import com.penguiniq.ai.ui.markdown.toAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 11 — in-house Markdown: subset goldens, edge cases, streaming
 * prefixes, copy contract, table layout. All JVM-level (pure parser/render).
 */
class Phase11MarkdownTest {

    // ---- §1 table goldens ----

    @Test
    fun bold_basic() {
        val blocks = parseMarkdown("**Answer:** hello")
        assertEquals(1, blocks.size)
        val p = blocks[0] as MdBlock.Paragraph
        assertEquals(
            listOf(Inline.Bold(listOf(Inline.Text("Answer:"))), Inline.Text(" hello")),
            p.inlines,
        )
    }

    @Test
    fun italic_star_and_underscore() {
        val inlines = parseInline("*it* and _that_")
        assertEquals(
            listOf(
                Inline.Italic(listOf(Inline.Text("it"))),
                Inline.Text(" and "),
                Inline.Italic(listOf(Inline.Text("that"))),
            ),
            inlines,
        )
    }

    @Test
    fun inline_code_literal_inside() {
        val inlines = parseInline("use `**x**` here")
        assertEquals(
            listOf(Inline.Text("use "), Inline.Code("**x**"), Inline.Text(" here")),
            inlines,
        )
    }

    @Test
    fun code_fence_keeps_markers_literal() {
        val blocks = parseMarkdown("```\n**not bold** and \$x\$\n```")
        val code = blocks.single() as MdBlock.CodeBlock
        assertEquals("**not bold** and \$x\$", code.code)
        // unterminated fence → rest is code, never crashes
        val open = parseMarkdown("```python\nprint(1)")
        assertEquals("print(1)", (open.single() as MdBlock.CodeBlock).code)
        assertEquals("python", (open.single() as MdBlock.CodeBlock).lang)
    }

    @Test
    fun headings_levels_and_tag_plain() {
        val blocks = parseMarkdown("# H1\n## H2\n### H3\n#tag plain")
        assertEquals(1, (blocks[0] as MdBlock.Heading).level)
        assertEquals(2, (blocks[1] as MdBlock.Heading).level)
        assertEquals(3, (blocks[2] as MdBlock.Heading).level)
        val plain = blocks[3] as MdBlock.Paragraph
        assertEquals("#tag plain", plain.inlines.plainText())
    }

    @Test
    fun numbered_list_keeps_numbers() {
        val blocks = parseMarkdown("1. Define drift.\n2. State its unit.\n10. Extra.")
        val list = blocks.single() as MdBlock.Numbered
        assertEquals(listOf("1", "2", "10"), list.numbers)
        assertEquals("Define drift.", list.items[0].plainText())
        // decimal version numbers are not lists
        val plain = parseMarkdown("2.5 is just a number").single() as MdBlock.Paragraph
        assertEquals("2.5 is just a number", plain.inlines.plainText())
    }

    @Test
    fun bullet_list_dash_and_star() {
        val dash = parseMarkdown("- alpha\n- beta").single() as MdBlock.Bullets
        assertEquals(2, dash.items.size)
        assertEquals("alpha", dash.items[0].plainText())
        val star = parseMarkdown("* alpha").single() as MdBlock.Bullets
        assertEquals("alpha", star.items[0].plainText())
    }

    @Test
    fun blockquote_and_rule() {
        val blocks = parseMarkdown("> Remember FMA.\n\n---")
        assertEquals(listOf(Inline.Text("Remember FMA.")), (blocks[0] as MdBlock.Quote).inlines)
        assertTrue(blocks[1] is MdBlock.Divider)
    }

    @Test
    fun inline_math_single_char() {
        assertEquals(listOf(Inline.Math("x")), parseInline("\$x\$"))
    }

    @Test
    fun display_math_multiline() {
        val blocks = parseMarkdown("\$\$\nF = ma\n\$\$")
        assertEquals("F = ma", (blocks.single() as MdBlock.MathBlock).latex)
        // unterminated → rest is math (snapped on final)
        val open = parseMarkdown("\$\$\nE = mc^2")
        assertEquals("E = mc^2", (open.single() as MdBlock.MathBlock).latex)
    }

    @Test
    fun link_like_text_stays_literal() {
        val inlines = parseInline("see [guide](http://x) now")
        assertEquals(1, inlines.size)
        assertEquals("see [guide](http://x) now", (inlines[0] as Inline.Text).s)
    }

    @Test
    fun table_shape() {
        val blocks = parseMarkdown("| Concept | Unit |\n|---|---|\n| Force | newton |\n| Work | joule |")
        val table = blocks.single() as MdBlock.Table
        assertEquals(listOf("Concept", "Unit"), table.headers)
        assertEquals(2, table.rows.size)
        assertEquals(listOf("Work", "joule"), table.rows[1])
        // no separator row → plain paragraphs, never a table
        val plain = parseMarkdown("| a | b |\n| c | d |")
        assertTrue(plain.all { it is MdBlock.Paragraph })
    }

    // ---- §5 edge cases ----

    @Test
    fun unmatched_bold_stays_literal() {
        val inlines = parseInline("**bo")
        assertEquals(listOf(Inline.Text("**bo")), inlines)
    }

    @Test
    fun nested_bold_in_italic_scope() {
        val inlines = parseInline("**bo *it* ld**")
        assertEquals(
            listOf(
                Inline.Bold(
                    listOf(
                        Inline.Text("bo "),
                        Inline.Italic(listOf(Inline.Text("it"))),
                        Inline.Text(" ld"),
                    ),
                ),
            ),
            inlines,
        )
    }

    @Test
    fun currency_line_stays_plain() {
        val inlines = parseInline("It costs \$5 and \$10 today")
        assertEquals(1, inlines.size)
        assertEquals("It costs \$5 and \$10 today", (inlines[0] as Inline.Text).s)
    }

    @Test
    fun lone_dollar_stays_plain() {
        assertEquals(listOf(Inline.Text("Price \$5")), parseInline("Price \$5"))
    }

    @Test
    fun snake_case_guard() {
        assertEquals(listOf(Inline.Text("some_var_name")), parseInline("some_var_name"))
    }

    @Test
    fun list_inside_quote_plain() {
        val quote = parseMarkdown("> - alpha").single() as MdBlock.Quote
        assertEquals("- alpha", quote.inlines.plainText())
    }

    @Test
    fun crlf_tabs_emoji_hinglish() {
        val blocks = parseMarkdown("1. friction kya hai? 🤔\r\n2. g aur G\tbatao")
        val list = blocks.single() as MdBlock.Numbered
        assertEquals(2, list.items.size)
        assertEquals("friction kya hai? 🤔", list.items[0].plainText())
        assertEquals("g aur G\tbatao", list.items[1].plainText())
    }

    @Test
    fun refer_line_splits_and_flags() {
        val blocks = parseMarkdown("Some answer text.\nRefer Fig 4.2 in your textbook.")
        assertEquals(2, blocks.size)
        val refer = blocks[1] as MdBlock.Paragraph
        assertTrue(refer.isRefer)
    }

    @Test
    fun chemical_notation_passes_through() {
        val annotated = listOf(Inline.Text("H2O and CO2 react")).toAnnotatedString()
        assertTrue(annotated.spanStyles.isEmpty())
        assertEquals("H2O and CO2 react", annotated.text)
    }

    @Test
    fun oversize_input_plain_fallback() {
        val big = "x".repeat(MAX_MARKDOWN_CHARS + 1)
        val blocks = parseMarkdown(big)
        assertEquals(1, blocks.size)
        assertEquals(big, (blocks[0] as MdBlock.Paragraph).inlines.plainText())
    }

    @Test
    fun very_long_line_parses() {
        val blocks = parseMarkdown("y".repeat(10_000))
        assertEquals(1, blocks.size)
    }

    // ---- answer/exercise samples ----

    @Test
    fun answer_sample_labels_bold() {
        val src = "**Question:** What is inertia?\n\n**Answer:**\n\nIt resists change.\n\n**Memory Trick:**\n\nThink still bus.\n\n**Sources:**\n\n- [S1] Laws of Motion"
        val blocks = parseMarkdown(src)
        val first = (blocks[0] as MdBlock.Paragraph).inlines
        assertTrue(first[0] is Inline.Bold)
        assertTrue(blocks.any { it is MdBlock.Bullets })
    }

    @Test
    fun exercise_sample_headings_and_lists() {
        val src = "### Section A — MCQ\n\n1. Define drift.\n2. State its unit."
        val blocks = parseMarkdown(src)
        assertEquals(3, (blocks[0] as MdBlock.Heading).level)
        assertTrue(blocks[1] is MdBlock.Numbered)
    }

    // ---- streaming prefixes: never crash, final equals full ----

    @Test
    fun streaming_prefixes_stable() {
        val full = "**Question:** What is \$F = ma\$?\n\n**Answer:**\n\nNewton's law:\n\n\$\$F = ma\$\$\n\n1. Mass times acceleration.\n2. Unit newton.\n\n- note one\n\n> Remember FMA.\n\nRefer Fig 4.2."
        val expected = parseMarkdown(full)
        var i = 7
        while (i < full.length) {
            parseMarkdown(full.substring(0, i)) // must not throw
            i += 7
        }
        assertEquals(expected, parseMarkdown(full))
    }

    // ---- copy + span contracts ----

    @Test
    fun math_copy_keeps_raw_delimiters() {
        val annotated = listOf(Inline.Math("F = ma")).toAnnotatedString()
        assertEquals("\$F = ma\$", annotated.text) // selection copies raw LaTeX
        val zeroSpans = annotated.spanStyles.filter { it.item.fontSize == 0.sp }
        assertEquals(2, zeroSpans.size) // both `$` hidden
        assertEquals(0, zeroSpans[0].start)
        assertEquals(annotated.text.length, zeroSpans[1].end)
        val italic = annotated.spanStyles.filter { it.item.fontStyle == FontStyle.Italic }
        assertTrue(italic.any { it.start == 1 && it.end == annotated.text.length - 1 })
    }

    @Test
    fun bold_span_range() {
        val annotated = listOf(Inline.Bold(listOf(Inline.Text("Answer:"))), Inline.Text(" hi")).toAnnotatedString()
        assertEquals("Answer: hi", annotated.text)
        val bold = annotated.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertEquals(0, bold.start)
        assertEquals(7, bold.end)
    }

    @Test
    fun code_span_background() {
        val styles = MdTextStyle().copy(code = MdTextStyle().code.copy(background = Color(0xFF112233)))
        val annotated = listOf(Inline.Code("x")).toAnnotatedString(styles)
        assertEquals("x", annotated.text)
        assertTrue(annotated.spanStyles.any { it.item.background == Color(0xFF112233) })
    }


    @Test
    fun table_text_golden() {
        val rendered = renderTableText(
            listOf("Concept", "Unit"),
            listOf(listOf("Force", "newton"), listOf("Work", "joule")),
        )
        assertEquals(
            "Concept  Unit  \n───────  ──────\nForce    newton\nWork     joule ",
            rendered,
        )
    }
}
