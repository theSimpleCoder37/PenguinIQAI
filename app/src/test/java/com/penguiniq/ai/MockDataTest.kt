package com.penguiniq.ai

import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.BuddyMode
import com.penguiniq.ai.data.ImageStore
import com.penguiniq.ai.data.MockAi
import com.penguiniq.ai.data.Syllabus
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.data.fmtDate
import com.penguiniq.ai.data.titlize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class MockDataTest {

    // 3.2 corpus shape
    @Test
    fun corpus_subjects_and_counts() {
        assertEquals(
            listOf("Physics", "Chemistry", "Maths 1", "Maths 2", "Biology"),
            Syllabus.SUBJECTS.keys.toList(),
        )
        assertEquals(listOf(14, 16, 9, 9, 16), Syllabus.SUBJECTS.values.map { it.size })
    }

    @Test
    fun corpus_specific_chapters_verbatim() {
        assertEquals("States of Matter: Gaseous and Liquid States", Syllabus.SUBJECTS.getValue("Chemistry")[9])
        assertEquals("Probability", Syllabus.SUBJECTS.getValue("Maths 1").last())
        assertEquals("Semiconductors", Syllabus.SUBJECTS.getValue("Physics").last())
        assertEquals("Trigonometry - 1", Syllabus.SUBJECTS.getValue("Maths 1")[1])
        assertEquals("Skeleton and Movements", Syllabus.SUBJECTS.getValue("Biology").last())
    }

    // 3.3 waiting words
    @Test
    fun waitingWords_verbatim_lists() {
        val w = MockAi.waitWordsFor(Tool.ANSWER, hasImage = false)
        assertEquals("Thinking…", w.first())
        assertEquals("Almost there…", w.last())
        assertEquals(8, w.size)
        assertEquals(7, MockAi.waitWordsFor(Tool.BUDDY, false).size)
        assertEquals(7, MockAi.waitWordsFor(Tool.EXERCISE, false).size)
    }

    @Test
    fun infoCopy_matchesShippedScopeAndPrivacy() {
        val about = MockAi.INFO.getValue("about").body
        val help = MockAi.INFO.getValue("help").body

        assertFalse(about.contains("11/12"))
        assertTrue(about.contains("Class 11 Science"))
        assertFalse(help.contains("stay on this device"))
        assertTrue(help.contains("local database"))
        assertFalse(
            MockAi.waitWordsFor(Tool.ANSWER, hasImage = false).any { it.contains("NCERT") },
        )
    }

    // 3.4 image → Reading the diagram… first
    @Test
    fun waitWords_image_first() {
        val w = MockAi.waitWordsFor(Tool.BUDDY, hasImage = true)
        assertEquals("Reading the diagram…", w.first())
        assertEquals(8, w.size)
    }

    // 3.6 verbatim exercise generator
    @Test
    fun exerciseGen_verbatim() {
        val out = MockAi.exerciseGen("Physics", "Laws of Motion")
        assertTrue(out.startsWith("Exercise — Laws of Motion\nPhysics · Class 11 · Practice Set"))
        assertTrue(out.contains("Q1. Define the key concept behind \"Laws\""))
        assertTrue(out.contains("(4 marks)"))
        assertTrue(out.endsWith("— Attempt all questions in 30 minutes, then revise the chapter summary."))
    }

    @Test
    fun answerReply_contains_subject_context() {
        val out = MockAi.replyFor(Tool.ANSWER, "Explain Ohm's law?", "Physics", "Optics", BuddyMode.SIMPLE)
        assertTrue(out.contains("Physics") || out.contains("Optics"))
        assertTrue(out.contains("Refer Fig 4.2"))
    }

    // 3.7 deterministic pick by seed = q.length
    @Test
    fun replyFor_is_deterministic() {
        val a = MockAi.replyFor(Tool.BUDDY, "abcd", "Biology", null, BuddyMode.SIMPLE)
        val b = MockAi.replyFor(Tool.BUDDY, "abcd", "Biology", null, BuddyMode.SIMPLE)
        assertEquals(a, b)
    }

    @Test
    fun replyFor_hinglish_starts_hinglish() {
        val a = MockAi.replyFor(Tool.BUDDY, "ab", "Biology", null, BuddyMode.HINGLISH)
        assertTrue(a.startsWith("Arre") || a.startsWith("Kya baat hai"))
    }

    // 3.8 seeded sessions: 5 + 4 + 4 = 13
    @Test
    fun seedSessions_counts_and_titles() {
        val all = MockAi.seedSessions()
        assertEquals(13, all.size)
        assertEquals(5, all.count { it.tool == Tool.ANSWER })
        assertEquals(4, all.count { it.tool == Tool.EXERCISE })
        assertEquals(4, all.count { it.tool == Tool.BUDDY })
        assertTrue(all.any { it.title == "Explain Ohm's law with derivation" })
        assertTrue(all.any { it.title == "Exercise — Differentiation" })
        assertTrue(all.any { it.title == "Photosynthesis samjhao" })
        assertTrue(all.first { it.title == "Exercise — Differentiation" }.exercise.contains("Q5."))
    }

    // 3.9 titlize
    @Test
    fun titlize_rules() {
        assertEquals("Image message", titlize("   "))
        assertEquals("Hello world", titlize("  Hello\t\t world  "))
        val long = titlize("This is a very long question that definitely exceeds thirty characters")
        assertEquals(31, long.length) // 30 + "…"
        assertTrue(long.endsWith("…"))
    }

    // 3.10 fmtDate
    @Test
    fun fmtDate_today_yesterday_other() {
        val cal = java.util.Calendar.getInstance()
        fun at(month: Int, day: Int): Long {
            cal.set(2026, month, day, 12, 0, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
        val sep14 = at(java.util.Calendar.SEPTEMBER, 14)
        assertEquals("Today", fmtDate(sep14, sep14))
        assertEquals("Yesterday", fmtDate(at(java.util.Calendar.SEPTEMBER, 13), sep14))
        assertTrue(fmtDate(at(java.util.Calendar.SEPTEMBER, 12), sep14).matches(Regex("12 Sep[t]?")))
        assertTrue(fmtDate(at(java.util.Calendar.SEPTEMBER, 1), sep14).matches(Regex("1 Sep[t]?")))
    }

    // Phase 7: ImageStore sample size calculations
    @Test
    fun calcInSampleSize_largeImage() {
        // 4000x3000 → longest=4000; 4000/1>1280→2, 4000/2=2000>1280→4, 4000/4=1000≤1280 stop → 4
        assertEquals(4, ImageStore.calcInSampleSize(4000, 3000))
    }

    @Test
    fun calcInSampleSize_smallImage() {
        // Already small image should return 1
        assertEquals(1, ImageStore.calcInSampleSize(800, 600))
    }

    @Test
    fun calcInSampleSize_exactBoundary() {
        // Exactly at boundary
        assertEquals(1, ImageStore.calcInSampleSize(1280, 1280))
    }

    @Test
    fun calcInSampleSize_justOverBoundary() {
        // Just over boundary should double to 2
        assertEquals(2, ImageStore.calcInSampleSize(1281, 1281))
    }

    @Test
    fun attachImage_dataclass() {
        val img = AttachImage(name = "test.jpg", uri = "/data/test.jpg")
        assertEquals("test.jpg", img.name)
        assertEquals("/data/test.jpg", img.uri)
    }

    // F-04: the non-decodable fallback must stop at the cap, not copy forever.
    @Test
    fun copyAtMost_stopsAtLimit() {
        val source = ByteArrayInputStream(ByteArray(10) { 1 })
        val output = ByteArrayOutputStream()
        assertTrue(ImageStore.copyAtMost(source, output, maxBytes = 10L))
        assertEquals(10, output.size())
    }

    @Test
    fun copyAtMost_rejectsOversizedSource() {
        val source = ByteArrayInputStream(ByteArray(11) { 1 })
        val output = ByteArrayOutputStream()
        assertFalse(ImageStore.copyAtMost(source, output, maxBytes = 10L))
        assertTrue(output.size() <= 10)
    }
}
