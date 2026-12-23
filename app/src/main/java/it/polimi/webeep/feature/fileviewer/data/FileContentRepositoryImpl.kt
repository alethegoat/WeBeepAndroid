package it.polimi.webeep.feature.fileviewer.data

import android.app.Application
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import it.polimi.webeep.core.common.AppDirectories
import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.common.MissingTokenException
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.resourceOf
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.di.IoDispatcher
import it.polimi.webeep.core.network.MoodleBinaryDownload
import it.polimi.webeep.core.network.MoodleFileUrlBuilder
import it.polimi.webeep.core.storage.LocalFileStore
import it.polimi.webeep.core.storage.mimeTypeForFileName
import it.polimi.webeep.feature.download.data.executeCancellable
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.fileviewer.domain.FileContentRepository
import it.polimi.webeep.feature.fileviewer.domain.LoadedContent
import it.polimi.webeep.feature.fileviewer.domain.MediaSource
import it.polimi.webeep.feature.fileviewer.domain.ReadingPositionRepository
import it.polimi.webeep.feature.fileviewer.domain.ViewerFile
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Downloads and classifies files for the viewer. Auth tokens are added only by
 * the OkHttp interceptors (pluginfile); files already saved in `downloads/` and
 * the bounded `viewer/` cache are reused without hitting the network.
 * Downloads are written to `.part` files and committed atomically, and cancelling the collector cancels the HTTP call.
 */
