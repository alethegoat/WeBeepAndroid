package it.polimi.webeep.feature.dashboard.presentation

import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.core.common.CachedList
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.onSuccess
import it.polimi.webeep.core.common.waitsForNetwork
import it.polimi.webeep.core.ui.util.toMessageRes
import it.polimi.webeep.feature.dashboard.domain.DashboardRepository
import it.polimi.webeep.feature.dashboard.domain.GetCoursesUseCase
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.deadlines.domain.DeadlinesRepository
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import it.polimi.webeep.feature.news.domain.CourseNewsRepository
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.feature.sync.domain.NotificationAccess
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SEARCH_QUERY_KEY = "dashboard_search_query"
private const val FILTER_KEY = "dashboard_filter"
private val DEADLINE_CARD_MILLIS = TimeUnit.HOURS.toMillis(48)

/**
 * Loads courses (cache first), applies search and filter and keeps both in the saved state; the filtered list is part
 * of [DashboardUiState]. A load that lacked the network is repeated when the connection returns. It also offers, once,
 * to turn notifications on. Favourites are written through the repository, whose cache is what the list shows.
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val getCoursesUseCase: GetCoursesUseCase,
    private val dashboardRepository: DashboardRepository,
    newsRepository: CourseNewsRepository,
    private val deadlinesRepository: DeadlinesRepository,
    connectivityObserver: ConnectivityObserver,
    private val settingsRepository: SettingsRepository,
    private val notificationAccess: NotificationAccess,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private var coursesJob: Job? = null

    /**
     * The text field's value. Compose state, not part of the flow round-trip, so typing stays
     * synchronous (no dropped characters or cursor jumps); [uiState] mirrors it for filtering.
     */
    var searchQuery by mutableStateOf(savedStateHandle[SEARCH_QUERY_KEY] ?: "")
        private set

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            searchQuery = searchQuery,
            filter = savedStateHandle.get<String>(FILTER_KEY)
                ?.let { name -> CourseFilter.entries.firstOrNull { it.name == name } }
                ?: DEFAULT_COURSE_FILTER
        )
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _effects = Channel<DashboardEffect>(Channel.BUFFERED)
    val effects: Flow<DashboardEffect> = _effects.receiveAsFlow()

    private val notificationsEnabled = MutableStateFlow(notificationAccess.isEnabled())

    /** When the screen was last shown: a deadline that has passed since then must not keep its card. */
    private val resumedAt = MutableStateFlow(System.currentTimeMillis())

    /** Not a data class: two taps that ask for the same value are still two requests. */
    private class FavouriteRequest(val favourite: Boolean)

    /** The latest favourite asked for, per course, until its call ends. */
    private val favouriteRequests = mutableMapOf<Int, FavouriteRequest>()

    init {
        viewModelScope.launch {
            connectivityObserver.isOnline.collect(::onConnectivity)
        }
        viewModelScope.launch {
            dashboardRepository.getLastSync().collect { syncedAt -> _uiState.update { it.copy(lastUpdatedAt = syncedAt) } }
        }
        viewModelScope.launch {
            newsRepository.observeUnseenCounts().collect { counts -> _uiState.update { it.copy(unseenNews = counts) } }
        }
        viewModelScope.launch {
            loadUserInfo()
            // After the profile: its answer also says what the server can do.
            checkServerSupport()
        }
        viewModelScope.launch {
            observeNotificationOffer()
        }
        viewModelScope.launch {
            observeDeadlines()
        }
        loadCourses()
    }

    fun onAction(action: DashboardAction) {
        when (action) {
            DashboardAction.Refresh -> loadCourses(isUserRefresh = true)
            DashboardAction.Retry -> loadCourses()
            DashboardAction.ResetFilters -> applyFilters(query = "", filter = DEFAULT_COURSE_FILTER)
            is DashboardAction.SearchQueryChange -> applyFilters(query = action.query, filter = _uiState.value.filter)
            is DashboardAction.FilterChange -> applyFilters(query = searchQuery, filter = action.filter)
            DashboardAction.ScreenResumed -> {
                notificationsEnabled.value = notificationAccess.isEnabled()
                resumedAt.value = System.currentTimeMillis()
            }
            DashboardAction.EnableNotifications -> answerNotificationPrompt(askPermission = true)
            DashboardAction.DismissNotificationPrompt -> answerNotificationPrompt(askPermission = false)
            is DashboardAction.ToggleFavourite -> toggleFavourite(action.courseId)
        }
    }

    private suspend fun observeNotificationOffer() {
        combine(
            notificationsEnabled,
            settingsRepository.syncFrequency,
            settingsRepository.notificationPromptAnswered
        ) { enabled, frequency, answered ->
            // Before Android 13 there is no permission to ask for.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !enabled && frequency != SyncFrequency.NEVER && !answered
        }.collect { offer -> _uiState.update { it.copy(canOfferNotifications = offer) } }
    }

    private fun answerNotificationPrompt(askPermission: Boolean) {
        if (askPermission) _effects.trySend(DashboardEffect.RequestNotificationPermission)
        viewModelScope.launch { settingsRepository.setNotificationPromptAnswered() }
    }

    private suspend fun observeDeadlines() {
        combine(deadlinesRepository.observeDeadlines(), resumedAt) { deadlines, now ->
            deadlines.isNotEmpty() to deadlines.firstOrNull { it.dueAt > now && it.dueAt <= now + DEADLINE_CARD_MILLIS }
        }.collect { (any, next) ->
            _uiState.update { it.copy(hasDeadlines = it.hasDeadlines || any, nextDeadline = next?.toCard()) }
        }
    }

    private suspend fun checkServerSupport() {
        if (!_uiState.value.canChangeFavourites) {
            val supported = dashboardRepository.canSetFavourite()
            _uiState.update { it.copy(canChangeFavourites = it.canChangeFavourites || supported) }
        }
        if (!_uiState.value.hasDeadlines) {
            val supported = deadlinesRepository.isSupported()
            _uiState.update { it.copy(hasDeadlines = it.hasDeadlines || supported) }
        }
    }

    private fun toggleFavourite(courseId: Int) {
        val state = _uiState.value
        val course = (state.content as? DashboardContent.Success)?.courses?.firstOrNull { it.id == courseId } ?: return
        if (!state.canChangeFavourites) return
        // The card may not show the last tap yet: the next one starts from what was asked, not from what is drawn.
        val request = FavouriteRequest(favourite = !(favouriteRequests[courseId]?.favourite ?: course.isFavourite))
        favouriteRequests[courseId] = request
        viewModelScope.launch {
            val result = dashboardRepository.setFavourite(courseId, request.favourite)
            // A newer tap replaced this one: only the last outcome matters.
            if (favouriteRequests[courseId] !== request) return@launch
            favouriteRequests.remove(courseId)
            if (result is Resource.Error) _effects.send(DashboardEffect.ShowError(result.error.toMessageRes()))
        }
    }

    private fun applyFilters(query: String, filter: CourseFilter) {
        searchQuery = query
        savedStateHandle[SEARCH_QUERY_KEY] = query
        savedStateHandle[FILTER_KEY] = filter.name
        _uiState.update { state ->
            val withFilters = state.copy(searchQuery = query, filter = filter)
            val content = state.content
            if (content is DashboardContent.Success) {
                withFilters.copy(content = content.copy(visibleCourses = withFilters.visible(content.courses)))
            } else {
                withFilters
            }
        }
    }

    private suspend fun loadUserInfo() {
        // A failure is deliberately silent: the header keeps its placeholder name and avatar,
        // and the courses load (and report their own errors) independently.
        dashboardRepository.getUserInfo().onSuccess { profile ->
            _uiState.update { it.copy(userName = profile.fullName, userAvatar = profile.avatarUrl.orEmpty()) }
        }
    }

    private fun onConnectivity(online: Boolean) {
        val state = _uiState.value
        _uiState.update { it.copy(isOnline = online) }
        val reconnected = online && !state.isOnline
        if (reconnected && state.refresh.waitsForNetwork) {
            loadCourses()
            if (state.userName.isBlank()) viewModelScope.launch { loadUserInfo() }
        }
    }

    /** The only way to load: it replaces a load in flight and leaves the courses on screen while it runs. */
    private fun loadCourses(isUserRefresh: Boolean = false) {
        coursesJob?.cancel()
        _uiState.update {
            it.copy(
                content = it.content as? DashboardContent.Success ?: DashboardContent.Loading,
                refresh = RefreshState.Running,
                isRefreshing = isUserRefresh
            )
        }
        coursesJob = viewModelScope.launch {
            getCoursesUseCase().collect(::showCourses)
        }
    }

    private fun showCourses(result: CachedList<Course>) {
        val models = result.items.map { it.toUiModel() }
        val refresh = result.refresh
        // The server could be reached: what it can do may have been unknown until now.
        val justRefreshed = refresh == RefreshState.Done && _uiState.value.refresh != RefreshState.Done
        if (justRefreshed) viewModelScope.launch { checkServerSupport() }
        _uiState.update {
            it.copy(
                content = it.contentFor(models, refresh),
                refresh = refresh,
                isRefreshing = it.isRefreshing && refresh == RefreshState.Running
            )
        }
    }

    /** Courses are shown whatever the refresh says; without any, the refresh says why. */
    private fun DashboardUiState.contentFor(courses: List<CourseUiModel>, refresh: RefreshState): DashboardContent {
        val success = DashboardContent.Success(courses = courses, visibleCourses = visible(courses))
        if (courses.isNotEmpty()) return success
        return when (refresh) {
            RefreshState.Done -> success
            // An empty list already on screen stays there while it is being refreshed.
            RefreshState.Running -> if (content is DashboardContent.Success) success else DashboardContent.Loading
            RefreshState.Offline -> DashboardContent.Error(DataError.Network.toMessageRes())
            is RefreshState.Failed -> DashboardContent.Error(refresh.error.toMessageRes())
        }
    }

    private fun DashboardUiState.visible(courses: List<CourseUiModel>) = filterCourses(
        courses = courses,
        query = searchQuery,
        filter = filter,
        nowEpochSeconds = System.currentTimeMillis() / 1000
    )

    private fun Deadline.toCard() = NextDeadline(name = name, courseTitle = CourseTitleParser.parse(courseName).name, dueAt = dueAt)

    private fun Course.toUiModel() = CourseUiModel(
        id = id,
        shortname = shortname,
        fullname = fullname,
        courseImage = courseImage,
        // Moodle and the domain count 0..100, the progress bar wants a fraction.
        progress = progress?.takeUnless { it.isNaN() }?.let { (it / 100f).coerceIn(0f, 1f) },
        isFavourite = isFavourite,
        category = category,
        endDate = endDate
    )
}
