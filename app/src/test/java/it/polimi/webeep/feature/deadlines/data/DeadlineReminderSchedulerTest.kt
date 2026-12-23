package it.polimi.webeep.feature.deadlines.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import it.polimi.webeep.feature.deadlines.DAY
import it.polimi.webeep.feature.deadlines.HOUR
import it.polimi.webeep.feature.deadlines.deadline
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import it.polimi.webeep.util.fakes.FakeDeadlineNotifications
import it.polimi.webeep.util.fakes.FakeDeadlinesRepository
import it.polimi.webeep.util.fakes.FakeSettingsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** On the real WorkManager, whose queue is what has to be right; no work runs, because its delay is never met. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DeadlineReminderSchedulerTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val repository = FakeDeadlinesRepository()
    private val settings = FakeSettingsRepository()
    private val notifications = FakeDeadlineNotifications()
    private lateinit var scheduler: DeadlineReminderScheduler
    private val now = System.currentTimeMillis()

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        scheduler = DeadlineReminderScheduler(repository, settings, notifications) { WorkManager.getInstance(context) }
    }

    private suspend fun waiting(): List<WorkInfo> = WorkManager.getInstance(context)
        .getWorkInfosByTagFlow(DeadlineReminderScheduler.TAG)
        .first()
        .filter { it.state == WorkInfo.State.ENQUEUED }

    private suspend fun plannedTimes() = waiting().map { info ->
        info.tags.single { it.startsWith("planned_at:") }.removePrefix("planned_at:").toLong()
    }

    private suspend fun plan(vararg deadlines: Deadline, after: Long = now) {
        repository.cached.value = deadlines.toList()
        scheduler.plan(after)
    }

    @Test
    fun `one work waits, for the first reminder`() = runTest {
        plan(deadline(1, now + 2 * DAY), deadline(2, now + 3 * DAY))

        assertEquals(listOf(now + DAY), plannedTimes())
        assertTrue(waiting().single().initialDelayMillis in DAY - 60_000..DAY)
    }

    @Test
    fun `planning the same again changes nothing`() = runTest {
        plan(deadline(1, now + 2 * DAY))
        val work = waiting().single().id

        plan(deadline(1, now + 2 * DAY))

        assertEquals(listOf(work), waiting().map { it.id })
    }

    @Test
    fun `a moved deadline moves the reminder and one that is done takes it away`() = runTest {
        plan(deadline(1, now + 2 * DAY))

        plan(deadline(1, now + 4 * DAY))
        assertEquals(listOf(now + 3 * DAY), plannedTimes())

        plan()
        assertEquals(emptyList<Long>(), plannedTimes())
    }

    @Test
    fun `the setting moves the reminder and can turn it off`() = runTest {
        plan(deadline(1, now + 2 * DAY))

        settings.deadlineReminder.value = DeadlineReminder.THREE_HOURS
        scheduler.plan(now)
        assertEquals(listOf(now + 2 * DAY - 3 * HOUR), plannedTimes())

        settings.deadlineReminder.value = DeadlineReminder.OFF
        scheduler.plan(now)
        assertEquals(emptyList<Long>(), plannedTimes())
    }

    @Test
    fun `a reminder that Android is holding back stays, and nothing else waits`() = runTest {
        plan(deadline(1, now + 2 * DAY))

        // An hour past the time it was planned for, still in the queue.
        plan(deadline(1, now + 2 * DAY), deadline(2, now + 9 * DAY), after = now + DAY + HOUR)

        assertEquals(listOf(now + DAY), plannedTimes())
    }

    @Test
    fun `calls at the same moment leave one work`() = runTest {
        repository.cached.value = listOf(deadline(1, now + 2 * DAY))

        List(5) { async { scheduler.plan(now) } }.awaitAll()

        assertEquals(listOf(now + DAY), plannedTimes())
    }

    @Test
    fun `cancelling takes away what is planned and what is shown`() = runTest {
        plan(deadline(1, now + 2 * DAY))

        scheduler.cancelAll()

        assertEquals(emptyList<Long>(), plannedTimes())
        assertEquals(1, notifications.cancelCount)
    }
}
