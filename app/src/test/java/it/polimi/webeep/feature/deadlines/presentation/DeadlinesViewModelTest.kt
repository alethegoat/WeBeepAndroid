package it.polimi.webeep.feature.deadlines.presentation

import app.cash.turbine.test
import it.polimi.webeep.R
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.feature.deadlines.deadline
import it.polimi.webeep.feature.deadlines.domain.GetDeadlinesUseCase
import it.polimi.webeep.feature.deadlines.domain.RefreshDeadlinesUseCase
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeDeadlineReminders
import it.polimi.webeep.util.fakes.FakeDeadlinesRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DeadlinesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeDeadlinesRepository()
    private val online = MutableStateFlow(true)
    private val connectivity = object : ConnectivityObserver {
        override val isOnline = online
    }
    private val viewModel by lazy {
        val refresh = RefreshDeadlinesUseCase(repository, FakeDeadlineReminders())
        DeadlinesViewModel(GetDeadlinesUseCase(repository, refresh, connectivity), repository, connectivity)
    }
    private val state get() = viewModel.uiState.value

    private fun shown() = (state.content as DeadlinesContent.Items).deadlines

    private fun serverHas(vararg deadlines: Deadline) {
        repository.onRefresh = { Resource.Success(deadlines.toList()) }
    }

    @Test
    fun `the cached list is shown while the server answers`() = runTest {
        val answer = CompletableDeferred<Unit>()
        repository.cached.value = listOf(deadline(1, 10L))
        repository.onRefresh = {
            answer.await()
            Resource.Success(listOf(deadline(1, 10L), deadline(2, 20L)))
        }

        assertEquals(listOf(1L), shown().map { it.id })
        assertEquals(RefreshState.Running, state.refresh)

        answer.complete(Unit)
        assertEquals(listOf(1L, 2L), shown().map { it.id })
        assertEquals(RefreshState.Done, state.refresh)
    }

    @Test
    fun `a row has the title of the course, not its code`() = runTest {
        serverHas(deadline(1, 10L))

        assertEquals(
            DeadlineUiModel(1, "Homework 1", "Analisi", "assign", 10L, "https://webeep.polimi.it/mod/assign/view.php?id=1"),
            shown().single()
        )
    }

    @Test
    fun `nothing is claimed until the server has answered`() = runTest {
        val answer = CompletableDeferred<Unit>()
        repository.onRefresh = {
            answer.await()
            Resource.Success(emptyList())
        }
        assertEquals(DeadlinesContent.Loading, state.content)

        answer.complete(Unit)
        assertTrue(shown().isEmpty())
    }

    @Test
    fun `without a cache a failure takes the screen, with one it is only a notice`() = runTest {
        assertEquals(DeadlinesContent.Error(R.string.error_data_network), state.content)

        repository.cached.value = listOf(deadline(1, 10L))
        assertEquals(1, shown().size)
        assertNotNull(state.refreshProblem)
    }

    @Test
    fun `retrying after an error loads again`() = runTest {
        assertTrue(state.content is DeadlinesContent.Error)
        serverHas(deadline(1, 10L))

        viewModel.onAction(DeadlinesAction.Retry)

        assertEquals(1, shown().size)
    }

    @Test
    fun `a pull shows its spinner until the answer`() = runTest {
        serverHas(deadline(1, 10L))
        assertFalse(state.isRefreshing)
        val answer = CompletableDeferred<Unit>()
        repository.onRefresh = {
            answer.await()
            Resource.Error(DataError.Server("unknown"))
        }

        viewModel.onAction(DeadlinesAction.Refresh)
        assertTrue(state.isRefreshing)

        answer.complete(Unit)
        assertFalse(state.isRefreshing)
        assertEquals(1, shown().size)
    }

    @Test
    fun `it loads by itself when the connection returns`() = runTest {
        online.value = false
        serverHas(deadline(1, 10L))
        assertEquals(DeadlinesContent.Error(R.string.error_data_network), state.content)
        assertEquals(RefreshProblem.Offline, state.refreshProblem)

        online.value = true

        assertEquals(1, shown().size)
        assertNull(state.refreshProblem)
    }

    @Test
    fun `the time of the last update is part of the state`() = runTest {
        repository.lastSync.value = 5L

        assertEquals(5L, state.lastUpdatedAt)
    }

    @Test
    fun `a tap opens the page, if there is one`() = runTest {
        serverHas(deadline(1, 10L), deadline(2, 20L, url = null))

        viewModel.effects.test {
            viewModel.onAction(DeadlinesAction.OpenDeadline(shown()[1]))
            expectNoEvents()

            viewModel.onAction(DeadlinesAction.OpenDeadline(shown()[0]))
            assertEquals(DeadlinesEffect.OpenLink("https://webeep.polimi.it/mod/assign/view.php?id=1"), awaitItem())
        }
    }
}