@Singleton
class FileContentRepositoryImpl @Inject constructor(
    private val tokenProvider: TokenProvider,
    private val okHttpClient: OkHttpClient,
    private val application: Application,
    private val downloadRepository: DownloadRepository,
    private val readingPositions: ReadingPositionRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : FileContentRepository {

    private val viewerCache by lazy {
        LocalFileStore(File(application.cacheDir, AppDirectories.VIEWER_CACHE), MAX_CACHE_BYTES)
    }

    /** Keyed by cache name, so that the page and "share" never write the same partial file at once. */
    private val cacheLocks = HashMap<String, CacheLock>()

    private class CacheLock {
        val mutex = Mutex()
        var users = 0
    }

    override fun load(file: ViewerFile): Flow<LoadedContent> = channelFlow {
        send(LoadedContent.Downloading(0L, file.size.takeIf { it > 0 }))
        val loaded = resourceOf { classify(file) }
        send(
            when (loaded) {
                is Resource.Success -> loaded.data
                is Resource.Error -> LoadedContent.Failed(loaded.error)
            }
        )
    }.flowOn(ioDispatcher)

    override suspend fun localCopy(file: ViewerFile): File = withContext(ioDispatcher) {
        fetch(file, onProgress = null)
    }

    override suspend fun discardCached(file: ViewerFile) {
        withContext(ioDispatcher) {
            val name = cacheName(file)
            withCacheLock(name) { cacheTarget(name).delete() }
        }
    }

    override fun resolveMimeType(file: ViewerFile): String {
        val mimeType = file.mimeType
        val isVague = mimeType.isBlank() ||
            mimeType == "application/octet-stream" ||
            mimeType == "application/forcedownload"
        if (!isVague) return mimeType
        return mimeTypeForFileName(file.title)
    }

    private suspend fun ProducerScope<LoadedContent>.classify(file: ViewerFile): LoadedContent {
        val title = file.title
        val mimeType = file.mimeType
        // Progress is best effort: dropped rather than slowing the download down.
        val onProgress: (LoadedContent.Downloading) -> Unit = { trySend(it) }
        return when {
            mimeType.startsWith("image/") -> LoadedContent.Image(fetch(file, onProgress))
            isPdf(file) -> {
                val local = fetch(file, onProgress)
                readPdfPageCount(local)
                    ?.let { pages ->
                        val initialPage = clampPage(readingPositions.lastPage(file.url), pages)
                        LoadedContent.Pdf(file = local, pageCount = pages, initialPage = initialPage)
                    }
                    ?: LoadedContent.CorruptPdf
            }
            mimeType.startsWith("video/") ||
                mimeType.startsWith("audio/") ||
                title.endsWith(".mp4", ignoreCase = true) -> LoadedContent.Media(mediaSource(file))
            isCodeFile(title, mimeType) -> {
                val local = fetch(file, onProgress)
                if (local.length() > MAX_CODE_VIEW_BYTES) {
                    LoadedContent.External(local, mimeType.ifBlank { "text/plain" })
                } else {
                    LoadedContent.Code(file = local, content = local.readText())
                }
            }
            else -> LoadedContent.External(fetch(file, onProgress), resolveMimeType(file))
        }
    }

    /** Audio and video play from the device when they are there, and are otherwise streamed without keeping a copy. */
    private suspend fun mediaSource(file: ViewerFile): MediaSource {
        // No lock: a copy still being made must not delay playback, and one that exists is complete.
        val local = downloadedCopy(file) ?: cachedCopy(cacheTarget(cacheName(file)))
        if (local != null) return MediaSource.Local(local)
        requireSession()
        return MediaSource.Remote(file.url)
    }

    private suspend fun requireSession() {
        tokenProvider.getToken() ?: throw MissingTokenException()
    }

    private suspend fun downloadedCopy(file: ViewerFile): File? {
        // By the record first: a new revision changes the URL, and so the name, of a file that is still the same.
        val downloadable = DownloadableFile.of(file.url, file.title, file.size, file.timeModified)
        downloadRepository.currentCopy(downloadable)?.let { return it }
        val localName = FileUtils.buildLocalFileName(file.title, file.url)
        return File(File(application.filesDir, AppDirectories.DOWNLOADS), localName).takeIf { it.exists() && it.length() > 0 }
    }

    /** One name for every way of asking for [file], so they share the cached copy and its lock. */
    private fun cacheName(file: ViewerFile): String {
        val extension = if (isPdf(file)) {
            "pdf"
        } else {
            MoodleFileUrlBuilder.extractExtension(file.title) ?: if (isCodeFile(file.title, file.mimeType)) "txt" else "tmp"
        }
        return "${FileUtils.stableUrlHash(file.url)}.$extension"
    }

    private fun cacheTarget(name: String): File =
        checkNotNull(viewerCache.containedFile(name)) { "Viewer cache name escaped its directory" }

    private fun cachedCopy(target: File): File? = target.takeIf { it.exists() && it.length() > 0 }?.also { viewerCache.touch(it) }

    /** [block] with exclusive use of the cache entry [name]; the lock is forgotten once nobody waits for it. */
    private suspend fun <T> withCacheLock(name: String, block: suspend () -> T): T {
        val lock = synchronized(cacheLocks) { cacheLocks.getOrPut(name) { CacheLock() }.also { it.users++ } }
        try {
            return lock.mutex.withLock { block() }
        } finally {
            synchronized(cacheLocks) {
                if (--lock.users == 0) cacheLocks.remove(name)
            }
        }
    }

    /** The copy of [file] on the device, downloading it into the viewer cache when there is none. */
    private suspend fun fetch(file: ViewerFile, onProgress: ((LoadedContent.Downloading) -> Unit)?): File {
        downloadedCopy(file)?.let { return it }
        val name = cacheName(file)
        return withCacheLock(name) {
            val target = cacheTarget(name)
            cachedCopy(target) ?: downloadToCache(file, target, onProgress)
        }
    }

    private suspend fun downloadToCache(file: ViewerFile, target: File, onProgress: ((LoadedContent.Downloading) -> Unit)?): File {
        // Only now: a file that is already on the device opens without a session.
        requireSession()
        val cacheStore = viewerCache
        cacheStore.ensureDirectory()
        val part = cacheStore.partFileFor(target)
        if (part.exists()) {
            part.delete()
        }

        val job = currentCoroutineContext()[Job]
        val request = Request.Builder().url(file.url).build()
        try {
            okHttpClient.newCall(request).executeCancellable { response ->
                val body = MoodleBinaryDownload.requireBinaryBody(response)
                val total = body.contentLength().takeIf { it > 0 } ?: file.size.takeIf { it > 0 }
                copyWithProgress(body.byteStream(), part, total, job, onProgress)
            }
        } catch (e: Exception) {
            part.delete()
            throw e
        }
        cacheStore.commit(part, target)
        // Only after success: a download that fails must not cost the files already cached.
        cacheStore.evict(keep = target)
        cacheStore.deleteStaleParts()
        return target
    }

    private fun copyWithProgress(
        input: InputStream,
        destination: File,
        totalBytes: Long?,
        job: Job?,
        onProgress: ((LoadedContent.Downloading) -> Unit)?
    ) {
        val step = totalBytes?.let { (it / 100).coerceAtLeast(MIN_PROGRESS_STEP_BYTES) } ?: UNKNOWN_PROGRESS_STEP_BYTES
        var lastReported = 0L
        val read = input.use { source ->
            destination.outputStream().use { output ->
                source.copyChunks(output, job) { copied ->
                    if (onProgress != null && copied - lastReported >= step) {
                        lastReported = copied
                        onProgress(LoadedContent.Downloading(copied, totalBytes))
                    }
                }
            }
        }
        onProgress?.invoke(LoadedContent.Downloading(read, totalBytes ?: read))
    }

    /** Copies in chunks, stopping when [job] is cancelled; returns the bytes copied. */
    private fun InputStream.copyChunks(output: OutputStream, job: Job?, onChunk: (Long) -> Unit): Long {
        val buffer = ByteArray(BUFFER_SIZE)
        var copied = 0L
        var count = read(buffer)
        while (count >= 0) {
            if (job?.isActive == false) throw CancellationException("Viewer download cancelled")
            output.write(buffer, 0, count)
            copied += count
            onChunk(copied)
            count = read(buffer)
        }
        return copied
    }

    /** Page count, or null when the file is not a readable PDF. */
    private fun readPdfPageCount(file: File): Int? = try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer -> renderer.pageCount }
        }
    } catch (_: Exception) {
        // A corrupted cached copy would otherwise fail on every retry.
        if (file.parentFile?.name == AppDirectories.VIEWER_CACHE) {
            file.delete()
        }
        null
    }

    private fun isPdf(file: ViewerFile): Boolean = file.mimeType == "application/pdf" || file.title.endsWith(".pdf", ignoreCase = true)

    private fun isCodeFile(title: String, mimeType: String): Boolean {
        if (mimeType.startsWith("text/")) return true
        val ext = MoodleFileUrlBuilder.extractExtension(title) ?: return false
        return ext in CODE_EXTENSIONS
    }

    private companion object {
        const val MAX_CACHE_BYTES = 80L * 1024L * 1024L
        const val MAX_CODE_VIEW_BYTES = 1L * 1024L * 1024L
        const val BUFFER_SIZE = 8 * 1024
        const val MIN_PROGRESS_STEP_BYTES = 32L * 1024L
        const val UNKNOWN_PROGRESS_STEP_BYTES = 256L * 1024L
        val CODE_EXTENSIONS = setOf(
            "java", "kt", "c", "cpp", "py", "vhd", "js", "html", "css", "json", "xml", "md", "txt", "csv"
        )
    }
}

/** The page to open at: the [saved] one while the document still has it, since a new revision may be shorter. */
internal fun clampPage(saved: Int?, pageCount: Int): Int = (saved ?: 0).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
