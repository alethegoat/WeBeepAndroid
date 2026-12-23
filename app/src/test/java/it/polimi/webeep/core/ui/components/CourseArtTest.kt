package it.polimi.webeep.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseArtTest {

    private val codes = listOf(
        "052537", "089165", "088949", "054307", "097683", "052496", "052497", "052498", "085746", "085877",
        "086067", "088983", "089013", "089185", "089203", "090950", "091250", "095907", "095946", "096130",
        "054306", "054441", "055697", "056892", "057181", "058077", "058165", "059167", "060057", "061202",
        "051114", "051587", "052311", "052509", "053147", "053328", "054074", "054111", "055523", "056124"
    )

    @Test
    fun `the same course always gets the same cover`() {
        codes.forEach { code -> assertEquals(courseArtOf(code), courseArtOf(String(code.toCharArray()))) }
    }

    @Test
    fun `the cover of a course never changes across versions of the app`() {
        // Users recognise their courses by these: a change of the mapping has to be deliberate.
        val first = courseArtOf("052537")
        val second = courseArtOf("089165")

        assertEquals(EXPECTED_FIRST, "${first.family} ${first.pattern}")
        assertEquals(EXPECTED_SECOND, "${second.family} ${second.pattern}")
    }

    @Test
    fun `realistic codes spread over colours and patterns`() {
        val specs = codes.map(::courseArtOf)

        assertTrue(specs.map { it.family }.toSet().size >= 6)
        assertEquals(CourseArtPattern.entries.toSet(), specs.map { it.pattern }.toSet())
    }

    @Test
    fun `an empty key still has a cover`() {
        assertEquals(courseArtOf(""), courseArtOf(""))
    }

    @Test
    fun `the key of a cover is the code of the course`() {
        // The literals are the keys the card used before for the preview courses: their covers must not change.
        assertEquals("052537", courseArtKey("052537 - TECHNOLOGIES FOR INFORMATION SYSTEMS (TANCA LETIZIA) [2025-26]"))
        assertEquals("097683", courseArtKey("097683 - Mathematical Analysis 1 (Rossi Mario) [2025-26]"))
        assertEquals("054309", courseArtKey("054309 - LOCALIZATION, NAVIGATION AND SMART MOBILITY (NICOLI MONICA) [2025-26]"))
    }

    @Test
    fun `without a code the key of a cover is the whole name`() {
        assertEquals("DATA BASES 2 (COMAI SARA) [2025-26]", courseArtKey("DATA BASES 2 (COMAI SARA) [2025-26]"))
        assertEquals("Corso di prova", courseArtKey("Corso di prova"))
    }

    private companion object {
        const val EXPECTED_FIRST = "Rose Dots"
        const val EXPECTED_SECOND = "Green Bands"
    }
}
