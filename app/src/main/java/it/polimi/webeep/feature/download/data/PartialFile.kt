package it.polimi.webeep.feature.download.data

import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import java.io.File
import java.io.OutputStream

/**
 * The unfinished copy of one file, handed out by [DownloadStorage.open]. Every method that touches the disk fails with
 * [RevokedDownloadException] once the storage has given the file to someone else or removed it.
 */
class PartialFile internal constructor(
    private val storage: DownloadStorage,
    val file: DownloadableFile,
    internal val token: Long,
    internal val part: File,
    internal val etagFile: File,
    internal val target: File
) {
    /** Bytes already transferred. */
    suspend fun length(): Long = storage.owned(this) { part.length() }

    /** The validator of the version the partial file belongs to, when the server gave a strong one. */
    suspend fun etag(): String? = storage.owned(this) { etagFile.takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() } }

    /** Whether there are bytes on disk and the validator needed to go on from them. */
    suspend fun isResumable(): Boolean = length() > 0 && etag() != null

    /** Remembers [etag] for the bytes about to be written; null forgets any earlier one. */
    suspend fun storeEtag(etag: String?) {
        storage.owned(this) {
            if (etag == null) etagFile.delete() else etagFile.writeText(etag)
        }
    }

    /** A stream on the partial file, truncating it unless [append]. */
    suspend fun openOutput(append: Boolean): OutputStream = storage.openOutput(this, append)

    /** Deletes what was transferred, keeping the ownership so that it can be written again. */
    suspend fun discard() {
        storage.owned(this) {
            part.delete()
            etagFile.delete()
        }
    }

    /** Free space on the volume holding the file. */
    fun usableSpace(): Long = storage.freeSpace()
}
