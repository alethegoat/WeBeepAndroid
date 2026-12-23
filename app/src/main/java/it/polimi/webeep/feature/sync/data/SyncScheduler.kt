package it.polimi.webeep.feature.sync.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.feature.sync.CourseSyncWorker
import it.polimi.webeep.feature.sync.domain.SyncRunStatus
import it.polimi.webeep.feature.sync.domain.SyncScheduling
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * [SyncScheduling] on WorkManager.
 *
 * A session is detected from the persisted token, not the in-memory cache. Automatic work needs a connected network (unmetered
 * when Wi-Fi-only is on) and battery not low. A check the user asked for only needs a network: like an explicit download, it is
 * not held back by the settings about automatic checks.
 */
@Singleton
class SyncScheduler internal constructor(
    private val settingsRepository: SettingsRepository,
    private val tokenProvider: TokenProvider,
    private val workManagerProvider: () -> WorkManager
) : SyncScheduling {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        settingsRepository: SettingsRepository,
        tokenProvider: TokenProvider
    ) : this(settingsRepository, tokenProvider, { WorkManager.getInstance(context) })

    private val workManager: WorkManager
        get() = workManagerProvider()

    override suspend fun applyCurrentSettings(replaceExisting: Boolean) {
        if (!hasSession()) {
            cancelAll()
            return
        }

        val frequency = settingsRepository.syncFrequency.first()
        if (replaceExisting) updateQueuedAutomaticCheck(frequency)

        if (frequency == SyncFrequency.NEVER) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
            return
        }

        val (interval, unit) = when (frequency) {
            SyncFrequency.FIFTEEN_MINUTES -> FIFTEEN_MINUTES_INTERVAL to TimeUnit.MINUTES
            SyncFrequency.ONE_HOUR -> 1L to TimeUnit.HOURS
            SyncFrequency.TWELVE_HOURS -> TWELVE_HOURS_INTERVAL to TimeUnit.HOURS
            SyncFrequency.DAILY -> 1L to TimeUnit.DAYS
            SyncFrequency.NEVER -> return
        }

        val request = PeriodicWorkRequestBuilder<CourseSyncWorker>(interval, unit)
            .setConstraints(automaticConstraints())
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                BACKOFF_DELAY_MINUTES,
                TimeUnit.MINUTES
            )
            .build()

        val policy = if (replaceExisting) {
            ExistingPeriodicWorkPolicy.UPDATE
        } else {
            ExistingPeriodicWorkPolicy.KEEP
        }
        workManager.enqueueUniquePeriodicWork(UNIQUE_PERIODIC_WORK, policy, request)
    }

    override suspend fun enqueueImmediate(manual: Boolean) {
        if (!hasSession()) return
        if (manual) {
            // Replaces a check still waiting for its constraints or its retry, so this one starts now; a running one is left alone.
            val running = oneShotWork().any { it.state == WorkInfo.State.RUNNING }
            val policy = if (running) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE
            val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            enqueueOneShot(constraints, policy, workDataOf(CourseSyncWorker.INPUT_MANUAL_CHECK to true), tag = MANUAL_TAG)
        } else {
            if (settingsRepository.syncFrequency.first() == SyncFrequency.NEVER) return
            // KEEP: repeated calls (activity recreation, re-login) never restart a running sync.
            enqueueOneShot(automaticConstraints(), ExistingWorkPolicy.KEEP, launchCheck())
        }
    }

    /** A queued automatic check still carries the settings it was enqueued with. */
    private suspend fun updateQueuedAutomaticCheck(frequency: SyncFrequency) {
        val queued = oneShotWork().any {
            (it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED) && MANUAL_TAG !in it.tags
        }
        when {
            !queued -> return
            frequency == SyncFrequency.NEVER -> workManager.cancelUniqueWork(UNIQUE_ONE_SHOT_WORK)
            else -> enqueueOneShot(automaticConstraints(), ExistingWorkPolicy.REPLACE, launchCheck())
        }
    }

    private suspend fun oneShotWork(): List<WorkInfo> = workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_ONE_SHOT_WORK).first()

    private fun launchCheck(): Data = workDataOf(CourseSyncWorker.INPUT_LAUNCH_CHECK to true)

    private fun enqueueOneShot(constraints: Constraints, policy: ExistingWorkPolicy, input: Data, tag: String? = null) {
        val builder = OneTimeWorkRequestBuilder<CourseSyncWorker>()
            .setConstraints(constraints)
            .setInputData(input)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                BACKOFF_DELAY_MINUTES,
                TimeUnit.MINUTES
            )
        tag?.let(builder::addTag)
        workManager.enqueueUniqueWork(UNIQUE_ONE_SHOT_WORK, policy, builder.build())
    }

    override fun oneShotStatus(): Flow<SyncRunStatus> = workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_ONE_SHOT_WORK).map { infos ->
        val states = infos.map { it.state }
        when {
            WorkInfo.State.RUNNING in states -> SyncRunStatus.RUNNING
            WorkInfo.State.ENQUEUED in states || WorkInfo.State.BLOCKED in states -> SyncRunStatus.QUEUED
            else -> SyncRunStatus.IDLE
        }
    }.distinctUntilChanged()

    override fun cancelAll() {
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
        workManager.cancelUniqueWork(UNIQUE_ONE_SHOT_WORK)
    }

    /**
     * Reads the persisted session, not the in-memory cache: right after a cold start the cache is
     * still empty, and treating that as "logged out" used to cancel the periodic sync.
     */
    private suspend fun hasSession(): Boolean = !tokenProvider.getToken().isNullOrBlank()

    private suspend fun automaticConstraints(): Constraints {
        val wifiOnly = settingsRepository.wifiOnlySync.first()
        val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        return Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .setRequiresBatteryNotLow(true)
            .build()
    }

    /** Unique work names and timing constants. */
    companion object {
        /** Unique name of the periodic work; it is stored by WorkManager, so it must not change. */
        const val UNIQUE_PERIODIC_WORK = "CourseSyncWorker"

        /** Unique name of the one-off work; it is stored by WorkManager, so it must not change. */
        const val UNIQUE_ONE_SHOT_WORK = "CourseSyncWorkerImmediate"

        /** Tag telling a check the user asked for apart from an automatic one-off. */
        const val MANUAL_TAG = "manual_check"
        private const val FIFTEEN_MINUTES_INTERVAL = 15L
        private const val TWELVE_HOURS_INTERVAL = 12L
        private const val BACKOFF_DELAY_MINUTES = 10L
    }
}
