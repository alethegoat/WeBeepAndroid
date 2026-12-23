package it.polimi.webeep.feature.dashboard.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.core.ui.util.refreshProblemOf

/**
 * Everything the dashboard draws. [searchQuery] and [filter] live here (and in the saved
 * state) so they survive process death; [content] already holds the filtered list.
 */
@Immutable
data class DashboardUiState(
    val content: DashboardContent = DashboardContent.Loading,
    /** Blank until the profile is loaded; the screen shows a localized placeholder. */
    val userName: String = "",
    val userAvatar: String = "",
    val searchQuery: String = "",
    val filter: CourseFilter = DEFAULT_COURSE_FILTER,
    /** A refresh the user asked for is running. */
    val isRefreshing: Boolean = false,
    val isOnline: Boolean = true,
    /** The outcome of the last refresh of the list. */
    val refresh: RefreshState = RefreshState.Done,
    /** When the cached list was fetched, in epoch milliseconds. */
    val lastUpdatedAt: Long? = null,
    /** Notifications are off, can be asked for and are worth it; the card still waits for courses to be on screen. */
    val canOfferNotifications: Boolean = false,
    /** The server lets courses be marked as favourites: the cards have a star. */
    val canChangeFavourites: Boolean = false,
    /** How many files of each course are news the user has not seen; only courses with some. */
    val unseenNews: Map<Int, Int> = emptyMap(),
    /** The server tells the deadlines, or some are cached: the bar leads to them. */
    val hasDeadlines: Boolean = false,
    /** The first deadline, if it is close enough to be worth a card. */
    val nextDeadline: NextDeadline? = null
) {
    val filtersActive: Boolean get() = searchQuery.isNotEmpty() || filter != DEFAULT_COURSE_FILTER

    val refreshProblem: RefreshProblem? get() = refreshProblemOf(refresh, isOnline)

    val showNotificationPrompt: Boolean
        get() = canOfferNotifications && content is DashboardContent.Success && content.courses.isNotEmpty()
}

/** What the card about a deadline says; [dueAt] is in epoch milliseconds. */
@Immutable
data class NextDeadline(val name: String, val courseTitle: String, val dueAt: Long)

/** The mutually exclusive stages of the course list. */
@Immutable
sealed interface DashboardContent {
    /** Nothing cached yet and the first load is still running. */
    data object Loading : DashboardContent

    /** [courses] is the unfiltered list (cache availability); [visibleCourses] is what is shown. */
    data class Success(val courses: List<CourseUiModel>, val visibleCourses: List<CourseUiModel>) : DashboardContent

    /** Loading failed, or there is no connection, and there is nothing cached to show; [messageRes] is the text. */
    data class Error(@StringRes val messageRes: Int) : DashboardContent
}
