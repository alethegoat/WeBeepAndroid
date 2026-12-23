package it.polimi.webeep.feature.dashboard

import it.polimi.webeep.feature.dashboard.presentation.CourseFilter
import it.polimi.webeep.feature.dashboard.presentation.CourseUiModel
import it.polimi.webeep.feature.dashboard.presentation.filterCourses
import org.junit.Assert.assertEquals
import org.junit.Test

class CourseFiltersTest {

    private val now = 1_700_000_000L
    private val courses = listOf(
        course(1, "Informatica", "INFO-1", endDate = 0L),
        course(2, "Analisi Matematica", "MAT-1", endDate = now + 10_000),
        course(3, "Fisica Sperimentale", "FIS-1", endDate = now - 10_000)
    )

    @Test
    fun activeFilterKeepsOpenAndUndatedCourses() {
        val result = filterCourses(courses, query = "", filter = CourseFilter.ACTIVE, nowEpochSeconds = now)
        assertEquals(listOf(1, 2), result.map { it.id })
    }

    @Test
    fun pastFilterKeepsExpiredCourses() {
        val result = filterCourses(courses, query = "", filter = CourseFilter.PAST, nowEpochSeconds = now)
        assertEquals(listOf(3), result.map { it.id })
    }

    @Test
    fun searchMatchesFullnameAndShortname() {
        val byName = filterCourses(courses, "analisi", CourseFilter.ALL, now)
        assertEquals(listOf(2), byName.map { it.id })
        val byCode = filterCourses(courses, "fis-1", CourseFilter.ALL, now)
        assertEquals(listOf(3), byCode.map { it.id })
    }

    @Test
    fun blankQueryDoesNotFilterByText() {
        val result = filterCourses(courses, "   ", CourseFilter.ALL, now)
        assertEquals(3, result.size)
    }

    @Test
    fun `favourites come first and the rest keeps its order`() {
        val withFavourites = courses.map { it.copy(isFavourite = it.id != 1) }

        val result = filterCourses(withFavourites, query = "", filter = CourseFilter.ALL, nowEpochSeconds = now)

        assertEquals(listOf(2, 3, 1), result.map { it.id })
    }

    private fun course(id: Int, fullname: String, shortname: String, endDate: Long) = CourseUiModel(
        id = id,
        shortname = shortname,
        fullname = fullname,
        endDate = endDate
    )
}
