package com.penguiniq.ai

import com.penguiniq.ai.data.Syllabus
import com.penguiniq.ai.data.chapterNumberQuery
import com.penguiniq.ai.data.normalizeChapterQuery
import com.penguiniq.ai.data.searchChapters
import com.penguiniq.ai.data.searchSubjects
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** UI-14 — picker search accepts chapter numbers without changing title search. */
class ChapterSearchTest {

    private val physics = Syllabus.SUBJECTS.getValue("Physics")
    private val chemistry = Syllabus.SUBJECTS.getValue("Chemistry")
    private val maths1 = Syllabus.SUBJECTS.getValue("Maths 1")
    private val maths2 = Syllabus.SUBJECTS.getValue("Maths 2")
    private lateinit var savedLocale: Locale

    @Before
    fun saveLocale() {
        savedLocale = Locale.getDefault()
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(savedLocale)
    }

    private fun numbers(chapters: List<String>, query: String): List<Int> =
        searchChapters(chapters, query).map { it.number }

    @Test
    fun singleDigit_numberFindsItsChapterFirst() {
        assertEquals(listOf(4), numbers(physics, "4"))
        assertEquals(listOf(4), numbers(chemistry, "4"))
        assertEquals(listOf(8), numbers(physics, "8"))
    }

    @Test
    fun doubleDigit_numberFindsItsChapter() {
        assertEquals(listOf(12), numbers(chemistry, "12"))
        assertEquals(listOf(14), numbers(physics, "14"))
        assertEquals(listOf(16), numbers(chemistry, "16"))
        assertEquals(listOf(9), numbers(maths2, "9"))
    }

    @Test
    fun numberPrefix_listsEveryMatchingChapterInSyllabusOrder() {
        assertEquals(listOf(1, 10, 11, 12, 13, 14), numbers(physics, "1"))
        assertEquals(listOf(1), numbers(maths1, "1"))
        assertTrue(searchChapters(physics, "1").all { it.rank == 0 || it.rank == 1 })
    }

    @Test
    fun numberMarkerVariants_areAccepted() {
        listOf("chapter 4", "Chapter 4", "ch 4", "ch. 4", "ch-4", "ch_4", "unit 4", "4th chapter").forEach {
            assertEquals("query=$it", listOf(4), numbers(physics, it))
        }
        assertEquals(listOf(12), numbers(chemistry, "Chapter 12"))
        assertEquals(listOf(4), numbers(chemistry, "#4"))
        assertEquals(listOf(4), numbers(chemistry, "04"))
    }

    @Test
    fun loneDigits_stillMatchASingleChapter() {
        assertEquals(listOf(2), numbers(physics, "2"))
        assertEquals(listOf(3), numbers(physics, "3"))
        assertEquals(listOf(6), numbers(chemistry, "6"))
    }

    @Test
    fun outOfRangeOrMalformedNumbers_returnNothing() {
        assertTrue(numbers(physics, "15").isEmpty())
        assertTrue(numbers(physics, "99").isEmpty())
        assertTrue(numbers(physics, "0").isEmpty())
        assertTrue(numbers(physics, "9999").isEmpty())
        assertTrue(numbers(physics, "-4").isEmpty())
        assertTrue(numbers(physics, "4.5").isEmpty())
    }

    @Test
    fun titleSearch_staysWordAwareAndOrdered() {
        assertEquals(listOf(8), numbers(physics, "sound"))
        assertEquals(listOf(2, 3), numbers(maths1, "trigonometry"))
        assertEquals(listOf(3), numbers(maths1, "trigonometry ii"))
        assertEquals(listOf(4), numbers(chemistry, "structure atom"))
        assertEquals(listOf(5), numbers(maths1, "straight line"))
        assertEquals(listOf(1), numbers(physics, "units and measurements"))
    }

    @Test
    fun textDoesNotFalsePositiveOnNumberWords() {
        assertTrue(numbers(physics, "chapter notes").isEmpty())
        assertTrue(numbers(physics, "sound 4").isEmpty())
    }

    @Test
    fun titleMatchOutranksMidWordSubstring() {
        // "cell" is a whole word in chapters 5 and 7; "Organisation" has no
        // mid-word "cell" hit, so only the two real chapters appear.
        val bio = Syllabus.SUBJECTS.getValue("Biology")
        assertEquals(listOf(5, 7), numbers(bio, "cell"))
    }

    @Test
    fun blankQuery_returnsEverythingInSyllabusOrder() {
        val all = searchChapters(chemistry, "   ")
        assertEquals(chemistry.size, all.size)
        assertEquals((1..chemistry.size).toList(), all.map { it.number })
        assertEquals(chemistry, all.map { it.title })
    }

    @Test
    fun normalization_isLocaleSafeAndDiacriticTolerant() {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        assertEquals(listOf(1), numbers(physics, "UNIT"))
        assertEquals("trigonometry ii", normalizeChapterQuery("  Trigonometry   II  "))
        assertEquals("cell structure and organization", normalizeChapterQuery("Cell Structure And Organization"))
    }

    @Test
    fun numberParser_isConservative() {
        assertEquals(4, chapterNumberQuery("4"))
        assertEquals(4, chapterNumberQuery("chapter 4"))
        assertEquals(4, chapterNumberQuery("4th chapter"))
        assertEquals(null, chapterNumberQuery("chapter four"))
        assertEquals(null, chapterNumberQuery("chapter 4 notes"))
        assertEquals(null, chapterNumberQuery(""))
    }

    @Test
    fun subjectSearch_isUnchanged() {
        assertEquals(listOf("Maths 1", "Maths 2"), searchSubjects(Syllabus.SUBJECTS.keys, "math"))
        assertEquals(Syllabus.SUBJECTS.keys.toList(), searchSubjects(Syllabus.SUBJECTS.keys, ""))
        assertTrue(searchSubjects(Syllabus.SUBJECTS.keys, "zzz").isEmpty())
    }

    @Test
    fun searchingDoesNotMutateSyllabusOrder() {
        val before = physics.toList()
        searchChapters(physics, "1")
        searchChapters(physics, "4")
        assertEquals(before, physics)
    }
}
