package it.polimi.webeep.core.common

import app.cash.turbine.test
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheThenRefreshTest {

    private val networkError = Resource.Error(DataError.Network, IOException("down"))

    private fun connectivity(online: Boolean) = object : ConnectivityObserver {
        override val isOnline: Flow<Boolean> = flowOf(online)
    }

    @Test
    fun `emits the cache as running before the refresh ends, then done`() = runTest {
        val cache = MutableStateFlow(listOf(1, 2))
        val answer = CompletableDeferred<Resource<List<Int>>>()

        cacheThenRefresh(cache, connectivity(true)) { answer.await() }.test {
            assertEquals(CachedList(listOf(1, 2), RefreshState.Running), awaitItem())
            answer.complete(Resource.Success(emptyList()))
            assertEquals(CachedList(listOf(1, 2), RefreshState.Done), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a successful refresh with an empty cache ends as an empty list that is done`() = runTest {
        cacheThenRefresh(MutableStateFlow(emptyList<Int>()), connectivity(true)) { Resource.Success(emptyList()) }.test {
            assertEquals(CachedList(emptyList<Int>(), RefreshState.Running), awaitItem())
            assertEquals(CachedList(emptyList<Int>(), RefreshState.Done), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an empty cache is not called done until what was fetched is in it`() = runTest {
        val cache = MutableStateFlow(emptyList<Int>())

        cacheThenRefresh(cache, connectivity(true)) { Resource.Success(listOf(1)) }.test {
            assertEquals(CachedList(emptyList<Int>(), RefreshState.Running), awaitItem())
            cache.value = listOf(1)
            var last = awaitItem()
            while (last.refresh == RefreshState.Running) last = awaitItem()
            assertEquals(CachedList(listOf(1), RefreshState.Done), last)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a cache that never shows what was fetched does not load for ever`() = runTest {
        cacheThenRefresh(MutableStateFlow(emptyList<Int>()), connectivity(true)) { Resource.Success(listOf(1)) }.test {
            awaitItem()
            assertEquals(CachedList(emptyList<Int>(), RefreshState.Done), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failed refresh is reported with the cached items`() = runTest {
        cacheThenRefresh(MutableStateFlow(listOf(1)), connectivity(true)) { networkError }.test {
            assertEquals(CachedList(listOf(1), RefreshState.Running), awaitItem())
            assertEquals(CachedList(listOf(1), RefreshState.Failed(DataError.Network)), awaitItem())
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failed refresh is reported with an empty cache too`() = runTest {
        cacheThenRefresh(MutableStateFlow(emptyList<Int>()), connectivity(true)) { Resource.Error(DataError.Unknown) }.test {
            assertEquals(CachedList(emptyList<Int>(), RefreshState.Running), awaitItem())
            assertEquals(CachedList(emptyList<Int>(), RefreshState.Failed(DataError.Unknown)), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `offline nothing is requested and the list says so`() = runTest {
        var refreshed = false

        cacheThenRefresh(MutableStateFlow(listOf(1)), connectivity(false)) {
            refreshed = true
            networkError
        }.test {
            assertEquals(CachedList(listOf(1), RefreshState.Running), awaitItem())
            assertEquals(CachedList(listOf(1), RefreshState.Offline), awaitItem())
            assertFalse(refreshed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a connectivity check that fails counts as online`() = runTest {
        val broken = object : ConnectivityObserver {
            override val isOnline: Flow<Boolean> = flow { throw IOException("no service") }
        }
        var refreshed = false

        cacheThenRefresh(MutableStateFlow(listOf(1)), broken) {
            refreshed = true
            Resource.Success(emptyList())
        }.test {
            awaitItem()
            assertEquals(RefreshState.Done, awaitItem().refresh)
            assertTrue(refreshed)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `later cache updates keep the outcome of the refresh`() = runTest {
        val cache = MutableStateFlow(listOf(1))

        cacheThenRefresh(cache, connectivity(true)) { networkError }.test {
            awaitItem()
            awaitItem()
            cache.value = listOf(1, 2)
            assertEquals(CachedList(listOf(1, 2), RefreshState.Failed(DataError.Network)), awaitItem())
            cancel()
        }
    }

    @Test
    fun `cancellation during refresh is not swallowed`() = runTest {
        cacheThenRefresh<Int>(MutableStateFlow(listOf(1)), connectivity(true)) { throw CancellationException("stop") }.test {
            assertEquals(CachedList(listOf(1), RefreshState.Running), awaitItem())
            awaitError()
        }
    }

    @Test
    fun `only a missing network is worth another try when it returns`() {
        assertTrue(RefreshState.Offline.waitsForNetwork)
        assertTrue(RefreshState.Failed(DataError.Network).waitsForNetwork)
        assertFalse(RefreshState.Running.waitsForNetwork)
        assertFalse(RefreshState.Done.waitsForNetwork)
        assertFalse(RefreshState.Failed(DataError.Unauthorized).waitsForNetwork)
        assertFalse(RefreshState.Failed(DataError.Server("x")).waitsForNetwork)
    }
}
