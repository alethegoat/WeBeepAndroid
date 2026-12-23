package it.polimi.webeep.feature.sync.domain

import kotlinx.coroutines.flow.Flow

/** Decides when the background sync runs. */
interface SyncScheduling {

    /**
     * Reschedules the periodic sync from the saved frequency and network settings: cancels it when logged out or set to
     * never. With [replaceExisting] `false` an already scheduled run is kept, so app starts do not reset its timing; with
     * `true` an automatic one-off still queued also follows the new settings.
     */
    suspend fun applyCurrentSettings(replaceExisting: Boolean = true)

    /**
     * Enqueues a one-off sync; does nothing when logged out. An automatic one is skipped if a one-off is already queued or
     * running.
     *
     * @param manual the user asked for a check: it runs even with background sync disabled, on any network and with a low
     * battery, replacing a one-off that is still waiting. A running one is left alone.
     */
    suspend fun enqueueImmediate(manual: Boolean = false)

    /**
     * Live status of the one-off sync. It follows the real work state, so a check that waits for a connection or
     * fails ends up [SyncRunStatus.QUEUED] or [SyncRunStatus.IDLE] instead of looking "in progress" forever.
     */
    fun oneShotStatus(): Flow<SyncRunStatus>

    /** Cancels both the periodic and the one-off sync. */
    fun cancelAll()
}
