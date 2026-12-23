package it.polimi.webeep.feature.settings.presentation

import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.feature.settings.domain.model.ThemePreference

/** User intents the settings screen sends to its ViewModel. */
sealed interface SettingsAction {
    data class ThemeChange(val theme: ThemePreference) : SettingsAction
    data class DynamicColorChange(val enabled: Boolean) : SettingsAction
    data class WifiOnlyChange(val enabled: Boolean) : SettingsAction
    data class FrequencyChange(val frequency: SyncFrequency) : SettingsAction
    data class ReminderChange(val reminder: DeadlineReminder) : SettingsAction

    /** Run a sync now, even when background sync is set to never. */
    data object CheckNow : SettingsAction

    /** The screen is visible again: notification access may have changed in the system settings. */
    data object ScreenResumed : SettingsAction

    /** Open the system's notification settings of the app. */
    data object NotificationsClick : SettingsAction

    /** Sign out and wipe local data. */
    data object Logout : SettingsAction
}
