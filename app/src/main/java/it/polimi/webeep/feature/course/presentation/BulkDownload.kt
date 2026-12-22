package it.polimi.webeep.feature.course.presentation

import androidx.compose.runtime.Immutable
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile

/** One action on many files is offered only when there are at least this many to act on. */
private const val MIN_BULK_FILES = 2

/** What a section or folder can do with all its files at once. */
@Immutable
sealed interface BulkAction {
    /** No button. */
    data object None : BulkAction

    /** Download [files]; [knownBytes] adds up the sizes Moodle gives. */
    data class Download(val files: List<DownloadableFile>, val knownBytes: Long, val hasUnknownSizes: Boolean) : BulkAction

    /** Stop the downloads of [files], which include those still about to be queued by a "download all". */
    data class Cancel(val files: List<DownloadableFile>) : BulkAction
}

/** The download of many files waiting for the user's confirmation. */
@Immutable
data class BulkDownloadPrompt(val files: List<DownloadableFile>, val knownBytes: Long, val hasUnknownSizes: Boolean, val freeBytes: Long) {
    val notEnoughSpace: Boolean get() = knownBytes > freeBytes
}

/** Whether a download of the file would bring something that is not on the device or on its way. */
internal fun DownloadState.isPending(): Boolean =
    this is DownloadState.NotStarted || this is DownloadState.UpdateAvailable || this is DownloadState.Failed

private fun DownloadState.isActive(): Boolean = this is DownloadState.Queued || this is DownloadState.Downloading

/** Running downloads come first: while several run, the only thing to do with them all is to stop them. */
internal fun bulkActionFor(files: List<DownloadableFile>, snapshot: DownloadSnapshot): BulkAction {
    if (files.count { snapshot.stateOf(it).isActive() } >= MIN_BULK_FILES) {
        return BulkAction.Cancel(files.filter { snapshot.stateOf(it) != DownloadState.Completed })
    }
    val pending = files.filter { snapshot.stateOf(it).isPending() }
    if (pending.size < MIN_BULK_FILES) return BulkAction.None
    return BulkAction.Download(
        files = pending,
        knownBytes = pending.sumOf { it.sizeBytes ?: 0L },
        hasUnknownSizes = pending.any { it.sizeBytes == null }
    )
}
