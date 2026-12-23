package it.polimi.webeep.feature.dashboard.presentation

import androidx.annotation.StringRes

/** One-shot events the dashboard ViewModel asks the UI to perform. */
sealed interface DashboardEffect {
    /** Show the system's notification permission dialog (Android 13+ only). */
    data object RequestNotificationPermission : DashboardEffect

    /** Say that something the user asked for failed. */
    data class ShowError(@StringRes val messageRes: Int) : DashboardEffect
}
