package it.polimi.webeep.feature.deadlines

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.deadlines.domain.RefreshDeadlinesUseCase
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import it.polimi.webeep.util.fakes.FakeDeadlineNotifications
import it.polimi.webeep.util.fakes.FakeDeadlineReminders
import it.polimi.webeep.util.fakes.FakeDeadlinesRepository
import it.polimi.webeep.util.fakes.FakeSettingsRepository
import it.polimi.webeep.util.fakes.FakeSyncNotifications
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DeadlineReminderWorkerTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val repository = FakeDeadlinesRepository()
    private val settings = FakeSettingsRepository()
    private val notifications = FakeDeadlineNotifications()
    private val syncNotifications = FakeSyncNotifications()
    private val reminders = FakeDeadlineReminders()
    private val tokens: TokenProvider = mockk()
    private val session = MutableStateFlow(SessionState.ACTIVE)
    private val now = System.currentTimeMillis()

    @Before
    fun setUp() {
        coEvery { tokens.getToken() } answers { "token".takeIf { session.value == SessionState.ACTIVE } }
        every { tokens.sessionState } returns session
        // Its reminder, a day before, was ten minutes ago.
        repository.cached.value = listOf(deadline(1, now + DAY - 600_000L), deadline(2, now + 3 * DAY))
    }

    private suspend fun run(plannedAt: Long = now - 600_000L): ListenableWorker.Result =
        TestListenableWorkerBuilder.from(context, DeadlineReminderWorker::class.java)
            .setInputData(workDataOf(DeadlineReminderWorker.INPUT_PLANNED_AT to plannedAt))
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, parameters: WorkerParameters): ListenableWorker =
                    DeadlineReminderWorker(
                        appContext,
                        parameters,
                        tokens,
                        RefreshDeadlinesUseCase(repository, reminders),
                        repository,
                        settings,
                        notifications,
                        syncNotifications,
                        reminders
                    )
            })
            .build()
            .doWork()

    private fun recalled() = notifications.reminded.flatten().map { it.eventId }

    @Test
    fun `offline it recalls from the cache and plans what comes after`() = runTest {
        assertEquals(ListenableWorker.Result.success(), run())

        assertEquals(listOf(1L), recalled())
        assertTrue(reminders.plannedAfter.single() >= now)
    }

    @Test
    fun `what was handed in meanwhile is not recalled`() = runTest {
        repository.onRefresh = { Resource.Success(emptyList()) }

        run()

        assertEquals(emptyList<Long>(), recalled())
    }

    @Test
    fun `a server that does not answer cannot hold a reminder back`() = runTest {
        repository.onRefresh = { awaitCancellation() }

        assertEquals(ListenableWorker.Result.success(), run())

        assertEquals(listOf(1L), recalled())
    }

    @Test
    fun `an expired session still gets its reminders, without asking the server`() = runTest {
        session.value = SessionState.EXPIRED

        run()

        assertEquals(listOf(1L), recalled())
        assertEquals(0, repository.refreshCount)
        assertEquals(0, syncNotifications.expiredNotifyCount)
    }

    @Test
    fun `a session that expires here is reported, as the sync would`() = runTest {
        repository.onRefresh = {
            session.value = SessionState.EXPIRED
            Resource.Error(it.polimi.webeep.core.common.DataError.Unauthorized)
        }

        run()

        assertEquals(1, syncNotifications.expiredNotifyCount)
        assertEquals(listOf(1L), recalled())
    }

    @Test
    fun `reminders turned off since then are not shown`() = runTest {
        settings.deadlineReminder.value = DeadlineReminder.OFF

        run()

        assertEquals(emptyList<Long>(), recalled())
    }

    @Test
    fun `the name of the class never changes`() {
        assertEquals("it.polimi.webeep.feature.deadlines.DeadlineReminderWorker", DeadlineReminderWorker::class.java.name)
    }
}
