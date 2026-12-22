package it.polimi.webeep.feature.download.domain

import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.StoredFile
import java.io.File
import kotlinx.coroutines.flow.Flow

/**
 * Downloads Moodle files into app-private storage. A download keeps going when the app is closed and waits for the
 * network; its state is read from [snapshot].
 */
interface DownloadRepository {
    /** Running and failed downloads together with the copies on the device; emits on change and never throws. */
    val snapshot: Flow<DownloadSnapshot>

    /** Every finished copy on the device with its course; emits on change and never throws. */
    val storedFiles: Flow<List<StoredFile>>

    /** Starts the download of [file], unless one for the same file is already queued or running. */
    suspend fun enqueue(file: DownloadableFile)

    /** Stops the download of [file] and discards what was transferred. A finished copy stays. */
    suspend fun cancel(file: DownloadableFile)

    /** [enqueue] for each of [files]; goes on if the caller is cancelled or one of them fails. */
    suspend fun enqueueAll(files: List<DownloadableFile>)

    /** [cancel] for each of [files], once a running [enqueueAll] is over; goes on if the caller is cancelled or one of them fails. */
    suspend fun cancelAll(files: List<DownloadableFile>)

    /** Deletes these finished copies and their records. Running downloads and partial files are left alone. */
    suspend fun deleteCopies(localNames: List<String>)

    /** Bytes a download can still take, never negative. */
    suspend fun freeSpace(): Long

    /** The finished copy of [file] on the device, current or not; null when there is none. */
    suspend fun downloadedCopy(file: DownloadableFile): File?

    /** The finished copy of the version [file] describes; null when there is none or it is outdated. */
    suspend fun currentCopy(file: DownloadableFile): File?

    /** Stops every download and deletes all downloaded files. Used when a session ends. */
    suspend fun clearAll()
}
