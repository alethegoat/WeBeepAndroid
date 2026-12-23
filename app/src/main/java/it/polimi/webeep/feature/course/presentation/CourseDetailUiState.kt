package it.polimi.webeep.feature.course.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import it.polimi.webeep.core.common.CourseTitle
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot

/**
 * Everything the course screen draws. [searchQuery] and [expandedFolders] live here (and in the
 * saved state) so they survive process death; [content] already holds the filtered, flattened rows.
 */
@Immutable
data class CourseDetailUiState(
    val courseId: Int,
    /** Null until the course name is known; the screen then shows a localized placeholder. */
    val courseTitle: CourseTitle? = null,
    val content: CourseDetailContent = CourseDetailContent.Loading,
    val searchQuery: String = "",
    val expandedFolders: Set<String> = emptySet(),
    /** Kept apart from [content] so that a progress tick does not rebuild the rows. */
    val downloads: DownloadSnapshot = DownloadSnapshot(),
    /** The "download all" waiting for confirmation. */
    val bulkDownload: BulkDownloadPrompt? = null
)

/** The mutually exclusive stages of the course contents. */
@Immutable
sealed interface CourseDetailContent {
    /** First load still running. */
    data object Loading : CourseDetailContent

    /** The course has no sections at all (as opposed to a search hiding them). */
    data object Empty : CourseDetailContent

    /** Rows are built off the main thread before this state exists, so the list never shows up empty. */
    data class Content(val list: CourseListContent) : CourseDetailContent

    /** Loading failed with nothing to show; [messageRes] is the text. */
    data class Error(@StringRes val messageRes: Int) : CourseDetailContent
}
