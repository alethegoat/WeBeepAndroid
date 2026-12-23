package it.polimi.webeep.feature.sync.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.feature.sync.CourseSyncWorker
import it.polimi.webeep.feature.sync.domain.SyncRunStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SyncSchedulerTest {

    private lateinit var workManager: WorkManager
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var tokenProvider: TokenProvider
    private lateinit var scheduler: SyncScheduler

    @Before
    fun setup() {
        workManager = mockk(relaxed = true)
        every { workManager.getWorkInfosForUniqueWorkFlow(SyncScheduler.UNIQUE_ONE_SHOT_WORK) } returns flowOf(emptyList())
        settingsRepository = mockk()
        every { settingsRepository.syncFrequency } returns flowOf(SyncFrequency.ONE_HOUR)
        every { settingsRepository.wifiOnlySync } returns flowOf(false)
        tokenProvider = mockk(relaxed = true)
        coEvery { tokenProvider.getToken() } returns "token"
        scheduler = SyncScheduler(settingsRepository, tokenProvider) { workManager }
    }

    @Test
    fun `immediate sync keeps running work and requires battery not low`() = runTest {
        val request = slot<OneTimeWorkRequest>()

        scheduler.enqueueImmediate()

        verify {
            workManager.enqueueUniqueWork(
                SyncScheduler.UNIQUE_ONE_SHOT_WORK,
                ExistingWorkPolicy.KEEP,
                capture(request)
            )
        }
        assertTrue(request.captured.workSpec.constraints.requiresBatteryNotLow())
    }

    @Test
    fun `immediate sync is skipped without a session`() = runTest {
        coEvery { tokenProvider.getToken() } returns null

        scheduler.enqueueImmediate()

        verify(exactly = 0) {
            workManager.enqueueUniqueWork(any<String>(), any(), any<OneTimeWorkRequest>())
        }
    }

    @Test
    fun `periodic sync is kept when the session is persisted but not cached in memory yet`() = runTest {
        // Cold start: the in-memory token is not loaded yet, the persisted one exists.
        every { tokenProvider.getTokenSync() } returns null

        scheduler.applyCurrentSettings(replaceExisting = false)

        verify(exactly = 0) { workManager.cancelUniqueWork(SyncScheduler.UNIQUE_PERIODIC_WORK) }
        verify {
            workManager.enqueueUniquePeriodicWork(
                SyncScheduler.UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                any<PeriodicWorkRequest>()
            )
        }
    }

    @Test
    fun `manual check runs even when background sync is disabled`() = runTest {
        every { settingsRepository.syncFrequency } returns flowOf(SyncFrequency.NEVER)

        scheduler.enqueueImmediate(manual = true)

        verify {
            workManager.enqueueUniqueWork(SyncScheduler.UNIQUE_ONE_SHOT_WORK, ExistingWorkPolicy.REPLACE, any<OneTimeWorkRequest>())
        }
    }

    @Test
    fun `manual check needs a network only, whatever the settings`() = runTest {
        every { settingsRepository.wifiOnlySync } returns flowOf(true)
        val scheduler = realScheduler()

        scheduler.enqueueImmediate(manual = true)

        val work = oneShotWork().single()
        assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
        assertFalse(work.constraints.requiresBatteryNotLow())
        assertTrue(SyncScheduler.MANUAL_TAG in work.tags)
    }

    @Test
    fun `automatic check follows the Wi-Fi setting and waits for enough battery`() = runTest {
        every { settingsRepository.wifiOnlySync } returns flowOf(true)

        realScheduler().enqueueImmediate()

        val work = oneShotWork().single()
        assertEquals(NetworkType.UNMETERED, work.constraints.requiredNetworkType)
        assertTrue(work.constraints.requiresBatteryNotLow())
        assertFalse(SyncScheduler.MANUAL_TAG in work.tags)
    }

    @Test
    fun `manual check replaces a queued automatic one, which does not come back over it`() = runTest {
        val scheduler = realScheduler()
        scheduler.enqueueImmediate()
        val automatic = oneShotWork().single()

        scheduler.enqueueImmediate(manual = true)
        val manual = oneShotWork().single()
        scheduler.enqueueImmediate()

        assertNotEquals(automatic.id, manual.id)
        assertEquals(manual.id, oneShotWork().single().id)
    }

    @Test
    fun `manual check leaves a running one alone`() = runTest {
        val running = mockk<WorkInfo> { every { state } returns WorkInfo.State.RUNNING }
        every { workManager.getWorkInfosForUniqueWorkFlow(SyncScheduler.UNIQUE_ONE_SHOT_WORK) } returns flowOf(listOf(running))

        scheduler.enqueueImmediate(manual = true)

        verify {
            workManager.enqueueUniqueWork(SyncScheduler.UNIQUE_ONE_SHOT_WORK, ExistingWorkPolicy.KEEP, any<OneTimeWorkRequest>())
        }
    }

    @Test
    fun `changing the Wi-Fi setting updates a queued automatic check`() = runTest {
        val wifiOnly = MutableStateFlow(false)
        every { settingsRepository.wifiOnlySync } returns wifiOnly
        val scheduler = realScheduler()
        scheduler.enqueueImmediate()

        wifiOnly.value = true
        scheduler.applyCurrentSettings()

        val work = oneShotWork().single()
        assertEquals(NetworkType.UNMETERED, work.constraints.requiredNetworkType)
        assertTrue(work.constraints.requiresBatteryNotLow())
    }

    @Test
    fun `changing the Wi-Fi setting leaves a queued manual check alone`() = runTest {
        val wifiOnly = MutableStateFlow(false)
        every { settingsRepository.wifiOnlySync } returns wifiOnly
        val scheduler = realScheduler()
        scheduler.enqueueImmediate(manual = true)
        val manual = oneShotWork().single()

        wifiOnly.value = true
        scheduler.applyCurrentSettings()

        val work = oneShotWork().single()
        assertEquals(manual.id, work.id)
        assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
    }

    @Test
    fun `applying settings leaves a running automatic check alone and enqueues none when there is none`() = runTest {
        scheduler.applyCurrentSettings()
        val running = mockk<WorkInfo> {
            every { state } returns WorkInfo.State.RUNNING
            every { tags } returns emptySet()
        }
        every { workManager.getWorkInfosForUniqueWorkFlow(SyncScheduler.UNIQUE_ONE_SHOT_WORK) } returns flowOf(listOf(running))
        scheduler.applyCurrentSettings()

        verify(exactly = 0) { workManager.enqueueUniqueWork(any<String>(), any(), any<OneTimeWorkRequest>()) }
    }

    @Test
    fun `turning background checks off drops a queued automatic check but not one the user asked for`() = runTest {
        val frequency = MutableStateFlow(SyncFrequency.ONE_HOUR)
        every { settingsRepository.syncFrequency } returns frequency
        val scheduler = realScheduler()
        scheduler.enqueueImmediate()

        frequency.value = SyncFrequency.NEVER
        scheduler.applyCurrentSettings()
        assertEquals(WorkInfo.State.CANCELLED, oneShotWork().single().state)

        scheduler.enqueueImmediate(manual = true)
        scheduler.applyCurrentSettings()
        assertEquals(WorkInfo.State.ENQUEUED, oneShotWork().single().state)
    }

    @Test
    fun `an app start does not touch a queued automatic check`() = runTest {
        val scheduler = realScheduler()
        scheduler.enqueueImmediate()
        val queued = oneShotWork().single()

        scheduler.applyCurrentSettings(replaceExisting = false)

        assertEquals(queued.id, oneShotWork().single().id)
    }

    @Test
    fun `the two kinds of one-off check are marked for the worker`() = runTest {
        val request = slot<OneTimeWorkRequest>()
        every { workManager.enqueueUniqueWork(any<String>(), any(), capture(request)) } returns mockk()

        scheduler.enqueueImmediate()
        assertTrue(request.captured.workSpec.input.getBoolean(CourseSyncWorker.INPUT_LAUNCH_CHECK, false))
        assertFalse(request.captured.workSpec.input.getBoolean(CourseSyncWorker.INPUT_MANUAL_CHECK, false))

        scheduler.enqueueImmediate(manual = true)
        assertTrue(request.captured.workSpec.input.getBoolean(CourseSyncWorker.INPUT_MANUAL_CHECK, false))
        assertFalse(request.captured.workSpec.input.getBoolean(CourseSyncWorker.INPUT_LAUNCH_CHECK, false))
    }

    private val context: Application
        get() = ApplicationProvider.getApplicationContext()

    // Constraints are never reported as met here, so enqueued work stays queued.
    private fun realScheduler(): SyncScheduler {
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        return SyncScheduler(settingsRepository, tokenProvider) { WorkManager.getInstance(context) }
    }

    private suspend fun oneShotWork(): List<WorkInfo> =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(SyncScheduler.UNIQUE_ONE_SHOT_WORK).first()

    @Test
    fun `one-off status is running when any work runs`() = runTest {
        assertEquals(SyncRunStatus.RUNNING, statusFor(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING))
    }

    @Test
    fun `one-off status is queued while enqueued or blocked`() = runTest {
        assertEquals(SyncRunStatus.QUEUED, statusFor(WorkInfo.State.ENQUEUED))
        assertEquals(SyncRunStatus.QUEUED, statusFor(WorkInfo.State.BLOCKED))
    }

    @Test
    fun `one-off status is idle without work or once it ended`() = runTest {
        assertEquals(SyncRunStatus.IDLE, statusFor())
        assertEquals(SyncRunStatus.IDLE, statusFor(WorkInfo.State.SUCCEEDED))
        assertEquals(SyncRunStatus.IDLE, statusFor(WorkInfo.State.FAILED))
        assertEquals(SyncRunStatus.IDLE, statusFor(WorkInfo.State.CANCELLED))
    }

    private suspend fun statusFor(vararg states: WorkInfo.State): SyncRunStatus {
        val infos = states.map { state -> mockk<WorkInfo> { every { this@mockk.state } returns state } }
        every { workManager.getWorkInfosForUniqueWorkFlow(SyncScheduler.UNIQUE_ONE_SHOT_WORK) } returns flowOf(infos)
        return scheduler.oneShotStatus().first()
    }

    @Test
    fun `default sync frequency is one hour`() {
        assertEquals(SyncFrequency.ONE_HOUR, SyncFrequency.DEFAULT)
    }
}
