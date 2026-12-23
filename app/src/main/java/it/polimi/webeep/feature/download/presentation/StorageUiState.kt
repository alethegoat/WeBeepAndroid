package it.polimi.webeep.feature.download.presentation

import androidx.compose.runtime.Immutable

/** What the storage screen shows. [pendingDelete] is the deletion waiting for the user's confirmation. */
@Immutable
data class StorageUiState(val content: StorageContent = StorageContent.Loading, val pendingDelete: DeleteTarget? = null)

/** The mutually exclusive stages of the storage screen. */
@Immutable
sealed interface StorageContent {
    /** The files have not been counted yet. */
    data object Loading : StorageContent

    /** Nothing downloaded. */
    data object Empty : StorageContent

    /** [courses] are ordered biggest first, with the files of unknown courses last. */
    data class Files(val fileCount: Int, val totalBytes: Long, val freeBytes: Long, val courses: List<CourseStorage>) : StorageContent
}

/**
 * The downloads of one course; [courseId], [title] and [artKey] are null for the files whose course is not known.
 * [artKey] picks the colour of the course cover, which the shortened [title] is not enough to find.
 */
@Immutable
data class CourseStorage(
    val courseId: Int?,
    val title: String?,
    val sizeBytes: Long,
    val localNames: List<String>,
    val artKey: String? = null
) {
    val fileCount: Int get() = localNames.size
}

/** What a deletion is about. */
sealed interface DeleteTarget {
    /** The files of one row; [courseId] is null for the files whose course is not known. */
    data class Course(val courseId: Int?) : DeleteTarget

    /** Every download, running ones included. */
    data object All : DeleteTarget
}
