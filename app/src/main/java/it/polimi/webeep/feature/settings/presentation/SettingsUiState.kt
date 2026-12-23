package it.polimi.webeep.feature.settings.presentation

import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.feature.settings.domain.model.ThemePreference
import it.polimi.webeep.feature.sync.domain.SyncRunStatus

/** How much the downloads take up on the device. */
data class StorageSummary(val fileCount: Int, val totalBytes: Long)

/**
 * Everything the settings screen renders. [lastCheckAt] is when the background sync last looked
 * for new files (epoch millis); [checkStatus] mirrors the real state of the one-off sync started by "check now".
 * [storage] is null until the downloads have been counted. [notificationsEnabled] is what the system allows, not a setting of the app.
 * [deadlineReminder] is null, and its row absent, while no deadline is cached and the server is not known to tell them.
 */
data class SettingsUiState(
    val themePreference: ThemePreference = ThemePreference.SYSTEM_DEFAULT,
    val dynamicColorPreference: Boolean = false,
    val wifiOnlySync: Boolean = false,
    val syncFrequency: SyncFrequency = SyncFrequency.DEFAULT,
    val lastCheckAt: Long? = null,
    val checkStatus: SyncRunStatus = SyncRunStatus.IDLE,
    val storage: StorageSummary? = null,
    val notificationsEnabled: Boolean = true,
    val deadlineReminder: DeadlineReminder? = null
)
