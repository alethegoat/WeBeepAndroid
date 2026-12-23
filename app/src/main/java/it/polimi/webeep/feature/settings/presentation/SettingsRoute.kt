package it.polimi.webeep.feature.settings.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.BuildConfig
import it.polimi.webeep.core.ui.util.ObserveEffects
import it.polimi.webeep.core.ui.util.openNotificationSettings

/** Stateful entry of the settings screen: collects the ViewModel state, forwards [onLoggedOut] on the logout effect. */
@Composable
fun SettingsRoute(
    onBackClick: () -> Unit,
    onLoggedOut: () -> Unit,
    onOpenStorage: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            SettingsEffect.LoggedOut -> onLoggedOut()
            SettingsEffect.OpenNotificationSettings -> openNotificationSettings(context)
        }
    }
    LifecycleResumeEffect(viewModel) {
        viewModel.onAction(SettingsAction.ScreenResumed)
        onPauseOrDispose {}
    }

    SettingsScreen(
        state = state,
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        onStorageClick = onOpenStorage,
        versionName = BuildConfig.VERSION_NAME,
        modifier = modifier
    )
}
