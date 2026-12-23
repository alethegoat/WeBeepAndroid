package it.polimi.webeep.feature.download.domain.model

/** Where a file stands on its way to local storage; shared by the course list and the file viewer. */
sealed interface DownloadState {
    /** Nothing on the device and nothing asked for. */
    data object NotStarted : DownloadState

    /** Asked for, waiting for the network or for a free transfer slot. */
    data object Queued : DownloadState

    /** Being transferred; [percent] is null when the size is unknown. */
    data class Downloading(val percent: Int?) : DownloadState

    /** The copy on the device is the current version. */
    data object Completed : DownloadState

    /** There is a copy on the device, but the file has changed since. */
    data object UpdateAvailable : DownloadState

    /** The last attempt failed for good; [outOfSpace] when the device had no room for the file. */
    data class Failed(val outOfSpace: Boolean = false) : DownloadState
}
