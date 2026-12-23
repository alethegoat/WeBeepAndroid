package it.polimi.webeep.feature.download.data

import android.app.Application
import it.polimi.webeep.core.common.AppDirectories
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.database.dao.CourseContentDao
import it.polimi.webeep.core.database.dao.DownloadDao
import it.polimi.webeep.core.database.entity.DownloadEntity
import it.polimi.webeep.core.di.IoDispatcher
import it.polimi.webeep.core.storage.LocalFileStore
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy
import it.polimi.webeep.feature.download.domain.model.StoredFile
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Space a download leaves free on the device. */
internal const val FREE_SPACE_MARGIN_BYTES = 16L * 1024L * 1024L

/** A writer lost its file: it was cancelled, replaced by a newer one, or the data was wiped. */
class RevokedDownloadException : IOException("The download no longer owns its file")

/**
 * Owns `filesDir/downloads` and the record of what is in it.
 *
 * WorkManager stops a worker asynchronously, so a late one can still be running after a cancel, a newer attempt or a
 * wipe. Every step that creates, truncates or commits a file therefore checks, under one lock, that the writer still
 * owns it: this is what keeps the previous user's file from appearing after a logout.
 */
@Singleton
class DownloadStorage internal constructor(
    private val context: Application,
    private val downloadDao: DownloadDao,
    private val contentDao: CourseContentDao,
    private val ioDispatcher: CoroutineDispatcher,
    private val usableSpace: (File) -> Long,
    private val clock: () -> Long,
    private val listFiles: (File) -> Array<File>? = File::listFiles
) {
    @Inject
    constructor(
        context: Application,
        downloadDao: DownloadDao,
        contentDao: CourseContentDao,
        @IoDispatcher ioDispatcher: CoroutineDispatcher
    ) : this(context, downloadDao, contentDao, ioDispatcher, { it.usableSpace }, System::currentTimeMillis)

    private class Owner(val fileKey: String, val token: Long) {
        var output: OutputStream? = null
    }

    private val store = LocalFileStore(File(context.filesDir, AppDirectories.DOWNLOADS))
    private val mutex = Mutex()
    private val owners = HashMap<String, Owner>()
    private var lastToken = 0L
    private val reconcileMutex = Mutex()

    @Volatile
    private var reconciled = false

    /**
     * Makes the record match the disk, once per process: moves downloads of old versions, forgets records without a
     * file, records files without one and drops abandoned partial files. The directory is listed once for all of it,
     * because a course with downloads waits for this when it is first opened. A failure never blocks downloads.
     */
    suspend fun reconcile() {
        if (reconciled) return
        reconcileMutex.withLock {
            if (reconciled) return
            withContext(ioDispatcher) {
                runCatchingCancellable { migrateLegacyDownloads() }
                runCatchingCancellable { listFiles(store.directory).orEmpty() }.onSuccess { entries ->
                    val (unfinished, others) = entries.partition(store::isUnfinished)
                    val finished = others.filter { it.isFile && it.length() > 0 }
                    runCatchingCancellable { dropRecordsWithoutFile(finished) }
                    runCatchingCancellable { recordUnknownFiles(finished) }
                    runCatchingCancellable { dropStalePartials(unfinished) }
                }
            }
            reconciled = true
        }
    }

    /**
     * Takes ownership of the partial file of [file], stopping any earlier writer of the same name. Null when the name
     * would leave the directory.
     */
    suspend fun open(file: DownloadableFile): PartialFile? {
        reconcile()
        return locked {
            store.ensureDirectory()
            val name = file.localName
            val target = containedChild(name) ?: return@locked null
            revoke(name)
            val owner = Owner(file.key, ++lastToken)
            owners[name] = owner
            val part = store.partFileFor(target)
            PartialFile(this, file, owner.token, part, File(part.parentFile, "$name${LocalFileStore.ETAG_SUFFIX}"), target)
        }
    }

    /** Turns the finished [partial] into the copy of its file and records it; false when it lost ownership. */
    suspend fun commit(partial: PartialFile): Boolean = locked {
        val name = partial.file.localName
        if (owners[name]?.token != partial.token || partial.part.length() == 0L) return@locked false
        withContext(NonCancellable) {
            revoke(name)
            owners.remove(name)
            store.commit(partial.part, partial.target)
            partial.etagFile.delete()
            record(partial.file, partial.target)
            removeOlderCopies(partial.file.key, name)
        }
        true
    }

    /** Takes the file away from its writer and deletes what it had transferred. */
    suspend fun discard(localName: String) {
        locked { revokeAndDeletePartial(localName) }
    }

    /** [discard] for [file] and for any other name under which the same Moodle file is being written. */
    suspend fun discardAllOf(file: DownloadableFile) {
        locked {
            val names = owners.filterValues { it.fileKey == file.key }.keys + file.localName
            names.forEach(::revokeAndDeletePartial)
        }
    }

    /**
     * Deletes the finished copies with these names on disk and their records. Partial files and their writers are left
     * alone.
     */
    suspend fun delete(localNames: List<String>) {
        reconcile()
        locked {
            withContext(NonCancellable) {
                localNames.chunked(MAX_NAMES_PER_STATEMENT).forEach { names ->
                    // Only finished files of this directory, and only those of which nothing is left.
                    val gone = names.filter { name ->
                        val file = containedChild(name)?.takeUnless(store::isUnfinished)
                        file != null && (file.delete() || !file.exists())
                    }
                    if (gone.isNotEmpty()) downloadDao.deleteByNames(gone)
                }
            }
        }
    }

    /** Stops every writer and deletes every file and record. */
    suspend fun clear() {
        // First, or a later migration of old downloads would bring the previous user's files back.
        reconcile()
        locked {
            owners.keys.toList().forEach(::revoke)
            owners.clear()
            listFiles(store.directory)?.forEach { it.deleteRecursively() }
            downloadDao.deleteAll()
        }
    }

    /** The finished copy of the Moodle file [fileKey], whatever its version. */
    suspend fun copyOf(fileKey: String): File? = findCopy(fileKey) { true }

    /** The finished copy of the version [file] describes, under whatever name it was saved. */
    suspend fun currentCopyOf(file: DownloadableFile): File? = findCopy(file.key) { it.toCopy()?.isCurrentFor(file) == true }

    private suspend fun findCopy(fileKey: String, matches: (DownloadEntity) -> Boolean): File? {
        reconcile()
        return withContext(ioDispatcher) {
            downloadDao.findByKey(fileKey)
                .filter(matches)
                .mapNotNull { containedChild(it.localName) }
                .firstOrNull { it.isFile && it.length() > 0 }
        }
    }

    /** Copies on the device by file key, following the record. */
    fun observeCopies(): Flow<Map<String, DownloadedCopy>> = downloadDao.observeAll().map { rows ->
        rows.sortedBy { it.downloadedAt }
            .mapNotNull { it.toCopy() }
            .associateBy { it.key }
    }

    /** Every finished copy with its course, following the record. */
    val storedFiles: Flow<List<StoredFile>>
        get() = downloadDao.observeWithCourse().map { rows ->
            rows.map { StoredFile(it.localName, it.sizeBytes, it.courseId, it.courseName) }
        }

    /** Bytes a download can still take. */
    suspend fun availableSpace(): Long = withContext(ioDispatcher) {
        // The space of a directory that does not exist yet reads as zero.
        store.ensureDirectory()
        (freeSpace() - FREE_SPACE_MARGIN_BYTES).coerceAtLeast(0L)
    }

    private fun DownloadEntity.toCopy(): DownloadedCopy? = fileKey?.let { DownloadedCopy(it, localName, sizeBytes, timeModified) }

    internal suspend fun <T> owned(partial: PartialFile, block: () -> T): T = locked {
        val owner = owners[partial.file.localName]
        if (owner?.token != partial.token) throw RevokedDownloadException()
        block()
    }

    internal suspend fun openOutput(partial: PartialFile, append: Boolean): OutputStream = owned(partial) {
        val owner = owners.getValue(partial.file.localName)
        owner.output?.close()
        store.ensureDirectory()
        FileOutputStream(partial.part, append).also { owner.output = it }
    }

    internal fun freeSpace(): Long = usableSpace(store.directory)

    private suspend fun <T> locked(block: suspend () -> T): T = withContext(ioDispatcher) {
        mutex.withLock {
            coroutineContext.ensureActive()
            block()
        }
    }

    /** Closing the stream makes a late writer fail on its next write instead of going on into a reused file. */
    private fun revoke(localName: String) {
        val owner = owners[localName] ?: return
        runCatchingCancellable { owner.output?.close() }
        owner.output = null
    }

    private fun revokeAndDeletePartial(localName: String) {
        revoke(localName)
        owners.remove(localName)
        val target = containedChild(localName) ?: return
        store.partFileFor(target).delete()
        File(target.parentFile, "$localName${LocalFileStore.ETAG_SUFFIX}").delete()
    }

    private fun containedChild(localName: String): File? = store.containedFile(localName)?.takeIf { it.name == localName }

    private suspend fun record(file: DownloadableFile, saved: File) {
        downloadDao.upsert(
            DownloadEntity(
                localName = saved.name,
                fileKey = file.key,
                courseId = file.courseId,
                displayName = file.name,
                sizeBytes = saved.length(),
                timeModified = file.timeModified,
                downloadedAt = clock()
            )
        )
    }

    private suspend fun removeOlderCopies(fileKey: String, keep: String) {
        val older = downloadDao.findByKey(fileKey).map { it.localName }.filter { it != keep }
        if (older.isEmpty()) return
        older.forEach { containedChild(it)?.delete() }
        downloadDao.deleteByNames(older)
    }

    /** One-shot move of files saved by older versions in external app storage; retried until it succeeds. */
    private fun migrateLegacyDownloads() {
        val marker = File(context.filesDir, MIGRATION_MARKER)
        if (marker.exists()) return
        val externalRoot = context.getExternalFilesDir(null) ?: return
        LegacyDownloadsMigration.migrate(File(externalRoot, AppDirectories.DOWNLOADS), store.directory)
        marker.createNewFile()
    }

    private suspend fun dropRecordsWithoutFile(finished: List<File>) {
        val onDisk = finished.map { it.name }.toSet()
        val missing = downloadDao.getAll().map { it.localName }.filter { it !in onDisk }
        if (missing.isNotEmpty()) downloadDao.deleteByNames(missing)
    }

    /** Files with no record, or one that does not say which file it is, are looked up among the cached contents. */
    private suspend fun recordUnknownFiles(finished: List<File>) {
        val records = downloadDao.getAll().associateBy { it.localName }
        val unknown = finished.filter { records[it.name]?.fileKey == null }
        if (unknown.isEmpty()) return
        val cached = contentDao.getAllFiles()
            .map { DownloadableFile.of(it.fileUrl, it.filename, it.fileSize, it.timeModified, it.courseId) }
            .associateBy { it.localName }
        unknown.forEach { file ->
            val match = cached[file.name]
            val previous = records[file.name]
            if (match == null && previous != null) return@forEach
            downloadDao.upsert(
                DownloadEntity(
                    localName = file.name,
                    fileKey = match?.key,
                    courseId = match?.courseId,
                    displayName = match?.name ?: file.name.replace(NAME_HASH, ""),
                    sizeBytes = file.length(),
                    timeModified = match?.timeModified,
                    downloadedAt = previous?.downloadedAt ?: file.lastModified()
                )
            )
        }
    }

    private fun dropStalePartials(unfinished: List<File>) {
        val limit = clock() - STALE_PARTIAL_AGE_MS
        // A validator is as old as the partial it belongs to, which is touched at every write.
        val stale = unfinished.filter { file ->
            val partial = File(file.parentFile, file.name.removeSuffix(".etag"))
            (if (partial.isFile) partial else file).lastModified() < limit
        }
        stale.forEach { it.delete() }
    }

    private companion object {
        /** SQLite limits how many values one statement can bind. */
        const val MAX_NAMES_PER_STATEMENT = 500
        const val MIGRATION_MARKER = "downloads_internal_migrated"
        val STALE_PARTIAL_AGE_MS = TimeUnit.DAYS.toMillis(7)

        /** The URL hash that `FileUtils.buildLocalFileName` puts before the extension. */
        val NAME_HASH = Regex("""-[0-9a-f]{12}(?=(\.[^.]*)?$)""")
    }
}
