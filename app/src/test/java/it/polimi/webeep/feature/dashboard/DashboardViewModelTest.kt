package it.polimi.webeep.feature.dashboard

import android.app.Application
import android.os.Build
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import it.polimi.webeep.R
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.MissingTokenException
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.feature.dashboard.domain.GetCoursesUseCase
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.dashboard.domain.model.UserProfile
import it.polimi.webeep.feature.dashboard.presentation.CourseFilter
import it.polimi.webeep.feature.dashboard.presentation.DashboardAction
import it.polimi.webeep.feature.dashboard.presentation.DashboardContent
import it.polimi.webeep.feature.dashboard.presentation.DashboardEffect
import it.polimi.webeep.feature.dashboard.presentation.DashboardViewModel
import it.polimi.webeep.feature.dashboard.presentation.NextDeadline
import it.polimi.webeep.feature.deadlines.DAY
import it.polimi.webeep.feature.deadlines.HOUR
import it.polimi.webeep.feature.deadlines.deadline
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeCourseNewsRepository
import it.polimi.webeep.util.fakes.FakeDashboardRepository
import it.polimi.webeep.util.fakes.FakeDeadlinesRepository
import it.polimi.webeep.util.fakes.FakeNotificationAccess
import it.polimi.webeep.util.fakes.FakeSettingsRepository
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [Build.VERSION_CODES.TIRAMISU])
class DashboardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var getCoursesUseCase: GetCoursesUseCase
    private lateinit var fakeDashboardRepository: FakeDashboardRepository
    private lateinit var fakeConnectivity: FakeConnectivityObserver
    private lateinit var viewModel: DashboardViewModel
    private val settings = FakeSettingsRepository()
    private val notificationAccess = FakeNotificationAccess(enabled = false)

    private val sampleCourses = listOf(
        Course(
            id = 1,
            shortname = "CS101",
            fullname = "Intro to CS",
            summary = "Introductory Course",
            courseImage = "image.png",
            progress = 65f,
            isFavourite = false,
            category = "Ingegneria",
            startDate = 1000L,
            endDate = 2000L
        )
    )

    @Before
    fun setup() {
        fakeDashboardRepository = FakeDashboardRepository()
        fakeConnectivity = FakeConnectivityObserver()

        getCoursesUseCase = GetCoursesUseCase(fakeDashboardRepository, fakeConnectivity)

        fakeDashboardRepository.userInfoResult = Resource.Success(UserProfile("Alessio", "avatar.png"))
        fakeDashboardRepository.cachedCoursesFlow.value = sampleCourses
        fakeDashboardRepository.syncResult = Resource.Success(sampleCourses)
    }

    private val news = FakeCourseNewsRepository()
    private val deadlines = FakeDeadlinesRepository()

    private fun initViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()) {
        viewModel = DashboardViewModel(
            getCoursesUseCase,
            fakeDashboardRepository,
            news,
            deadlines,
            fakeConnectivity,
            settings,
            notificationAccess,
            savedStateHandle
        )
    }

    @Test
    fun `init emits Loading then Success with courses`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            val successState = expectMostRecentItem()
            assertTrue(successState.content is DashboardContent.Success)
            val success = successState.content as DashboardContent.Success
            assertEquals(1, success.courses.size)
            assertEquals("Intro to CS", success.courses.first().fullname)
            assertEquals("Alessio", successState.userName)
        }
    }

    @Test
    fun `init emits Loading then Error on network failure`() = runTest {
        // If the cache is empty and the sync fails, emit Error
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Error(DataError.Network, IOException("timeout"))

        initViewModel()

        viewModel.uiState.test {
            // skip initial Loading
            var state = awaitItem()
            if (state.content is DashboardContent.Loading) state = awaitItem()

            // Should be Error now
            assertTrue(state.content is DashboardContent.Error)
            assertEquals(R.string.error_data_network, (state.content as DashboardContent.Error).messageRes)
        }
    }

    @Test
    fun `loadCourses with empty list emits Success with empty courses`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Success(emptyList())

        initViewModel()

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertTrue(state.content is DashboardContent.Success)
            assertEquals(0, (state.content as DashboardContent.Success).courses.size)
        }
    }

    @Test
    fun `refresh sets isRefreshing then loads data`() = runTest {
        initViewModel()

        viewModel.onAction(DashboardAction.Refresh)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertTrue(state.content is DashboardContent.Success)
            val success = state.content as DashboardContent.Success
            assertEquals(false, state.isRefreshing)
            assertEquals(1, success.courses.size)
        }
    }

    @Test
    fun `refresh after error transitions correctly`() = runTest {
        // Initial error
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Error(DataError.Unknown, Exception("Sync fallito"))

        initViewModel()

        // Resolve the error for the refresh
        fakeDashboardRepository.cachedCoursesFlow.value = sampleCourses
        fakeDashboardRepository.syncResult = Resource.Success(sampleCourses)

        viewModel.onAction(DashboardAction.Refresh)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertTrue(state.content is DashboardContent.Success)
            assertEquals(1, (state.content as DashboardContent.Success).courses.size)
        }
    }

    @Test
    fun `courses are correctly mapped to UI models`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertTrue(state.content is DashboardContent.Success)
            val uiModel = (state.content as DashboardContent.Success).courses.first()
            assertEquals(1, uiModel.id)
            assertEquals("CS101", uiModel.shortname)
            assertEquals("Intro to CS", uiModel.fullname)
            assertEquals("image.png", uiModel.courseImage)
            assertEquals(0.65f, uiModel.progress)
            assertEquals(false, uiModel.isFavourite)
            assertEquals("Ingegneria", uiModel.category)
        }
    }

    @Test
    fun `course progress is converted from a percentage to a clamped fraction`() = runTest {
        val percentages = listOf(0f, 1f, 65f, 100f, 130f, Float.NaN, null)
        fakeDashboardRepository.cachedCoursesFlow.value =
            percentages.mapIndexed { index, percentage -> sampleCourses.single().copy(id = index, progress = percentage) }
        fakeDashboardRepository.syncResult = Resource.Success(fakeDashboardRepository.cachedCoursesFlow.value)

        initViewModel()

        val content = viewModel.uiState.value.content as DashboardContent.Success
        assertEquals(listOf(0f, 0.01f, 0.65f, 1f, 1f, null, null), content.courses.map { it.progress })
    }

    @Test
    fun `refresh failure with existing data keeps data and resets refresh flag`() = runTest {
        initViewModel()

        fakeDashboardRepository.syncResult = Resource.Error(DataError.Unknown, Exception("Sync fallito"))
        viewModel.onAction(DashboardAction.Refresh)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertTrue(state.content is DashboardContent.Success)
            val success = state.content as DashboardContent.Success
            assertEquals(false, state.isRefreshing)
            assertEquals(1, success.courses.size)
        }
    }

    @Test
    fun `missing token error maps to session expired message`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult =
            Resource.Error(DataError.Unauthorized, MissingTokenException())

        initViewModel()

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertTrue(state.content is DashboardContent.Error)
            assertEquals(R.string.error_session_expired, (state.content as DashboardContent.Error).messageRes)
        }
    }

    @Test
    fun `userName stays blank when profile cannot be loaded`() = runTest {
        fakeDashboardRepository.userInfoResult = Resource.Error(DataError.Network, IOException("offline"))

        initViewModel()

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertTrue(state.content is DashboardContent.Success)
            assertEquals("", state.userName)
        }
    }

    @Test
    fun `refresh while offline with empty cache shows network error without syncing`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Error(DataError.Network, IOException("offline"))
        initViewModel()

        fakeConnectivity.online.value = false
        fakeDashboardRepository.syncCount = 0
        viewModel.onAction(DashboardAction.Refresh)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertTrue(state.content is DashboardContent.Error)
            assertEquals(R.string.error_data_network, (state.content as DashboardContent.Error).messageRes)
        }
        assertEquals(0, fakeDashboardRepository.syncCount)
    }

    @Test
    fun `search query updates uiState and filters visible courses`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = sampleCourses + sampleCourses.first().copy(
            id = 2,
            shortname = "MA202",
            fullname = "Linear Algebra"
        )
        initViewModel()
        // The default ACTIVE filter keeps both (the end dates are in the past, so widen it)
        viewModel.onAction(DashboardAction.FilterChange(CourseFilter.ALL))

        viewModel.onAction(DashboardAction.SearchQueryChange("algebra"))

        assertEquals("algebra", viewModel.searchQuery)
        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertEquals("algebra", state.searchQuery)
            val content = state.content as DashboardContent.Success
            assertEquals(2, content.courses.size)
            assertEquals(listOf(2), content.visibleCourses.map { it.id })
        }
    }

    @Test
    fun `filter change updates uiState and filters visible courses`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            val initial = expectMostRecentItem()
            assertEquals(CourseFilter.ACTIVE, initial.filter)
            // endDate 2000 is long past, so ACTIVE hides the course
            assertEquals(0, (initial.content as DashboardContent.Success).visibleCourses.size)

            viewModel.onAction(DashboardAction.FilterChange(CourseFilter.PAST))

            val past = expectMostRecentItem()
            assertEquals(CourseFilter.PAST, past.filter)
            assertEquals(1, (past.content as DashboardContent.Success).visibleCourses.size)
        }
    }

    @Test
    fun `reset filters restores the defaults`() = runTest {
        initViewModel()
        viewModel.onAction(DashboardAction.SearchQueryChange("zzz"))
        viewModel.onAction(DashboardAction.FilterChange(CourseFilter.PAST))

        viewModel.onAction(DashboardAction.ResetFilters)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertEquals("", state.searchQuery)
            assertEquals(CourseFilter.ACTIVE, state.filter)
            assertEquals(false, state.filtersActive)
        }
    }

    @Test
    fun `search and filter are written to and restored from SavedStateHandle`() = runTest {
        val handle = SavedStateHandle()
        initViewModel(handle)
        viewModel.onAction(DashboardAction.SearchQueryChange("intro"))
        viewModel.onAction(DashboardAction.FilterChange(CourseFilter.PAST))

        // A new ViewModel with the same handle simulates process-death restoration.
        initViewModel(handle)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertEquals("intro", state.searchQuery)
            assertEquals(CourseFilter.PAST, state.filter)
            assertEquals(1, (state.content as DashboardContent.Success).visibleCourses.size)
        }
    }

    @Test
    fun `isOnline follows connectivity in uiState`() = runTest {
        initViewModel()

        viewModel.uiState.test {
            assertTrue(expectMostRecentItem().isOnline)

            fakeConnectivity.online.value = false

            assertEquals(false, expectMostRecentItem().isOnline)
        }
    }

    @Test
    fun `notifications are offered when off, courses are shown and it was not answered`() = runTest {
        initViewModel()

        assertTrue(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S_V2])
    fun `notifications are not offered before Android 13`() = runTest {
        initViewModel()

        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    fun `notifications are not offered when already on`() = runTest {
        notificationAccess.enabled = true

        initViewModel()

        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    fun `notifications are not offered without courses`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Success(emptyList())

        initViewModel()

        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    fun `notifications are not offered while the courses cannot be loaded`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Error(DataError.Network)

        initViewModel()

        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    fun `notifications are not offered when background checks are off`() = runTest {
        settings.syncFrequency.value = SyncFrequency.NEVER

        initViewModel()

        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    fun `notifications are not offered again once answered`() = runTest {
        settings.notificationPromptAnswered.value = true

        initViewModel()

        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    fun `turning notifications on asks for the permission and does not offer again`() = runTest {
        initViewModel()

        viewModel.effects.test {
            viewModel.onAction(DashboardAction.EnableNotifications)

            assertEquals(DashboardEffect.RequestNotificationPermission, awaitItem())
        }
        assertTrue(settings.notificationPromptAnswered.value)
        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    fun `not now does not offer again and asks nothing`() = runTest {
        initViewModel()

        viewModel.effects.test {
            viewModel.onAction(DashboardAction.DismissNotificationPrompt)

            expectNoEvents()
        }
        assertTrue(settings.notificationPromptAnswered.value)
        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    @Test
    fun `the offer goes away when notifications were turned on elsewhere`() = runTest {
        initViewModel()
        notificationAccess.enabled = true

        viewModel.onAction(DashboardAction.ScreenResumed)

        assertFalse(viewModel.uiState.value.showNotificationPrompt)
    }

    private fun content() = viewModel.uiState.value.content

    private fun courses() = (content() as DashboardContent.Success).courses

    private fun errorMessage() = (content() as DashboardContent.Error).messageRes

    private val failures = listOf(
        DataError.Network to R.string.error_data_network,
        DataError.Server("x") to R.string.error_data_server,
        DataError.Unauthorized to R.string.error_session_expired
    )

    @Test
    fun `cached courses are shown while the refresh runs and after it succeeds`() = runTest {
        val gate = CompletableDeferred<Unit>()
        fakeDashboardRepository.syncGate = gate
        initViewModel()

        assertEquals(1, courses().size)
        assertEquals(RefreshState.Running, viewModel.uiState.value.refresh)
        assertNull(viewModel.uiState.value.refreshProblem)

        gate.complete(Unit)

        assertEquals(1, courses().size)
        assertEquals(RefreshState.Done, viewModel.uiState.value.refresh)
        assertNull(viewModel.uiState.value.refreshProblem)
    }

    @Test
    fun `a failed refresh says why next to the cached courses, except for an expired session`() = runTest {
        failures.forEach { (error, message) ->
            fakeDashboardRepository.syncResult = Resource.Error(error)

            initViewModel()

            assertEquals(1, courses().size)
            val expected = RefreshProblem.Failed(message).takeIf { error != DataError.Unauthorized }
            assertEquals(expected, viewModel.uiState.value.refreshProblem)
        }
    }

    @Test
    fun `offline the cached courses are shown with the offline notice`() = runTest {
        fakeConnectivity.online.value = false

        initViewModel()

        assertEquals(1, courses().size)
        assertEquals(RefreshProblem.Offline, viewModel.uiState.value.refreshProblem)
        assertFalse(fakeDashboardRepository.syncCalled)
    }

    @Test
    fun `without courses the refresh decides between loading, empty and error`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Success(emptyList())
        val gate = CompletableDeferred<Unit>()
        fakeDashboardRepository.syncGate = gate
        initViewModel()
        assertEquals(DashboardContent.Loading, content())

        gate.complete(Unit)
        assertEquals(emptyList<Any>(), courses())

        fakeDashboardRepository.syncGate = null
        failures.forEach { (error, message) ->
            fakeDashboardRepository.syncResult = Resource.Error(error)
            initViewModel()
            assertEquals(message, errorMessage())
        }

        fakeConnectivity.online.value = false
        initViewModel()
        assertEquals(R.string.error_data_network, errorMessage())
    }

    @Test
    fun `pulling keeps the courses on screen and the indicator ends on every outcome`() = runTest {
        initViewModel()

        (listOf(Resource.Success(sampleCourses)) + failures.map { Resource.Error(it.first) }).forEach { outcome ->
            val gate = CompletableDeferred<Unit>()
            fakeDashboardRepository.syncGate = gate
            fakeDashboardRepository.syncResult = outcome

            viewModel.onAction(DashboardAction.Refresh)
            assertTrue(viewModel.uiState.value.isRefreshing)
            assertEquals(1, courses().size)

            gate.complete(Unit)
            assertFalse(viewModel.uiState.value.isRefreshing)
            assertEquals(1, courses().size)
        }

        fakeConnectivity.online.value = false
        viewModel.onAction(DashboardAction.Refresh)
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `an empty list stays on screen while it is refreshed`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Success(emptyList())
        initViewModel()
        fakeDashboardRepository.syncGate = CompletableDeferred()

        viewModel.onAction(DashboardAction.Refresh)

        assertEquals(emptyList<Any>(), courses())
        assertTrue(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `a refresh during a refresh cancels the one in flight`() = runTest {
        val gate = CompletableDeferred<Unit>()
        fakeDashboardRepository.syncGate = gate
        initViewModel()

        viewModel.onAction(DashboardAction.Refresh)

        assertEquals(1, fakeDashboardRepository.cancelledSyncs)
        assertEquals(2, fakeDashboardRepository.syncCount)
        assertTrue(viewModel.uiState.value.isRefreshing)

        gate.complete(Unit)
        assertFalse(viewModel.uiState.value.isRefreshing)
        assertEquals(RefreshState.Done, viewModel.uiState.value.refresh)
    }

    private fun reconnect() {
        fakeConnectivity.online.value = false
        fakeConnectivity.online.value = true
    }

    @Test
    fun `back online what was skipped offline is refreshed once`() = runTest {
        fakeConnectivity.online.value = false
        initViewModel()

        fakeConnectivity.online.value = true

        assertEquals(1, fakeDashboardRepository.syncCount)
        assertEquals(RefreshState.Done, viewModel.uiState.value.refresh)
        assertNull(viewModel.uiState.value.refreshProblem)
        assertFalse(viewModel.uiState.value.isRefreshing)

        reconnect()
        assertEquals(1, fakeDashboardRepository.syncCount)
    }

    @Test
    fun `back online a refresh that failed for the network is tried again`() = runTest {
        fakeDashboardRepository.cachedCoursesFlow.value = emptyList()
        fakeDashboardRepository.syncResult = Resource.Error(DataError.Network)
        fakeDashboardRepository.userInfoResult = Resource.Error(DataError.Network)
        initViewModel()
        fakeDashboardRepository.cachedCoursesFlow.value = sampleCourses
        fakeDashboardRepository.syncResult = Resource.Success(sampleCourses)
        fakeDashboardRepository.userInfoResult = Resource.Success(UserProfile("Alessio", "avatar.png"))

        reconnect()

        assertEquals(2, fakeDashboardRepository.syncCount)
        assertEquals(1, courses().size)
        assertEquals("Alessio", viewModel.uiState.value.userName)
    }

    @Test
    fun `back online nothing happens after other outcomes`() = runTest {
        val outcomes = listOf(
            Resource.Success(sampleCourses),
            Resource.Error(DataError.Server("x")),
            Resource.Error(DataError.Unauthorized)
        )
        outcomes.forEach { outcome ->
            fakeDashboardRepository.syncResult = outcome
            fakeDashboardRepository.syncCount = 0
            initViewModel()

            reconnect()

            assertEquals(outcome.toString(), 1, fakeDashboardRepository.syncCount)
        }
    }

    @Test
    fun `the time of the last update follows the repository`() = runTest {
        initViewModel()
        assertNull(viewModel.uiState.value.lastUpdatedAt)

        fakeDashboardRepository.lastSyncFlow.value = 42L

        assertEquals(42L, viewModel.uiState.value.lastUpdatedAt)
    }

    private fun TestScope.toggle(times: Int = 1) = repeat(times) {
        viewModel.onAction(DashboardAction.ToggleFavourite(1))
        runCurrent()
    }

    @Test
    fun `the star can be changed only where the server allows it`() = runTest {
        fakeDashboardRepository.favouritesSupported = false
        initViewModel()

        toggle()

        assertFalse(viewModel.uiState.value.canChangeFavourites)
        assertTrue(fakeDashboardRepository.favouriteCalls.isEmpty())
    }

    @Test
    fun `tapping the star asks for the other value`() = runTest {
        initViewModel()
        assertTrue(viewModel.uiState.value.canChangeFavourites)

        toggle()

        assertEquals(listOf(1 to true), fakeDashboardRepository.favouriteCalls)
    }

    @Test
    fun `a second tap before the list shows the first asks for the value back`() = runTest {
        fakeDashboardRepository.holdFavourites = true
        initViewModel()

        toggle(times = 3)

        assertEquals(listOf(1 to true, 1 to false, 1 to true), fakeDashboardRepository.favouriteCalls)
    }

    @Test
    fun `only the outcome of the last tap is said`() = runTest {
        fakeDashboardRepository.holdFavourites = true
        initViewModel()
        toggle(times = 2)

        viewModel.effects.test {
            fakeDashboardRepository.favouriteAnswers[0].complete(Resource.Error(DataError.Network, IOException()))
            runCurrent()
            expectNoEvents()

            fakeDashboardRepository.favouriteAnswers[1].complete(Resource.Error(DataError.Network, IOException()))
            assertEquals(DashboardEffect.ShowError(R.string.error_data_network), awaitItem())
        }
    }

    @Test
    fun `after an answer the next tap starts from the list again`() = runTest {
        fakeDashboardRepository.holdFavourites = true
        initViewModel()
        toggle()
        // Refused: the list still says it is not a favourite.
        fakeDashboardRepository.favouriteAnswers[0].complete(Resource.Error(DataError.Network, IOException()))
        runCurrent()

        toggle()

        assertEquals(listOf(1 to true, 1 to true), fakeDashboardRepository.favouriteCalls)
    }

    private class FakeConnectivityObserver : ConnectivityObserver {
        val online = MutableStateFlow(true)
        override val isOnline: Flow<Boolean> = online
    }

    @Test
    fun `the unseen news of each course are part of the state`() = runTest {
        initViewModel()
        assertEquals(emptyMap<Int, Int>(), viewModel.uiState.value.unseenNews)

        news.unseenCounts.value = mapOf(1 to 3)

        assertEquals(mapOf(1 to 3), viewModel.uiState.value.unseenNews)
    }

    @Test
    fun `the card is for the first deadline of the next two days`() = runTest {
        val now = System.currentTimeMillis()
        deadlines.cached.value = listOf(deadline(1, now - HOUR), deadline(2, now + HOUR), deadline(3, now + 2 * HOUR))
        initViewModel()

        assertEquals(NextDeadline("Homework 2", "Analisi", now + HOUR), viewModel.uiState.value.nextDeadline)

        deadlines.cached.value = listOf(deadline(4, now + 3 * DAY))
        assertNull(viewModel.uiState.value.nextDeadline)
    }

    @Test
    fun `a deadline that passed while the app was away loses its card`() = runTest {
        val dueAt = System.currentTimeMillis() + 150
        deadlines.cached.value = listOf(deadline(1, dueAt))
        initViewModel()
        assertEquals(dueAt, viewModel.uiState.value.nextDeadline?.dueAt)

        while (System.currentTimeMillis() < dueAt) Thread.sleep(10)
        viewModel.onAction(DashboardAction.ScreenResumed)

        assertNull(viewModel.uiState.value.nextDeadline)
    }

    @Test
    fun `the deadlines have their button when the server tells them or some are cached`() = runTest {
        deadlines.supported = false
        initViewModel()
        assertFalse(viewModel.uiState.value.hasDeadlines)

        deadlines.cached.value = listOf(deadline(1, System.currentTimeMillis() + 30 * DAY))
        assertTrue(viewModel.uiState.value.hasDeadlines)

        deadlines.cached.value = emptyList()
        deadlines.supported = true
        initViewModel()
        assertTrue(viewModel.uiState.value.hasDeadlines)
    }
}
