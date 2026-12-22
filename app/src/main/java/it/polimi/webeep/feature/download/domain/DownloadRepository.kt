package it.polimi.webeep.feature.download.domain

import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import java.io.File
import kotlinx.coroutines.flow.Flow

/**
 * Downloads Moodle files into app-private storage. A download keeps going when the app is closed and waits for the
 * network; its state is read from [snapshot].
 */
interface DownloadRepository {
    /** Running and failed downloads together with the copies on the device; emits on change and never throws. */
    val snapshot: Flow<DownloadSnapshot>

    /** Starts the download of [file], unless one for the same file is already queued or running. */
    suspend fun enqueue(file: DownloadableFile)

    /** Stops the download of [file] and discards what was transferred. A finished copy stays. */
    suspend fun cancel(file: DownloadableFile)

    /** The finished copy of [file] on the device, current or not; null when there is none. */
    suspend fun downloadedCopy(file: DownloadableFile): File?

    /** The finished copy of the version [file] describes; null when there is none or it is outdated. */
    suspend fun currentCopy(file: DownloadableFile): File?

    /** Stops every download and deletes all downloaded files. Used when a session ends. */
    suspend fun clearAll()
}
