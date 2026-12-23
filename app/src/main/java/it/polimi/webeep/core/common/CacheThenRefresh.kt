package it.polimi.webeep.core.common

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Where the network refresh behind a cached list stands. */
sealed interface RefreshState {
    /** The answer is still awaited: an empty list does not mean there is nothing. */
    data object Running : RefreshState

    /** The list is as fresh as the server's answer. */
    data object Done : RefreshState

    /** Nothing was requested because the device has no connection. */
    data object Offline : RefreshState

    /** The refresh was tried and failed with [error]; the list is what was cached before. */
    data class Failed(val error: DataError) : RefreshState
}

/** Whether only a connection was missing, so that getting one back is a reason to try again. */
val RefreshState.waitsForNetwork: Boolean
    get() = this == RefreshState.Offline || (this is RefreshState.Failed && error == DataError.Network)

/** The cached [items] together with the outcome, so far, of refreshing them. */
data class CachedList<T>(val items: List<T>, val refresh: RefreshState)

/**
 * Offline-first loading shared by the list use cases: emits [cache] as it changes, each time with the state of
 * the [refresh], which runs once and only when online. A failure never hides the cached items: the screen decides
 * how to say it, depending on whether it has something to show.
 */
fun <T> cacheThenRefresh(
    cache: Flow<List<T>>,
    connectivity: ConnectivityObserver,
    refresh: suspend () -> Resource<List<T>>
): Flow<CachedList<T>> = channelFlow {
    val state = MutableStateFlow<RefreshState>(RefreshState.Running)
    val items = cache.stateIn(this)
    val cacheShown = CompletableDeferred<Unit>()

    launch {
        items.combine(state) { items, refreshState -> CachedList(items, refreshState) }.collect {
            send(it)
            cacheShown.complete(Unit)
        }
    }

    // What is on the device comes first, however quick the refresh is.
    cacheShown.await()

    val online = runCatchingCancellable { connectivity.isOnline.first() }.getOrDefault(true)
    val result = if (online) refresh() else null
    if (result is Resource.Success && result.data.isNotEmpty()) {
        // The cache reports a write shortly after it: "done" with the old empty list would flash "nothing here".
        withTimeoutOrNull(CACHE_CATCH_UP_MILLIS) { items.first { it.isNotEmpty() } }
    }
    state.value = result?.toRefreshState() ?: RefreshState.Offline
}

/** Only a guard: a cache that never shows what was fetched must not leave the screen loading. */
private const val CACHE_CATCH_UP_MILLIS = 2_000L

private fun Resource<*>.toRefreshState(): RefreshState = when (this) {
    is Resource.Success -> RefreshState.Done
    is Resource.Error -> RefreshState.Failed(error)
}
