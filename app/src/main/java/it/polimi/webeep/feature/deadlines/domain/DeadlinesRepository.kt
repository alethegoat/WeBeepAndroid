package it.polimi.webeep.feature.deadlines.domain

import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import kotlinx.coroutines.flow.Flow

/** What the user has to hand in or answer, in every course. */
interface DeadlinesRepository {

    /** The cached list, soonest first; it includes what is overdue and not done. */
    fun observeDeadlines(): Flow<List<Deadline>>

    /** When the cached list was fetched, in epoch milliseconds; null when it is empty. */
    fun observeLastSync(): Flow<Long?>

    /** Whether the server can tell the deadlines. `false` also when it cannot be asked. */
    suspend fun isSupported(): Boolean

    /**
     * Replaces the cached list with the server's, which must support it. Use [RefreshDeadlinesUseCase], which also plans the
     * reminders again.
     */
    suspend fun refresh(): Resource<List<Deadline>>
}
