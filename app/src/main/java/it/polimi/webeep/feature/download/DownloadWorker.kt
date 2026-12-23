package it.polimi.webeep.feature.download

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.download.data.DownloadStorage
import it.polimi.webeep.feature.download.data.FileDownloader
import it.polimi.webeep.feature.download.data.PartialFile
import it.polimi.webeep.feature.download.data.TransferResult
import it.polimi.webeep.feature.download.data.toDownloadableFile
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

// The FQN is persisted in WorkManager's queue: moving or renaming this class breaks jobs already enqueued on installed apps.
/**
 * Downloads one file. It is neither expedited nor a foreground service: WorkManager stops a worker after 10 minutes, and
 * because the transfer resumes from where it stopped, a large file simply takes more than one run.
 */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val tokenProvider: TokenProvider,
    private val storage: DownloadStorage,
    private val downloader: FileDownloader
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val file = inputData.toDownloadableFile() ?: return Result.failure()
        // Also loads the session: WorkManager may have started the process just for this.
        tokenProvider.getToken() ?: return Result.failure()
        val partial = storage.open(file) ?: return Result.failure()
        if (keepsStartingOver(partial)) return giveUp(partial)

        return when (val transfer = transfer(partial)) {
            TransferResult.Complete -> if (storage.commit(partial)) Result.success() else Result.failure()
            is TransferResult.Interrupted -> if (shouldRetry(transfer)) {
                Result.retry()
            } else {
                giveUp(partial)
            }
            is TransferResult.Rejected ->
                if (transfer.outOfSpace) Result.failure(workDataOf(KEY_OUT_OF_SPACE to true)) else Result.failure()
        }
    }

    /** Runs the transfer while a second coroutine publishes its progress, at most twice a second. */
    private suspend fun transfer(partial: PartialFile): TransferResult = coroutineScope {
        val percent = MutableStateFlow<Int?>(null)
        val reporter = launch {
            percent.filterNotNull().collect {
                setProgress(workDataOf(KEY_PERCENT to it))
                delay(PROGRESS_INTERVAL_MS)
            }
        }
        val result = downloader.download(partial) { percent.value = it ?: PERCENT_UNKNOWN }
        reporter.cancelAndJoin()
        result
    }

    /**
     * WorkManager cancels a run that lasts 10 minutes and always schedules another, so [shouldRetry] never sees it. That
     * is fine while each run resumes; without a validator every run would download the same bytes again, for ever.
     */
    private suspend fun keepsStartingOver(partial: PartialFile): Boolean =
        runAttemptCount >= MAX_ATTEMPTS_FROM_ZERO && partial.length() > 0 && !partial.isResumable()

    // The count includes the runs WorkManager stopped, so what is already on disk decides which limit applies.
    private fun shouldRetry(transfer: TransferResult.Interrupted): Boolean =
        runAttemptCount + 1 < MAX_ATTEMPTS && (transfer.resumable || runAttemptCount < MAX_ATTEMPTS_FROM_ZERO)

    /** Fails, leaving on disk what a new request by the user can resume. */
    private suspend fun giveUp(partial: PartialFile): Result {
        if (!partial.isResumable()) partial.discard()
        return Result.failure()
    }

    /** What it publishes. */
    companion object {
        /** Percentage in the work's progress data, [PERCENT_UNKNOWN] when the size is unknown. */
        const val KEY_PERCENT = "percent"

        /** Set in the output of a failed work when the file did not fit on the device. */
        const val KEY_OUT_OF_SPACE = "out_of_space"

        /** Value of [KEY_PERCENT] while the size is unknown. */
        const val PERCENT_UNKNOWN = -1

        private const val PROGRESS_INTERVAL_MS = 500L
        private const val MAX_ATTEMPTS = 20
        private const val MAX_ATTEMPTS_FROM_ZERO = 5
    }
}
