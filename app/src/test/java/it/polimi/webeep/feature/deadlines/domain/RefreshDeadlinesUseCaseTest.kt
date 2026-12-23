package it.polimi.webeep.feature.deadlines.domain

import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.deadlines.deadline
import it.polimi.webeep.util.fakes.FakeDeadlineReminders
import it.polimi.webeep.util.fakes.FakeDeadlinesRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshDeadlinesUseCaseTest {

    private val repository = FakeDeadlinesRepository()
    private val reminders = FakeDeadlineReminders()
    private val refresh = RefreshDeadlinesUseCase(repository, reminders)

    @Test
    fun `a new list plans the reminders again`() = runTest {
        repository.onRefresh = { Resource.Success(listOf(deadline(1, 10L))) }

        assertTrue(refresh() is Resource.Success)

        assertEquals(1, reminders.plannedAfter.size)
    }

    @Test
    fun `a failed refresh leaves the reminders as they are`() = runTest {
        assertEquals(DataError.Network, (refresh() as Resource.Error).error)

        assertTrue(reminders.plannedAfter.isEmpty())
    }

    @Test
    fun `in the background a server that cannot tell the deadlines is left alone`() = runTest {
        repository.supported = false
        assertNull(refresh.ifSupported())
        assertEquals(0, repository.refreshCount)

        repository.supported = true
        refresh.ifSupported()
        assertEquals(1, repository.refreshCount)
    }
}
