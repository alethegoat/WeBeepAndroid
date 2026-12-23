package it.polimi.webeep.feature.search.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextTest {

    private fun found(query: String, text: String) = matchesOf(query, text).map { text.substring(it) }

    @Test
    fun `case and accents do not count`() {
        assertEquals("perche universita", "Perché UNIVERSITÀ".foldedForSearch())
        assertEquals("perche", "Perche\u0301".foldedForSearch())
    }

    @Test
    fun `one letter is too little to search`() {
        assertFalse(isSearchable(""))
        assertFalse(isSearchable("  a "))
        assertTrue(isSearchable("ab"))
        assertTrue(isSearchable("a 1"))
    }

    @Test
    fun `every occurrence of every word is marked, in order`() {
        assertEquals(listOf("Ana", "ana", "1"), found("1 ana", "Analisi e banana 1"))
    }

    @Test
    fun `marks cover the original letters, accents written apart included`() {
        assertEquals(listOf("Perché"), found("perche", "Perché no"))
        assertEquals(listOf("Perche\u0301"), found("perché", "Perche\u0301 no"))
    }

    @Test
    fun `marks that touch or overlap become one`() {
        assertEquals(listOf(0..3), matchesOf("anal nal", "analisi"))
        assertEquals(listOf(0..3), matchesOf("an al", "analisi"))
    }

    @Test
    fun `characters with a meaning elsewhere are only characters`() {
        assertEquals(listOf("100%"), found("100%", "Sconto 100% (a_b).pdf"))
        assertEquals(listOf("a_b"), found("a_b", "Sconto 100% (a_b).pdf"))
        assertEquals(emptyList<String>(), found(".*", "Sconto.pdf"))
    }
}
