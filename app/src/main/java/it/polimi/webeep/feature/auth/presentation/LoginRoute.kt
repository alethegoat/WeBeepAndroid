package it.polimi.webeep.feature.auth.presentation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.browser.auth.AuthTabIntent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.showErrorSnackbar
import it.polimi.webeep.core.ui.util.ObserveEffects

/** Stateful entry of the login screen: opens the SSO browser on tap and shows errors in a snackbar; [onLoggedIn] fires on success. */
@Composable
fun LoginRoute(onLoggedIn: () -> Unit, modifier: Modifier = Modifier, viewModel: LoginViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val retryLabel = stringResource(R.string.retry)
    // Registered whatever will be opened: after a recreation, the result of the tab must find its receiver.
    val authTabContract = remember { AuthTabIntent.AuthenticateUserResultContract() }
    val authTabLauncher = rememberLauncherForActivityResult(authTabContract) { result ->
        viewModel.onAction(LoginAction.SignInTabClosed(result.redirectOrNull()))
    }

    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            LoginEffect.LoggedIn -> onLoggedIn()
            is LoginEffect.OpenSso -> if (!SsoBrowser.open(context, effect.url, authTabLauncher.takeIf { effect.allowAuthTab })) {
                showErrorSnackbar(
                    snackbarHostState = snackbarHostState,
                    message = resources.getString(R.string.error_login_no_browser),
                    actionLabel = retryLabel
                )
            }
            is LoginEffect.ShowError -> showErrorSnackbar(
                snackbarHostState = snackbarHostState,
                message = resources.getString(effect.messageRes),
                actionLabel = retryLabel
            )
        }
    }

    // Leaving would cancel what follows the saved session (sync, opening the dashboard) and show the previous user's screens.
    BackHandler(enabled = state is LoginUiState.Loading) {}

    LoginScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onLoginClick = { viewModel.onAction(LoginAction.StartSso) },
        onOpenInBrowserClick = { viewModel.onAction(LoginAction.StartSsoInBrowser) },
        modifier = modifier
    )
}
