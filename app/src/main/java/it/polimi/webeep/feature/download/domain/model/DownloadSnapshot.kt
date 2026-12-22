package it.polimi.webeep.feature.download.domain.model

/** A finished copy on the device, as recorded when it was saved. */
data class DownloadedCopy(val key: String, val localName: String, val sizeBytes: Long, val timeModified: Long?) {
    /**
     * Whether this copy is the version [file] describes. Moodle's modification time decides when both sides know it,
     * because the same file can be listed under different names; otherwise the local name, which changes with the URL.
     */
    fun isCurrentFor(file: DownloadableFile): Boolean = if (timeModified != null && file.timeModified != null) {
        timeModified == file.timeModified
    } else {
        localName == file.localName
    }
}

/**
 * What is being downloaded and what is on the device, both by [DownloadableFile.key].
 *
 * @property active only [DownloadState.Queued], [DownloadState.Downloading] and [DownloadState.Failed].
 */
data class DownloadSnapshot(val active: Map<String, DownloadState> = emptyMap(), val copies: Map<String, DownloadedCopy> = emptyMap()) {
    /**
     * A running download wins; then a current copy, even over an earlier failure; then the failure; then an outdated
     * copy.
     */
    fun stateOf(file: DownloadableFile): DownloadState {
        val running = active[file.key]
        val copy = copies[file.key]
        return when {
            running is DownloadState.Queued || running is DownloadState.Downloading -> running
            copy?.isCurrentFor(file) == true -> DownloadState.Completed
            running is DownloadState.Failed -> running
            copy != null -> DownloadState.UpdateAvailable
            else -> DownloadState.NotStarted
        }
    }
}
