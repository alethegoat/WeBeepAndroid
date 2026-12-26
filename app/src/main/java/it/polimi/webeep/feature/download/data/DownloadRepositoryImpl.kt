package it.polimi.webeep.feature.download.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import dagger.hilt.android.qualifiers.ApplicationContext
import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.feature.download.DownloadWorker
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.StoredFile
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** [DownloadRepository] on WorkManager: one unique work per Moodle file, and the record kept by [DownloadStorage]. */
@Singleton
class DownloadRepositoryImpl internal constructor(
    private val storage: DownloadStorage,
    private val workManagerProvider: () -> WorkManager
) : DownloadRepository {

    @Inject
    constructor(@ApplicationContext context: Context, storage: DownloadStorage) : this(storage, { WorkManager.getInstance(context) })

    /** Without it, files still being enqueued would start after the user has stopped them all, or has logged out. */
    private val bulkMutex = Mutex()

    private val workManager: WorkManager
        get() = workManagerProvider()

    override val snapshot: Flow<DownloadSnapshot> = flow {
        storage.reconcile()
        val active = flow { emitAll(workManager.getWorkInfosByTagFlow(TAG).map(::activeStates)) }.catch { emit(emptyMap()) }
        val copies = flow { emitAll(storage.observeCopies()) }.catch { emit(emptyMap()) }
        emitAll(combine(active, copies, ::DownloadSnapshot))
    }.distinctUntilChanged()

    override val storedFiles: Flow<List<StoredFile>> = flow {
        storage.reconcile()
        emitAll(storage.storedFiles)
    }.catch { emit(emptyList()) }.distinctUntilChanged()

    override suspend fun enqueueAll(files: List<DownloadableFile>) {
        // Leaving the screen half way must not leave half a folder.
        withContext(NonCancellable) { bulkMutex.withLock { files.distinctBy { it.key }.forEach { enqueue(it) } } }
    }

    override suspend fun cancelAll(files: List<DownloadableFile>) {
        withContext(NonCancellable) { bulkMutex.withLock { files.distinctBy { it.key }.forEach { cancel(it) } } }
    }

    override suspend fun deleteCopies(localNames: List<String>) {
        withContext(NonCancellable) { runCatchingCancellable { storage.delete(localNames) } }
    }

    override suspend fun freeSpace(): Long = runCatchingCancellable { storage.availableSpace() }.getOrDefault(0L)

    override suspend fun enqueue(file: DownloadableFile) {
        runCatchingCancellable {
            storage.reconcile()
            val request = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setInputData(file.toWorkData())
                // An explicit tap runs on any network: the Wi-Fi-only setting is about background sync.
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_DELAY_SECONDS, TimeUnit.SECONDS)
                .addTag(TAG)
                .addTag(KEY_TAG_PREFIX + file.key)
                .build()
            workManager.enqueueUniqueWork(uniqueName(file.key), ExistingWorkPolicy.KEEP, request).await()
        }
    }

    override suspend fun cancel(file: DownloadableFile) {
        // The partial file must go even if the screen that asked is closed in the meantime.
        withContext(NonCancellable) {
            runCatchingCancellable { workManager.cancelUniqueWork(uniqueName(file.key)).await() }
            runCatchingCancellable { storage.discardAllOf(file) }
        }
    }

    override suspend fun downloadedCopy(file: DownloadableFile): File? = runCatchingCancellable { storage.copyOf(file.key) }.getOrNull()

    override suspend fun currentCopy(file: DownloadableFile): File? = runCatchingCancellable { storage.currentCopyOf(file) }.getOrNull()

    override suspend fun clearAll() {
        // Under the lock, or the rest of a folder still being enqueued would be downloaded for the next user.
        bulkMutex.withLock {
            runCatchingCancellable { workManager.cancelAllWorkByTag(TAG).await() }
            storage.clear()
            // Finished and cancelled work keeps its input, which names the previous user's files, for a day otherwise.
            runCatchingCancellable { workManager.pruneWork().await() }
        }
    }

    private fun activeStates(infos: List<WorkInfo>): Map<String, DownloadState> {
        val states = HashMap<String, DownloadState>()
        infos.forEach { info ->
            val key = info.tags.firstOrNull { it.startsWith(KEY_TAG_PREFIX) }?.removePrefix(KEY_TAG_PREFIX)
            val state = stateOf(info)
            if (key == null || state == null) return@forEach
            // A failure never hides a newer attempt.
            if (state !is DownloadState.Failed || key !in states) states[key] = state
        }
        return states
    }

    private fun stateOf(info: WorkInfo): DownloadState? = when (info.state) {
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> DownloadState.Queued
        WorkInfo.State.RUNNING -> runningState(info.progress.getInt(DownloadWorker.KEY_PERCENT, NOT_STARTED_TRANSFER))
        WorkInfo.State.FAILED -> DownloadState.Failed(info.outputData.getBoolean(DownloadWorker.KEY_OUT_OF_SPACE, false))
        WorkInfo.State.SUCCEEDED, WorkInfo.State.CANCELLED -> null
    }

    // Running without progress means the worker is still waiting for one of the transfer slots.
    private fun runningState(percent: Int): DownloadState = when (percent) {
        NOT_STARTED_TRANSFER -> DownloadState.Queued
        DownloadWorker.PERCENT_UNKNOWN -> DownloadState.Downloading(null)
        else -> DownloadState.Downloading(percent)
    }

    private fun uniqueName(key: String): String = "download-${FileUtils.stableUrlHash(key)}"

    private companion object {
        const val TAG = "download"
        const val KEY_TAG_PREFIX = "download-key:"
        const val BACKOFF_DELAY_SECONDS = 10L
        const val NOT_STARTED_TRANSFER = -2
    }
}
