package it.polimi.webeep

import android.os.SystemClock
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.settings.domain.model.ThemePreference
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** The preferences the whole app is drawn with. */
@Immutable
data class ThemeSettings(val theme: ThemePreference = ThemePreference.SYSTEM_DEFAULT, val dynamicColor: Boolean = false)

/**
 * What the activity needs before its first screen. It outlives rotation and language changes, so only a new process
 * reads the preferences again and shows the splash screen for them.
 */
@HiltViewModel
class AppStartViewModel internal constructor(settingsRepository: SettingsRepository, uptimeMillis: () -> Long) : ViewModel() {

    @Inject
    constructor(settingsRepository: SettingsRepository) : this(settingsRepository, SystemClock::uptimeMillis)

    internal val splashGate = SplashGate(uptimeMillis)

    private val _themeSettings = MutableStateFlow<ThemeSettings?>(null)

    /** Null until read, so that nothing is drawn with a theme that is then replaced. The defaults once the wait is over. */
    val themeSettings: StateFlow<ThemeSettings?> = _themeSettings.asStateFlow()

    init {
        viewModelScope.launch {
            combine(settingsRepository.themePreference, settingsRepository.dynamicColorPreference, ::ThemeSettings)
                .catch {
                    splashGate.onLoadFailed()
                    emit(ThemeSettings())
                }
                .collect { _themeSettings.value = it }
        }
        viewModelScope.launch {
            delay(SplashGate.MAX_HOLD_MILLIS)
            _themeSettings.compareAndSet(null, ThemeSettings())
        }
    }
}
