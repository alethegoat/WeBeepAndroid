package it.polimi.webeep.feature.search.domain

import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.search.domain.model.SearchEntry
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val NOW = 1_800_000_000L

class SearchIndexTest {

    private fun course(id: Int, name: String, isFavourite: Boolean = false) = Course(
        id = id,
        shortname = "05${id}000",
        fullname = "05${id}000 - $name (Rossi Mario) [2026-27]",
        summary = null,
        courseImage = null,
        progress = null,
        isFavourite = isFavourite,
        category = null,
        startDate = 0L,
        endDate = 0L
    )

    private fun entry(
        title: String,
        courseId: Int = 1,
        alias: String? = null,
        place: String = "Lezioni",
        target: SearchTarget = SearchTarget.Folder
    ) = SearchEntry(id = "$courseId:$title", courseId = courseId, title = title, alias = alias, place = place, target = target)

    private val analysis = course(1, "Analisi matematica 1")
    private val physics = course(2, "Fisica")

    private fun titles(query: String, vararg entries: SearchEntry, courses: List<Course> = listOf(analysis, physics)) =
        SearchIndex(courses, entries.toList(), NOW).search(query).materials.best.map { it.entry.title }

    @Test
    fun `names that start with the query come first, then words, then the rest`() {
        val found =
            titles("lab", entry("collabora"), entry("Dispensa"), entry("Testo lab 2"), entry("x", alias = "lab.pdf"), entry("Lab 1"))

        assertEquals(listOf("Lab 1", "Testo lab 2", "collabora", "x"), found)
    }

    @Test
    fun `equal matches keep the order of the course, favourite courses first`() {
        val courses = listOf(analysis, physics.copy(isFavourite = true))

        assertEquals(
            listOf("Lab 3", "Lab 2", "Lab 1"),
            titles("lab", entry("Lab 2"), entry("Lab 1"), entry("Lab 3", courseId = 2), courses = courses)
        )
    }

    @Test
    fun `words can be in any order and in the place or the course`() {
        val entries = arrayOf(entry("Esercizi 1", place = "Integrali"), entry("Esercizi 2", courseId = 2, place = "Onde"))

        assertEquals(listOf("Esercizi 1"), titles("analisi eser", *entries))
        assertEquals(listOf("Esercizi 2"), titles("onde esercizi", *entries))
        assertEquals(emptyList<String>(), titles("esercizi chimica", *entries))
    }

    @Test
    fun `the name of a course or a folder alone does not list what is inside`() {
        val index = SearchIndex(listOf(analysis), listOf(entry("Dispensa", place = "Integrali")), NOW)

        assertTrue(index.search("integrali").isEmpty)
        val results = index.search("analisi")
        assertEquals(listOf(1), results.courses.best.map { it.id })
        assertEquals(0, results.materials.total)
    }

    @Test
    fun `a course is found by name, code and teacher`() {
        val index = SearchIndex(listOf(analysis, physics), emptyList(), NOW)

        assertEquals(listOf(2), index.search("fisica").courses.best.map { it.id })
        assertEquals(listOf(2), index.search("052000").courses.best.map { it.id })
        assertEquals(2, index.search("rossi").courses.total)
    }

    @Test
    fun `activities are a group of their own`() {
        val quiz = entry("Quiz 1", target = SearchTarget.Activity("quiz", "https://webeep.polimi.it/mod/quiz/view.php?id=1"))
        val results = SearchIndex(listOf(analysis), listOf(quiz, entry("Quiz soluzioni")), NOW).search("quiz")

        assertEquals(listOf("Quiz 1"), results.activities.best.map { it.entry.title })
        assertEquals(listOf("Quiz soluzioni"), results.materials.best.map { it.entry.title })
    }

    @Test
    fun `a common word gives the best matches and says how many there are`() {
        val results = SearchIndex(listOf(analysis), List(80) { entry("Lezione $it") }, NOW).search("lezione")

        assertEquals(50, results.materials.best.size)
        assertEquals(80, results.materials.total)
    }

    @Test
    fun `entries of a course that is no longer there are left out`() {
        assertEquals(emptyList<String>(), titles("lab", entry("Lab 1", courseId = 9)))
    }

    @Test
    fun `a query too short finds nothing`() {
        assertTrue(SearchIndex(listOf(analysis), listOf(entry("a")), NOW).search(" a ").isEmpty)
    }

    @Test
    fun `thousands of files are searched while typing`() {
        val courses = List(40) { course(it, "Corso di università numero $it") }
        val entries = List(12_000) { entry("Esercitazione_${it}_più.pdf", courseId = it % 40, place = "Cartella ${it % 300}") }
        val index = SearchIndex(courses, entries, NOW)
        index.search("riscaldamento")

        val best = List(5) { measureTimeMillis { index.search("esercitazione piu cartella") } }.min()

        // Far above what it takes, for slow build machines; a search that folds every name again would not make it.
        assertTrue("It took $best ms", best < 300)
    }
}
