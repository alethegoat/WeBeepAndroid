package it.polimi.webeep.feature.dashboard.presentation

/** User intents the dashboard sends to its ViewModel. */
sealed interface DashboardAction {
    /** Pull-to-refresh, or "retry" on the notice: sync from the network now, keeping what is on screen. */
    data object Refresh : DashboardAction

    /** Reload after an error. */
    data object Retry : DashboardAction
    data object ResetFilters : DashboardAction
    data class SearchQueryChange(val query: String) : DashboardAction
    data class FilterChange(val filter: CourseFilter) : DashboardAction

    /** The screen is visible again: notification access may have changed in the system settings. */
    data object ScreenResumed : DashboardAction

    /** "Turn on" on the notification card. */
    data object EnableNotifications : DashboardAction

    /** "Not now" on the notification card. */
    data object DismissNotificationPrompt : DashboardAction

    /** The star of a course was tapped. */
    data class ToggleFavourite(val courseId: Int) : DashboardAction
}
