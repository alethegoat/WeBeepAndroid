package it.polimi.webeep.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.core.ui.util.STOP_TIMEOUT_MILLIS
import it.polimi.webeep.feature.auth.domain.AuthRepository
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.download.domain.model.StoredFile
import it.polimi.webeep.feature.settings.domain.DeadlineReminderChoice
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.settings.domain.UpdateSyncFrequencyUseCase
import it.polimi.webeep.feature.settings.domain.UpdateWifiOnlySyncUseCase
import it.polimi.webeep.feature.sync.domain.NotificationAccess
import it.polimi.webeep.feature.sync.domain.SyncScheduling
import it.polimi.webeep.feature.sync.domain.SyncStateRepository
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * State and actions of the settings screen. "Check now" shows the real state of the one-off sync work (queued or running),
 * so it ends when the work ends even if nothing was fetched; logout emits [SettingsEffect.LoggedOut] only after local data is wiped.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val updateWifiOnlySync: UpdateWifiOnlySyncUseCase,
    private val updateSyncFrequency: UpdateSyncFrequencyUseCase,
    private val deadlineReminder: DeadlineReminderChoice,
    syncStateRepository: SyncStateRepository,
    private val syncScheduling: SyncScheduling,
    downloadRepository: DownloadRepository,
    private val notificationAccess: NotificationAccess
) : ViewModel() {

    private val preferences = combine(
        settingsRepository.themePreference,
        settingsRepository.dynamicColorPreference,
        settingsRepository.wifiOnlySync,
        settingsRepository.syncFrequency,
        deadlineReminder.observe()
    ) { theme, dynamicColor, wifiOnly, syncFreq, reminder ->
        SettingsUiState(
            themePreference = theme,
            dynamicColorPreference = dynamicColor,
            wifiOnlySync = wifiOnly,
            syncFrequency = syncFreq,
            deadlineReminder = reminder
        )
    }

    // Starts unknown, so that counting the files never delays the preferences.
    private val storage: Flow<StorageSummary?> = downloadRepository.storedFiles
        .map<List<StoredFile>, StorageSummary?> { files -> StorageSummary(files.size, files.sumOf { it.sizeBytes }) }
        .onStart { emit(null) }

    private val notificationsEnabled = MutableStateFlow(notificationAccess.isEnabled())

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences,
        syncStateRepository.lastCheckAt,
        syncScheduling.oneShotStatus(),
        storage,
        notificationsEnabled
    ) { prefs, lastCheckAt, status, storage, notifications ->
        prefs.copy(lastCheckAt = lastCheckAt, checkStatus = status, storage = storage, notificationsEnabled = notifications)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = SettingsUiState(notificationsEnabled = notificationsEnabled.value)
    )

    private val _effects = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = _effects.receiveAsFlow()

    fun onAction(action: SettingsAction) {
        when (action) {
            is SettingsAction.ThemeChange -> viewModelScope.launch {
                settingsRepository.setThemePreference(action.theme)
            }
            is SettingsAction.DynamicColorChange -> viewModelScope.launch {
                settingsRepository.setDynamicColorPreference(action.enabled)
            }
            is SettingsAction.WifiOnlyChange -> viewModelScope.launch { updateWifiOnlySync(action.enabled) }
            is SettingsAction.FrequencyChange -> viewModelScope.launch { updateSyncFrequency(action.frequency) }
            is SettingsAction.ReminderChange -> viewModelScope.launch { deadlineReminder.update(action.reminder) }
            SettingsAction.CheckNow -> checkNow()
            SettingsAction.ScreenResumed -> notificationsEnabled.value = notificationAccess.isEnabled()
            SettingsAction.NotificationsClick -> viewModelScope.launch { _effects.send(SettingsEffect.OpenNotificationSettings) }
            SettingsAction.Logout -> logout()
        }
    }

    /** Runs also when the background checks are set to never. */
    private fun checkNow() {
        viewModelScope.launch {
            syncScheduling.enqueueImmediate(manual = true)
        }
    }

    private fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _effects.send(SettingsEffect.LoggedOut)
        }
    }
}
