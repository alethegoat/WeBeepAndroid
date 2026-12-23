package it.polimi.webeep.feature.search.presentation

import androidx.compose.runtime.Immutable
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.search.domain.model.SearchTarget

/** Everything the search screen draws. */
@Immutable
data class SearchUiState(
    val query: String = "",
    val content: SearchContent = SearchContent.Idle,
    /** Courses that were never downloaded, in which nothing can be found. */
    val missingCourses: Int = 0
)

/** The mutually exclusive stages of the search. */
@Immutable
sealed interface SearchContent {
    /** The query is too short to look for. */
    data object Idle : SearchContent

    /** The names on the device are still being read. */
    data object Loading : SearchContent

    /** Nothing has these words. */
    data object NoMatches : SearchContent

    /** The answer to [query], which can be a moment behind the field; at least one group has rows. */
    data class Found(
        val query: String,
        val courses: SearchGroup<CourseRow> = SearchGroup(),
        val materials: SearchGroup<EntryRow> = SearchGroup(),
        val activities: SearchGroup<EntryRow> = SearchGroup()
    ) : SearchContent
}

/** The best [rows] of a kind; [moreCount] others are left out. */
@Immutable
data class SearchGroup<T>(val rows: List<T> = emptyList(), val moreCount: Int = 0)

/** A text and the parts of it that the query found. */
@Immutable
data class MarkedText(val text: String, val marks: List<IntRange> = emptyList())

/** A course among the results. */
@Immutable
data class CourseRow(val courseId: Int, val title: MarkedText, val details: MarkedText)

/** A file, folder, link or activity among the results; [details] says where it is. */
@Immutable
data class EntryRow(
    val id: String,
    val courseId: Int,
    val title: MarkedText,
    val details: MarkedText,
    val target: SearchTarget,
    /** The site a tap opens in the browser; null when the row stays in the app or opens WeBeep. */
    val browserHost: String? = null,
    val download: DownloadState = DownloadState.NotStarted
)
