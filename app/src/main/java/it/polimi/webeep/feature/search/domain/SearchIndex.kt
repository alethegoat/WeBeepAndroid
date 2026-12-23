package it.polimi.webeep.feature.search.domain

import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.search.domain.model.CourseEntry
import it.polimi.webeep.feature.search.domain.model.Matches
import it.polimi.webeep.feature.search.domain.model.SearchEntry
import it.polimi.webeep.feature.search.domain.model.SearchResults
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import it.polimi.webeep.feature.sync.domain.CourseSyncOrder

/**
 * The names of everything on the device, folded once so that each query only compares them. SQLite cannot do it: its `LIKE`
 * ignores case for ASCII letters alone, and accents never.
 *
 * Every word of a query has to be found, in any order. An entry needs one in its own name: the others can be in the name of
 * its folder, section or course, so "esercizi analisi" works, while "analisi" does not list every file of the course.
 * Ongoing and favourite courses come first among equal matches.
 */
class SearchIndex(courses: List<Course>, entries: List<SearchEntry>, nowSeconds: Long) {

    private class IndexedCourse(val course: Course, val name: String, val all: String)

    private class IndexedEntry(val result: CourseEntry, val title: String, val alias: String?, val place: String, val courseText: String)

    private val courses: List<IndexedCourse> = courses.sortedWith(CourseSyncOrder.currentFirst(nowSeconds)).map {
        IndexedCourse(
            course = it,
            name = CourseTitleParser.parse(it.fullname).name.foldedForSearch(),
            all = "${it.fullname} ${it.shortname}".foldedForSearch()
        )
    }

    private val entries: List<IndexedEntry>

    init {
        val byCourse = entries.groupBy { it.courseId }
        // The same few folders and sections hold thousands of files.
        val places = HashMap<String, String>()
        this.entries = this.courses.flatMap { indexed ->
            byCourse[indexed.course.id].orEmpty().map { entry ->
                IndexedEntry(
                    result = CourseEntry(entry, indexed.course),
                    title = entry.title.foldedForSearch(),
                    alias = entry.alias?.foldedForSearch(),
                    place = places.getOrPut(entry.place) { entry.place.foldedForSearch() },
                    courseText = indexed.all
                )
            }
        }
    }

    /** What matches [query]; nothing when it is too short to say anything (see [isSearchable]). */
    fun search(query: String): SearchResults {
        if (!isSearchable(query)) return SearchResults()
        val words = searchWords(query)
        val (activities, materials) = matching(entries) { scoreOf(it, words) }.partition { it.result.entry.target is SearchTarget.Activity }
        return SearchResults(
            courses = matching(courses) { scoreOf(it, words) }.limited { it.course },
            materials = materials.limited { it.result },
            activities = activities.limited { it.result }
        )
    }

    /** The sort keeps the order of [items] among equal scores. */
    private fun <T> matching(items: List<T>, score: (T) -> Int?): List<T> =
        items.mapNotNull { item -> score(item)?.let { item to it } }.sortedBy { it.second }.map { it.first }

    private fun <T, R> List<T>.limited(transform: (T) -> R) = Matches(best = take(MAX_MATCHES).map(transform), total = size)

    private fun scoreOf(course: IndexedCourse, words: List<String>): Int? = total(words) { word ->
        placeIn(course.name, word) ?: ELSEWHERE.takeIf { word in course.all }
    }

    private fun scoreOf(entry: IndexedEntry, words: List<String>): Int? {
        var isNamed = false
        val score = total(words) { word ->
            val own = placeIn(entry.title, word) ?: ALIAS.takeIf { entry.alias != null && word in entry.alias }
            if (own != null) isNamed = true
            own ?: ELSEWHERE.takeIf { word in entry.place || word in entry.courseText }
        }
        return score.takeIf { isNamed }
    }

    /** The sum over the [words], or null as soon as one is not found. */
    private inline fun total(words: List<String>, scoreOf: (String) -> Int?): Int? {
        var total = 0
        for (word in words) total += scoreOf(word) ?: return null
        return total
    }

    /** How well [name] matches: from its start, from the start of a word or in the middle of one. */
    private fun placeIn(name: String, word: String): Int? {
        var at = name.indexOf(word)
        if (at < 0) return null
        if (at == 0) return START
        while (at >= 0) {
            if (!name[at - 1].isLetterOrDigit()) return WORD_START
            at = name.indexOf(word, startIndex = at + 1)
        }
        return INSIDE
    }

    private companion object {
        const val MAX_MATCHES = 50

        // Lower is better.
        const val START = 0
        const val WORD_START = 1
        const val INSIDE = 3
        const val ALIAS = 4
        const val ELSEWHERE = 5
    }
}
