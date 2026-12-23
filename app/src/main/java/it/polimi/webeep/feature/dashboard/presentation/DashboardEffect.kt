package it.polimi.webeep.feature.dashboard.presentation

/** One-shot events the dashboard ViewModel asks the UI to perform. */
sealed interface DashboardEffect {
    /** Show the system's notification permission dialog (Android 13+ only). */
    data object RequestNotificationPermission : DashboardEffect
}
