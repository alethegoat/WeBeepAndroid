package it.polimi.webeep.feature.settings

import app.cash.turbine.test
import it.polimi.webeep.feature.deadlines.deadline
import it.polimi.webeep.feature.download.domain.model.StoredFile
import it.polimi.webeep.feature.settings.domain.DeadlineReminderChoice
import it.polimi.webeep.feature.settings.domain.UpdateSyncFrequencyUseCase
import it.polimi.webeep.feature.settings.domain.UpdateWifiOnlySyncUseCase
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.feature.settings.domain.model.ThemePreference
import it.polimi.webeep.feature.settings.presentation.SettingsAction
import it.polimi.webeep.feature.settings.presentation.SettingsEffect
import it.polimi.webeep.feature.settings.presentation.SettingsUiState
import it.polimi.webeep.feature.settings.presentation.SettingsViewModel
import it.polimi.webeep.feature.settings.presentation.StorageSummary
import it.polimi.webeep.feature.sync.domain.SyncRunStatus
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeAuthRepository
import it.polimi.webeep.util.fakes.FakeDeadlineReminders
import it.polimi.webeep.util.fakes.FakeDeadlinesRepository
import it.polimi.webeep.util.fakes.FakeDownloadRepository
import it.polimi.webeep.util.fakes.FakeNotificationAccess
import it.polimi.webeep.util.fakes.FakeSettingsRepository
import it.polimi.webeep.util.fakes.FakeSyncScheduling
import it.polimi.webeep.util.fakes.FakeSyncStateRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val auth = FakeAuthRepository()
    private val scheduling = FakeSyncScheduling(settings.events)
    private val syncState = FakeSyncStateRepository()
    private val reminders = FakeDeadlineReminders(settings.events)
    private val deadlines = FakeDeadlinesRepository().apply { supported = false }
    private val downloads = FakeDownloadRepository()
    private val notificationAccess = FakeNotificationAccess()

    private fun viewModel() = SettingsViewModel(
        settingsRepository = settings,
        authRepository = auth,
        updateWifiOnlySync = UpdateWifiOnlySyncUseCase(settings, scheduling),
        updateSyncFrequency = UpdateSyncFrequencyUseCase(settings, scheduling),
        deadlineReminder = DeadlineReminderChoice(settings, deadlines, reminders),
        syncStateRepository = syncState,
        syncScheduling = scheduling,
        downloadRepository = downloads,
        notificationAccess = notificationAccess
    )

    @Test
    fun `ui state starts with the defaults`() = runTest {
        viewModel().uiState.test {
            assertEquals(SettingsUiState(storage = StorageSummary(fileCount = 0, totalBytes = 0L)), awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ui state follows the repository flows`() = runTest {
        settings.themePreference.value = ThemePreference.DARK
        settings.dynamicColorPreference.value = true
        settings.wifiOnlySync.value = true
        settings.syncFrequency.value = SyncFrequency.DAILY

        viewModel().uiState.test {
            assertEquals(
                SettingsUiState(
                    themePreference = ThemePreference.DARK,
                    dynamicColorPreference = true,
                    wifiOnlySync = true,
                    syncFrequency = SyncFrequency.DAILY,
                    storage = StorageSummary(fileCount = 0, totalBytes = 0L)
                ),
                expectMostRecentItem()
            )
        }
    }

    @Test
    fun `changing theme and dynamic color persists them without rescheduling`() = runTest {
        val vm = viewModel()

        vm.onAction(SettingsAction.ThemeChange(ThemePreference.LIGHT))
        vm.onAction(SettingsAction.DynamicColorChange(true))

        assertEquals(ThemePreference.LIGHT, settings.themePreference.value)
        assertTrue(settings.dynamicColorPreference.value)
        assertEquals(0, scheduling.applyCount)
    }

    @Test
    fun `changing the frequency persists it then reschedules`() = runTest {
        viewModel().onAction(SettingsAction.FrequencyChange(SyncFrequency.NEVER))

        assertEquals(SyncFrequency.NEVER, settings.syncFrequency.value)
        assertEquals(listOf("frequency=NEVER", "apply"), settings.events)
    }

    @Test
    fun `changing wifi only persists it then reschedules`() = runTest {
        viewModel().onAction(SettingsAction.WifiOnlyChange(true))

        assertEquals(listOf("wifiOnly=true", "apply"), settings.events)
    }

    @Test
    fun `ui state exposes the last check time`() = runTest {
        syncState.lastCheckAt.value = 10L

        viewModel().uiState.test {
            assertEquals(10L, expectMostRecentItem().lastCheckAt)
        }
    }

    @Test
    fun `check now enqueues a manual sync`() = runTest {
        viewModel().onAction(SettingsAction.CheckNow)

        assertEquals(listOf(true), scheduling.immediateRequests)
    }

    @Test
    fun `check status follows the one-off work even when no course is fetched`() = runTest {
        syncState.lastCheckAt.value = 10L
        val vm = viewModel()

        vm.uiState.test {
            assertEquals(SyncRunStatus.IDLE, expectMostRecentItem().checkStatus)
            scheduling.oneShotStatus.value = SyncRunStatus.QUEUED
            assertEquals(SyncRunStatus.QUEUED, awaitItem().checkStatus)
            scheduling.oneShotStatus.value = SyncRunStatus.RUNNING
            assertEquals(SyncRunStatus.RUNNING, awaitItem().checkStatus)
            scheduling.oneShotStatus.value = SyncRunStatus.IDLE
            val done = awaitItem()
            assertEquals(SyncRunStatus.IDLE, done.checkStatus)
            assertEquals(10L, done.lastCheckAt)
        }
    }

    @Test
    fun `logout clears the session then emits LoggedOut`() = runTest {
        auth.isLoggedInValue = true
        val vm = viewModel()

        vm.effects.test {
            vm.onAction(SettingsAction.Logout)

            assertEquals(SettingsEffect.LoggedOut, awaitItem())
            assertFalse(auth.isLoggedInValue)
        }
    }

    @Test
    fun `ui state counts the downloaded files`() = runTest {
        downloads.storedFiles.value = listOf(StoredFile("a", 10L, 1, "C"), StoredFile("b", 5L, null, null))

        viewModel().uiState.test {
            assertEquals(StorageSummary(fileCount = 2, totalBytes = 15L), expectMostRecentItem().storage)
        }
    }

    @Test
    fun `ui state says when notifications are off`() = runTest {
        notificationAccess.enabled = false

        viewModel().uiState.test {
            assertFalse(expectMostRecentItem().notificationsEnabled)
        }
    }

    @Test
    fun `notification access is read again when the screen resumes`() = runTest {
        val vm = viewModel()

        vm.uiState.test {
            assertTrue(expectMostRecentItem().notificationsEnabled)

            notificationAccess.enabled = false
            vm.onAction(SettingsAction.ScreenResumed)

            assertFalse(awaitItem().notificationsEnabled)
        }
    }

    @Test
    fun `tapping notifications opens the system settings`() = runTest {
        val vm = viewModel()

        vm.effects.test {
            vm.onAction(SettingsAction.NotificationsClick)

            assertEquals(SettingsEffect.OpenNotificationSettings, awaitItem())
        }
    }

    @Test
    fun `the reminder is offered when the server tells the deadlines or some are cached`() = runTest {
        viewModel().uiState.test { assertNull(expectMostRecentItem().deadlineReminder) }

        deadlines.cached.value = listOf(deadline(1, 10L))
        viewModel().uiState.test { assertEquals(DeadlineReminder.DEFAULT, expectMostRecentItem().deadlineReminder) }

        deadlines.cached.value = emptyList()
        deadlines.supported = true
        viewModel().uiState.test { assertEquals(DeadlineReminder.DEFAULT, expectMostRecentItem().deadlineReminder) }
    }

    @Test
    fun `changing the reminder persists it then plans again`() = runTest {
        viewModel().onAction(SettingsAction.ReminderChange(DeadlineReminder.THREE_HOURS))

        assertEquals(DeadlineReminder.THREE_HOURS, settings.deadlineReminder.value)
        assertEquals(listOf("reminder=THREE_HOURS", "plan"), settings.events)
    }
}
