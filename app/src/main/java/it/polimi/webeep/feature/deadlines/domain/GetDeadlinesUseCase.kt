package it.polimi.webeep.feature.deadlines.domain

import it.polimi.webeep.core.common.CachedList
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.cacheThenRefresh
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** Loads the deadlines: cache first, then network when online. */
class GetDeadlinesUseCase @Inject constructor(
    private val repository: DeadlinesRepository,
    private val refreshDeadlines: RefreshDeadlinesUseCase,
    private val connectivityObserver: ConnectivityObserver
) {
    /** Emits the cached deadlines, then the refreshed list, each time with the state of the refresh; see [cacheThenRefresh]. */
    operator fun invoke(): Flow<CachedList<Deadline>> = cacheThenRefresh(
        cache = repository.observeDeadlines(),
        connectivity = connectivityObserver,
        refresh = { refreshDeadlines() }
    )
}
