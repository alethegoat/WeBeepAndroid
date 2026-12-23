package it.polimi.webeep.feature.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import it.polimi.webeep.feature.settings.domain.model.SyncFrequency
import it.polimi.webeep.feature.settings.domain.model.ThemePreference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * DataStore-backed [SettingsRepository].
 *
 * The preference key names are the on-disk format: they must not change, existing installs depend on them. Unknown or
 * missing stored values fall back to the defaults.
 */
@Singleton
class SettingsRepositoryImpl @Inject constructor(private val dataStore: DataStore<Preferences>) : SettingsRepository {
    private val themeKey = stringPreferencesKey("theme_preference")
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color_preference")
    private val wifiOnlySyncKey = booleanPreferencesKey("wifi_only_sync")
    private val syncFrequencyKey = stringPreferencesKey("sync_frequency")
    private val deadlineReminderKey = stringPreferencesKey("deadline_reminders")
    private val notificationPromptAnsweredKey = booleanPreferencesKey("notification_prompt_answered")

    override val themePreference: Flow<ThemePreference> = dataStore.data.map { preferences ->
        val raw = preferences[themeKey]
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM_DEFAULT
    }

    override val dynamicColorPreference: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[dynamicColorKey] ?: false
    }

    override val wifiOnlySync: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[wifiOnlySyncKey] ?: false
    }

    override val syncFrequency: Flow<SyncFrequency> = dataStore.data.map { preferences ->
        val raw = preferences[syncFrequencyKey]
        SyncFrequency.entries.firstOrNull { it.name == raw } ?: SyncFrequency.DEFAULT
    }

    override val deadlineReminder: Flow<DeadlineReminder> = dataStore.data.map { preferences ->
        val raw = preferences[deadlineReminderKey]
        DeadlineReminder.entries.firstOrNull { it.name == raw } ?: DeadlineReminder.DEFAULT
    }

    override val notificationPromptAnswered: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[notificationPromptAnsweredKey] ?: false
    }

    override suspend fun setThemePreference(theme: ThemePreference) {
        dataStore.edit { preferences ->
            preferences[themeKey] = theme.name
        }
    }

    override suspend fun setDynamicColorPreference(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[dynamicColorKey] = enabled
        }
    }

    override suspend fun setWifiOnlySync(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[wifiOnlySyncKey] = enabled
        }
    }

    override suspend fun setSyncFrequency(frequency: SyncFrequency) {
        dataStore.edit { preferences ->
            preferences[syncFrequencyKey] = frequency.name
        }
    }

    override suspend fun setDeadlineReminder(reminder: DeadlineReminder) {
        dataStore.edit { preferences ->
            preferences[deadlineReminderKey] = reminder.name
        }
    }

    override suspend fun setNotificationPromptAnswered() {
        dataStore.edit { preferences ->
            preferences[notificationPromptAnsweredKey] = true
        }
    }
}
