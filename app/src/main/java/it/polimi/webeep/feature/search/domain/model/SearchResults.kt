package it.polimi.webeep.feature.search.domain.model

import it.polimi.webeep.feature.dashboard.domain.model.Course

/** What a query found, best matches first. */
data class SearchResults(
    val courses: Matches<Course> = Matches(),
    val materials: Matches<CourseEntry> = Matches(),
    val activities: Matches<CourseEntry> = Matches()
) {
    val isEmpty: Boolean
        get() = courses.total == 0 && materials.total == 0 && activities.total == 0
}

/** The [best] of [total] matches: a common word finds too many to look through. */
data class Matches<T>(val best: List<T> = emptyList(), val total: Int = 0)

/** An [entry] with the [course] it belongs to. */
data class CourseEntry(val entry: SearchEntry, val course: Course)
