package it.polimi.webeep.feature.download.data

import android.system.ErrnoException
import android.system.OsConstants
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.di.IoDispatcher
import it.polimi.webeep.core.network.MoodleBinaryDownload
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** How one attempt at transferring a file ended. */
sealed interface TransferResult {
    /** The partial file holds the whole file. */
    data object Complete : TransferResult

    /** Cut short by something that may pass; [resumable] when the next attempt goes on from the bytes already on disk. */
    data class Interrupted(val resumable: Boolean) : TransferResult

    /** Trying again would not help; nothing is left on disk. [outOfSpace] when the file did not fit on the device. */
    data class Rejected(val outOfSpace: Boolean = false) : TransferResult
}

/**
 * Transfers a file into a [PartialFile], resuming an earlier attempt when the server still has the same version. No
 * token is put in the request here: the plugin-file interceptor adds it on the way out.
 */
@Singleton
class FileDownloader @Inject constructor(private val client: OkHttpClient, @IoDispatcher private val ioDispatcher: CoroutineDispatcher) {
    // OkHttp allows 5 calls per host and the REST calls share that budget, so files never take all of it.
    private val slots = Semaphore(MAX_CONCURRENT_TRANSFERS)

    /**
     * Waits for a free slot, then downloads the file of [writer]. [onProgress] is called first when the transfer
     * starts, with null while the size is unknown, then with 0 to 99. Cancellation keeps the partial file: WorkManager
     * also cancels when the network drops or its time is up, and the next run resumes.
     */
    suspend fun download(writer: PartialFile, onProgress: (percent: Int?) -> Unit): TransferResult = slots.withPermit {
        withContext(ioDispatcher) { Transfer(writer, onProgress).run() }
    }

    /** What is already on disk and the validator it was served with. */
    private data class Resume(val length: Long, val etag: String)

    private inner class Transfer(private val writer: PartialFile, private val onProgress: (Int?) -> Unit) {
        suspend fun run(): TransferResult {
            onProgress(null)
            return try {
                val etag = writer.etag()
                val length = writer.length()
                val resume = if (length > 0 && etag != null) Resume(length, etag) else null
                // A null result asks for one restart from zero.
                attempt(resume) ?: attempt(null) ?: reject()
            } catch (e: IOException) {
                coroutineContext.ensureActive()
                if (isOutOfSpace(e)) reject(outOfSpace = true) else interrupted()
            } catch (_: IllegalArgumentException) {
                reject()
            }
        }

        private suspend fun attempt(resume: Resume?): TransferResult? {
            val request = Request.Builder()
                .url(writer.file.url)
                // So that lengths and offsets are those of the file itself.
                .header("Accept-Encoding", "identity")
                .cacheControl(CacheControl.Builder().noCache().noStore().build())
                .apply {
                    if (resume != null) {
                        header("Range", "bytes=${resume.length}-")
                        header("If-Range", resume.etag)
                    }
                }
                .build()
            return client.newCall(request).executeCancellable { response -> handle(response, resume) }
        }

        private suspend fun handle(response: Response, resume: Resume?): TransferResult? {
            val code = response.code
            val isPartial = code == HttpURLConnection.HTTP_PARTIAL
            return when {
                code == HTTP_RANGE_NOT_SATISFIABLE -> restart()
                // Moodle's PHP ignores If-Range, so a range of another version or from another offset must be caught here.
                isPartial && (resume == null || !continues(response, resume)) -> restart()
                isTransient(code) -> interrupted()
                !response.isSuccessful -> reject()
                else -> save(response, resume.takeIf { isPartial })
            }
        }

        private suspend fun restart(): TransferResult? {
            writer.discard()
            return null
        }

        private suspend fun interrupted(): TransferResult =
            TransferResult.Interrupted(resumable = runCatchingCancellable { writer.isResumable() }.getOrDefault(false))

        private suspend fun reject(outOfSpace: Boolean = false): TransferResult {
            runCatchingCancellable { writer.discard() }
            return TransferResult.Rejected(outOfSpace)
        }

        private suspend fun save(response: Response, resume: Resume?): TransferResult {
            val body = try {
                MoodleBinaryDownload.requireBinaryBody(response)
            } catch (_: IllegalStateException) {
                return reject()
            }
            val start = resume?.length ?: 0L
            val rangeTotal = if (resume != null) contentRange(response)?.total else null
            val total = rangeTotal ?: body.contentLength().takeIf { it >= 0 }?.let { start + it }
            if (total != null && total - start > writer.usableSpace() - FREE_SPACE_MARGIN_BYTES) return reject(outOfSpace = true)

            // Opened, and so truncated, before the new validator is stored: the other way round, a process death in
            // between would pair the old bytes with the new version.
            writer.openOutput(append = resume != null).use { output ->
                if (resume == null) writer.storeEtag(response.header("ETag")?.takeIf(::isStrong))
                body.byteStream().use { input -> copy(input, output, start, total) }
            }
            return if (total != null && writer.length() != total) {
                writer.discard()
                TransferResult.Interrupted(resumable = false)
            } else {
                TransferResult.Complete
            }
        }

        private suspend fun copy(input: InputStream, output: OutputStream, start: Long, total: Long?) {
            val buffer = ByteArray(BUFFER_SIZE)
            var position = start
            var reported: Int? = null
            var count = input.read(buffer)
            while (count >= 0) {
                coroutineContext.ensureActive()
                output.write(buffer, 0, count)
                position += count
                val percent = total?.takeIf { it > 0 }?.let { (position * 100 / it).toInt().coerceIn(0, MAX_RUNNING_PERCENT) }
                if (percent != reported) {
                    reported = percent
                    onProgress(percent)
                }
                count = input.read(buffer)
            }
        }
    }

    private data class ContentRange(val start: Long, val total: Long?)

    private fun contentRange(response: Response): ContentRange? {
        val match = response.header("Content-Range")?.let(CONTENT_RANGE::matchEntire) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        return ContentRange(start, match.groupValues[2].toLongOrNull())
    }

    private fun continues(response: Response, resume: Resume): Boolean =
        response.header("ETag") == resume.etag && contentRange(response)?.start == resume.length

    private fun isStrong(etag: String): Boolean = etag.isNotBlank() && !etag.startsWith("W/")

    private fun isTransient(code: Int): Boolean =
        code == HttpURLConnection.HTTP_CLIENT_TIMEOUT || code == HTTP_TOO_MANY_REQUESTS || code >= HttpURLConnection.HTTP_INTERNAL_ERROR

    internal companion object {
        private const val MAX_CONCURRENT_TRANSFERS = 3
        private const val BUFFER_SIZE = 32 * 1024
        private const val MAX_RUNNING_PERCENT = 99
        private const val HTTP_RANGE_NOT_SATISFIABLE = 416
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private val CONTENT_RANGE = Regex("""bytes (\d+)-\d+/(\d+|\*)""")

        fun isOutOfSpace(error: Throwable): Boolean =
            generateSequence(error) { it.cause }.any { it is ErrnoException && it.errno == OsConstants.ENOSPC }
    }
}
