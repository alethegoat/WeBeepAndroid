package it.polimi.webeep.util.fakes

import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.StoredFile
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDownloadRepository : DownloadRepository {
    override val snapshot = MutableStateFlow(DownloadSnapshot())

    val enqueued = mutableListOf<DownloadableFile>()
    val cancelled = mutableListOf<DownloadableFile>()

    /** Copies on the device by file key. */
    val files = mutableMapOf<String, File>()

    /** The subset of [files] that is outdated, by file key. */
    val outdated = mutableSetOf<String>()

    override val storedFiles = MutableStateFlow(emptyList<StoredFile>())

    val deleted = mutableListOf<String>()

    var free = Long.MAX_VALUE

    var clears = 0

    /** Thrown by [clearAll], when set. */
    var clearFailure: Exception? = null

    override suspend fun enqueueAll(files: List<DownloadableFile>) {
        enqueued += files
    }

    override suspend fun cancelAll(files: List<DownloadableFile>) {
        cancelled += files
    }

    override suspend fun deleteCopies(localNames: List<String>) {
        deleted += localNames
    }

    override suspend fun freeSpace(): Long = free

    override suspend fun enqueue(file: DownloadableFile) {
        enqueued += file
    }

    override suspend fun cancel(file: DownloadableFile) {
        cancelled += file
    }

    override suspend fun downloadedCopy(file: DownloadableFile): File? = files[file.key]

    override suspend fun currentCopy(file: DownloadableFile): File? = files[file.key]?.takeIf { file.key !in outdated }

    override suspend fun clearAll() {
        clearFailure?.let { throw it }
        clears++
    }
}
