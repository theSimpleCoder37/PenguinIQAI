package com.penguiniq.ai

import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Phase 5 — Markdown completeness guard.
 *
 * The real Markdown components (headings, lists, blockquotes, code fences,
 * links, inline formatting) are library defaults and were never modified.
 * What Phase 1 and Phase 5 DID modify is the table path, and those changes
 * carry two specific regression risks that static/AST checks can catch
 * without a device:
 *
 *   1. Renderer color must be explicit. Falling back to
 *      LocalContentColor.current relies on a Surface ancestor being present
 *      above the renderer — fragile across call sites and theme changes.
 *      The library's own cell renderer uses LocalMarkdownColors.current.text,
 *      and RichTable must match that, not depend on ambient context.
 *
 *   2. Every table must go through RichTable. Phase 1 originally fell back
 *      to the library's default for image-bearing tables — which reintroduces
 *      the frozen-cell bug (maxLines = 1) for that whole class of table.
 *      RichTable's own path handles image cells exactly as the library does
 *      (image alt text, no inline placeholder), so the fallback is strictly
 *      worse and must not exist.
 */
class MarkdownCompletenessTest {

    private val richTableSrc: String =
        File("src/main/java/com/penguiniq/ai/ui/markdown/RichTable.kt").readText()

    /**
     * Comment-stripped source. Static checks must inspect CODE, not prose:
     * the Phase 5 comments in RichTable.kt mention LocalContentColor while
     * explaining why it is not used, which would otherwise fail the check.
     */
    private val richTableCode: String = richTableSrc
        .replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("//[^\\n]*"), "")

    // ---- Renderer contract ----

    @Test
    fun rich_table_uses_markdown_text_color_explicitly() {
        assertTrue(
            "RichTable must pass LocalMarkdownColors.current.text to its cell Text — " +
                "otherwise text inherits LocalContentColor.current, which is only set by " +
                "Surface ancestors and renders black-on-dark outside one",
            richTableSrc.contains("LocalMarkdownColors.current.text"),
        )
    }

    @Test
    fun rich_table_does_not_depend_on_ambient_content_color() {
        // Checked against comment-stripped code: the file's own comments
        // legitimately mention LocalContentColor while explaining why the
        // component does not use it.
        assertFalse(
            "RichTable must not reference LocalContentColor in code — the color must " +
                "come from LocalMarkdownColors, matching MarkdownBasicText's own fallback",
            richTableCode.contains("LocalContentColor"),
        )
    }

    @Test
    fun rich_table_handles_all_tables_no_library_fallback() {
        assertFalse(
            "RichTable must not fall back to library MarkdownTable — that default " +
                "freezes cells at maxLines = 1 and ellipsis, and the fallback " +
                "would reintroduce the P0 for every image-bearing table",
            richTableSrc.contains("MarkdownTable(content"),
        )
        assertFalse(
            "RichTable must not import the library MarkdownTable at all",
            richTableSrc.contains("import com.mikepenz.markdown.compose.elements.MarkdownTable"),
        )
    }

    @Test
    fun rich_table_cells_never_truncate() {
        assertTrue(
            "Cell text must use maxLines = Int.MAX_VALUE (no truncation)",
            richTableSrc.contains("maxLines = Int.MAX_VALUE"),
        )
        assertTrue(
            "Cell text must use softWrap = true",
            richTableSrc.contains("softWrap = true"),
        )
        assertTrue(
            "Cell text must use TextOverflow.Clip, never Ellipsis",
            richTableSrc.contains("overflow = TextOverflow.Clip"),
        )
        assertFalse(
            "Cell text must never ellipsize — that was the P0 bug's exact symptom",
            richTableSrc.contains("TextOverflow.Ellipsis"),
        )
    }

    // ---- Markdown elements not regressed ----

    @Test
    fun inline_formatting_flows_through_build_annotated_string() {
        // RichTable must use the library's own markdown-aware builder, so
        // bold/italic/code/links in cells render with the same annotated
        // spans the library produces. A plain AnnotatedString(text) would
        // silently drop all inline formatting inside cells.
        assertTrue(
            "RichTable must build cell text via buildMarkdownAnnotatedString",
            richTableSrc.contains("buildMarkdownAnnotatedString"),
        )
    }

    @Test
    fun links_in_cells_use_the_same_annotator_as_the_library() {
        // The library's MarkdownTableBasicText passes annotatorSettings()
        // through to buildMarkdownAnnotatedString. RichTable must do the
        // same, or links inside cells lose the library's LinkAnnotation.Url
        // and stop being tappable.
        assertTrue(
            "RichTable must pass annotatorSettings() when building cell text",
            richTableSrc.contains("annotatorSettings()"),
        )
    }

    // ---- GFM parser sanity: the elements Phase 5 promises ----

    private fun parse(content: String) =
        MarkdownParser(GFMFlavourDescriptor()).parse(MarkdownElementTypes.MARKDOWN_FILE, content)

    private fun typesIn(content: String): Set<String> {
        val root = parse(content)
        val out = mutableSetOf<String>()
        fun walk(node: org.intellij.markdown.ast.ASTNode) {
            out.add(node.type.toString())
            node.children.forEach(::walk)
        }
        walk(root)
        return out
    }

    /**
     * Occurrence counts, not distinct types. [typesIn] returns a Set, which
     * collapses repeated nodes of the same type — useless for proving that a
     * nested list contains MORE THAN ONE list node.
     */
    private fun nodeCounts(content: String): Map<String, Int> {
        val root = parse(content)
        val out = mutableMapOf<String, Int>()
        fun walk(node: org.intellij.markdown.ast.ASTNode) {
            val name = node.type.toString()
            out[name] = (out[name] ?: 0) + 1
            node.children.forEach(::walk)
        }
        walk(root)
        return out
    }

    /** Asserts the parsed AST contains a node whose type name contains [needle]. */
    private fun assertHasNode(snippet: String, needle: String) {
        val types = typesIn(snippet)
        assertTrue(
            "GFM parser must recognize [$snippet] — looked for a node containing " +
                "'$needle', got: $types",
            types.any { it.contains(needle, ignoreCase = true) },
        )
    }

    @Test
    fun gfm_parser_supports_the_documented_elements() {
        // Every element the Phase 5 checklist names must be recognized by
        // the current parser. Assertions match by name rather than by exact
        // constant, because the constant home differs between intellij-markdown
        // versions (element vs token types) and the contract we care about is
        // "the parser produces this construct", not "this exact constant".
        // On failure, the message prints the ACTUAL node types so a genuine
        // capability gap is distinguishable from a wrong guess.
        listOf(
            "# Heading" to "ATX",
            "## Heading" to "ATX",
            "### Heading" to "ATX",
            "**bold**" to "STRONG",
            "*italic*" to "EMPH",
            "~~strike~~" to "STRIKE",
            "`code`" to "CODE_SPAN",
            "[link](https://x.y)" to "LINK",
            "> quote" to "BLOCK_QUOTE",
            "1. a" to "ORDERED_LIST",
            "- a" to "UNORDERED_LIST",
            "```\ncode\n```" to "CODE_FENCE",
            "***" to "HORIZONTAL",
        ).forEach { (snippet, needle) -> assertHasNode(snippet, needle) }
    }

    @Test
    fun gfm_parser_supports_tables_and_nested_lists() {
        assertHasNode("| a | b |\n|---|---|\n| 1 | 2 |", "TABLE")

        // Nested lists: three indentation levels must yield three UNORDERED_LIST
        // nodes. Counts come from nodeCounts (occurrences), not typesIn (a Set
        // of distinct types, which can never report more than one of a type).
        val nested = "- a\n  - b\n    - c"
        val counts = nodeCounts(nested)
        val unorderedListCount = counts.entries
            .filter { it.key.contains("UNORDERED_LIST", ignoreCase = true) }
            .sumOf { it.value }
        val listItemCount = counts.entries
            .filter { it.key.contains("LIST_ITEM", ignoreCase = true) }
            .sumOf { it.value }
        assertTrue(
            "GFM parser must recognize nested lists in [$nested] — three indent " +
                "levels must produce at least 2 unordered-list nodes; got counts: $counts",
            unorderedListCount >= 2,
        )
        assertTrue(
            "GFM parser must produce a list-item node per entry; got counts: $counts",
            listItemCount >= 2,
        )
    }
}