package it.polimi.webeep.feature.sync.domain

import it.polimi.webeep.feature.sync.domain.model.SyncState
import kotlinx.coroutines.flow.Flow

/** Persistent bookkeeping of the background sync: what it has seen and what it still has to tell the user. */
interface SyncStateRepository {

    /** Emits again whenever the background sync completes a check. */
    val lastCheckAt: Flow<Long?>

    /** How many times [clear] ran in this process: a run that sees it change is working for a user who is gone. */
    val clearCount: Int

    /** The stored state. */
    suspend fun read(): SyncState

    /** Atomic read-modify-write: [block] returns the new state and a result handed back to the caller. */
    suspend fun <T> update(block: (SyncState) -> Pair<SyncState, T>): T

    /** Forgets everything the sync knows, so the next run starts from a fresh baseline without notifying. */
    suspend fun clear()
}
