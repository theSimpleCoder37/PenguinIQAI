package com.penguiniq.ai

import com.penguiniq.ai.ui.components.replyModeDescription
import com.penguiniq.ai.ui.components.replyModeLabel
import com.penguiniq.ai.ui.components.selectorChipDescription
import com.penguiniq.ai.ui.components.selectorChipLabel
import com.penguiniq.ai.ui.theme.SelectorChipMaxWidthFractionCompact
import com.penguiniq.ai.ui.theme.SelectorChipMaxWidthFractionWide
import com.penguiniq.ai.ui.theme.selectorChipMaxWidthDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Phase 18.12 Batch 1 — pure rules for the compact selector and reply-mode chips.
 * These tests pin the copy that TalkBack reads, not just the visible labels.
 */
class Phase18_12SelectorChipTest {

    private val longestChapter = "Electromagnetic Waves and Communication System"

    @Test
    fun labels_coverEveryEmptyAndSelectedState() {
        assertEquals("Subject", selectorChipLabel(null, isChapter = false, chapterOptional = true))
        assertEquals("Chemistry", selectorChipLabel("Chemistry", isChapter = false, chapterOptional = true))
        assertEquals("All chapters", selectorChipLabel(null, isChapter = true, chapterOptional = true))
        assertEquals("Chapter", selectorChipLabel(null, isChapter = true, chapterOptional = false))
        assertEquals("Redox Reactions", selectorChipLabel("Redox Reactions", isChapter = true, chapterOptional = true))
        assertEquals(longestChapter, selectorChipLabel(longestChapter, isChapter = true, chapterOptional = true))
    }

    @Test
    fun subjectDescription_announcesRoleStateAndAction() {
        assertEquals(
            "Subject: not selected. Tap to choose.",
            selectorChipDescription(null, isChapter = false, chapterOptional = true),
        )
        assertEquals(
            "Subject: Chemistry. Tap to change.",
            selectorChipDescription("Chemistry", isChapter = false, chapterOptional = true),
        )
    }

    @Test
    fun optionalChapterDescription_keepsAllChaptersAsAValidState() {
        assertEquals(
            "Chapter: all chapters. Optional. Tap to change.",
            selectorChipDescription(null, isChapter = true, chapterOptional = true),
        )
        assertEquals(
            "Chapter: Redox Reactions. Optional. Tap to change.",
            selectorChipDescription("Redox Reactions", isChapter = true, chapterOptional = true),
        )
    }

    @Test
    fun requiredChapterDescription_neverCallsEmptyStateAllChapters() {
        assertEquals(
            "Chapter: not selected. Required. Tap to choose.",
            selectorChipDescription(null, isChapter = true, chapterOptional = false),
        )
        assertEquals(
            "Chapter: Redox Reactions. Required. Tap to change.",
            selectorChipDescription("Redox Reactions", isChapter = true, chapterOptional = false),
        )
    }

    @Test
    fun disabledChapterDescription_asksForASubjectFirst() {
        assertEquals(
            "Chapter: choose a subject first.",
            selectorChipDescription(null, isChapter = true, chapterOptional = true, enabled = false),
        )
    }

    @Test
    fun description_keepsFullValueEvenWhenTheChipEllipsizes() {
        val description = selectorChipDescription(longestChapter, isChapter = true, chapterOptional = true)
        assertTrue(description.contains(longestChapter))
    }

    @Test
    fun compactCap_alwaysLeavesRoomForTwoChipsAndTheGap() {
        assertEquals(0.45f, SelectorChipMaxWidthFractionCompact, 0.0001f)
        for (rowWidth in 288..599) {
            val cap = selectorChipMaxWidthDp(rowWidth, compact = true)
            assertTrue("row=$rowWidth cap=$cap", cap * 2 + 8 <= rowWidth)
        }
    }

    @Test
    fun cap_usesCompactAndWideFractions() {
        assertEquals(148, selectorChipMaxWidthDp(328, compact = true))
        assertEquals(130, selectorChipMaxWidthDp(288, compact = true))
        assertEquals(422, selectorChipMaxWidthDp(768, compact = false))
        assertEquals(532, selectorChipMaxWidthDp(968, compact = false))
        assertEquals(0.55f, SelectorChipMaxWidthFractionWide, 0.0001f)
    }

    @Test
    fun replyModeLabelsAndDescriptions_toggleBothWays() {
        assertEquals("\u21c4 English", replyModeLabel(hinglish = false))
        assertEquals("\u21c4 Hinglish", replyModeLabel(hinglish = true))
        assertEquals(
            "Reply language: English. Tap to switch to Hinglish.",
            replyModeDescription(hinglish = false),
        )
        assertEquals(
            "Reply language: Hinglish. Tap to switch to English.",
            replyModeDescription(hinglish = true),
        )
    }
}
