package it.polimi.webeep.feature.search.presentation

/** User intents the search screen sends to its ViewModel. */
sealed interface SearchAction {
    data class QueryChange(val query: String) : SearchAction

    /** A course was tapped. */
    data class OpenCourse(val row: CourseRow) : SearchAction

    /** Anything inside a course was tapped. */
    data class OpenEntry(val row: EntryRow) : SearchAction
}
