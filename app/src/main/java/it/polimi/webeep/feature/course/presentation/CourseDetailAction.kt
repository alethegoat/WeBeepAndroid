package it.polimi.webeep.feature.course.presentation

import it.polimi.webeep.feature.download.domain.model.DownloadableFile

/** User intents the course screen sends to its ViewModel. */
sealed interface CourseDetailAction {
    /** Reload after an error. */
    data object Retry : CourseDetailAction

    /** Pull-to-refresh, or "retry" on the notice: fetch again, keeping what is on screen. */
    data object Refresh : CourseDetailAction

    /** The screen came into view or left it: only news that are on screen count as seen. */
    data class VisibilityChange(val isVisible: Boolean) : CourseDetailAction
    data class ToggleSection(val sectionId: Int) : CourseDetailAction
    data class ToggleFolder(val key: String) : CourseDetailAction
    data class SearchQueryChange(val query: String) : CourseDetailAction

    /** Tap on a file: open the viewer or, for web links, a Custom Tab. */
    data class PreviewFile(val file: FileUiModel) : CourseDetailAction

    /** Start the download of the file, or of its new version. */
    data class DownloadFile(val file: FileUiModel) : CourseDetailAction

    /** Stop the running download of the file. */
    data class CancelDownload(val file: FileUiModel) : CourseDetailAction

    /** Ask to confirm the download of all the files of a section or folder. */
    data class RequestBulkDownload(val files: List<DownloadableFile>) : CourseDetailAction

    /** Start the downloads that were asked about. */
    data object ConfirmBulkDownload : CourseDetailAction

    /** Do not download them. */
    data object DismissBulkDownload : CourseDetailAction

    /** Stop the running downloads of a section or folder. */
    data class CancelBulkDownload(val files: List<DownloadableFile>) : CourseDetailAction

    /** Open the downloaded copy in another app. */
    data class OpenFile(val file: FileUiModel) : CourseDetailAction
}
