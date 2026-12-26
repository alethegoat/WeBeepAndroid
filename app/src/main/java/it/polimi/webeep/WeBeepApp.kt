package it.polimi.webeep

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.session.SessionExpiryHandler
import it.polimi.webeep.core.ui.components.LoadingIndicator
import it.polimi.webeep.core.ui.components.SessionExpiredHost
import it.polimi.webeep.core.ui.theme.InterFamily
import it.polimi.webeep.core.ui.theme.OutfitFamily
import it.polimi.webeep.core.ui.theme.SystemBarIcons
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.feature.settings.domain.model.ThemePreference
import it.polimi.webeep.navigation.AppNavigator
import it.polimi.webeep.navigation.CourseDetail
import it.polimi.webeep.navigation.Dashboard
import it.polimi.webeep.navigation.NavGraph
import it.polimi.webeep.navigation.Settings
import it.polimi.webeep.navigation.navigateToLogin
import it.polimi.webeep.navigation.navigateToLoginOnTop
import it.polimi.webeep.navigation.rememberAppNavigator
import kotlinx.coroutines.flow.StateFlow

/**
 * App root: applies the theme, waits for the secure session store to open (behind the splash screen, or showing a spinner
 * if that takes too long) to pick login or dashboard as the start, offers to sign in again when the session expired and
 * navigates back to login when it is lost. Draws nothing until [themeSettings] has a value, and tells [splashGate] what
 * is ready. [onNavigatorReady] hands the navigator to the activity for deep links.
 */
@Composable
internal fun WeBeepApp(
    tokenProvider: TokenProvider,
    themeSettings: StateFlow<ThemeSettings?>,
    splashGate: SplashGate,
    sessionExpiryHandler: SessionExpiryHandler,
    modifier: Modifier = Modifier,
    onNavigatorReady: (AppNavigator) -> Unit = {}
) {
    val currentOnNavigatorReady by rememberUpdatedState(onNavigatorReady)
    val settings by themeSettings.collectAsStateWithLifecycle()

    // Saved, and the token store outlives the Activity: rotating or switching the
    // language recreates the screen in place instead of flashing the spinner. Only a
    // cold start (or process death) waits for the store to open.
    var startLoggedIn by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var storeReady by remember { mutableStateOf(tokenProvider.isLoaded) }
    var sessionEndedWhileAway by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Keystore-backed prefs are opened on IO here, not on the main thread.
        val loaded = runCatchingCancellable { tokenProvider.ensureLoaded() }.isSuccess
        val state = tokenProvider.sessionState.value
        sessionEndedWhileAway = sessionEndedWhileAway(restoredStartLoggedIn = startLoggedIn, state = state)
        if (startLoggedIn == null) {
            startLoggedIn = startsAtDashboard(state)
        }
        storeReady = true
        if (loaded) {
            // A store that cannot be read, such as after a Keystore failure, also loads as logged out. Its data is erased too:
            // nobody can tell any more whose it was, and the next user must not find it.
            sessionExpiryHandler.wipeStaleDataIfLoggedOut()
        } else {
            // Not the unreadable store above, but a failure nobody expected: it says nothing about the data, so it stays.
            splashGate.onLoadFailed()
        }
    }

    // Below the effect above: the session loads while the preferences are being read.
    val theme = settings ?: return
    SideEffect { splashGate.onThemeRead() }

    val isDarkTheme = when (theme.theme) {
        ThemePreference.SYSTEM_DEFAULT -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    SystemBarIcons(darkTheme = isDarkTheme)
    WeBeepTheme(
        darkTheme = isDarkTheme,
        dynamicColor = theme.dynamicColor
    ) {
        val navigator = rememberAppNavigator()
        val navController = navigator.controller
        val fontResolver = LocalFontFamilyResolver.current
        LaunchedEffect(fontResolver) {
            // Warms every typeface instance up front, so the first screen that uses a
            // new weight (often mid-transition) does not stall on font loading.
            fontResolver.preload(OutfitFamily)
            fontResolver.preload(InterFamily)
        }
        // Each screen paints its own background (the login one its animated aurora).
        when (val loggedIn = startLoggedIn?.takeIf { storeReady }) {
            null -> {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingIndicator(size = 28.dp)
                }
            }
            else -> {
                SideEffect { splashGate.onSessionLoaded() }
                LaunchedEffect(navigator) {
                    currentOnNavigatorReady(navigator)
                }
                LaunchedEffect(navController, sessionExpiryHandler) {
                    sessionExpiryHandler.sessionLost.collect {
                        navController.navigateToLogin()
                    }
                }
                LaunchedEffect(navController, sessionEndedWhileAway) {
                    // sessionLost only reports a logout seen by this process: this covers the one it missed.
                    if (sessionEndedWhileAway) navController.navigateToLogin()
                }
                val sessionState by tokenProvider.sessionState.collectAsStateWithLifecycle()
                val backStackEntry by navController.currentBackStackEntryAsState()
                SessionExpiredHost(
                    visible = showsSessionExpiredBanner(sessionState, backStackEntry?.destination),
                    onLoginClick = navController::navigateToLoginOnTop,
                    modifier = modifier.fillMaxSize()
                ) {
                    NavGraph(
                        startLoggedIn = loggedIn,
                        navigator = navigator,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

/**
 * Whether the screens restored from saved state belong to a session that no longer exists.
 *
 * [restoredStartLoggedIn] survives process death, the session does not have to: a logout may be interrupted after the
 * credentials are gone, or the store may become unreadable. The restored back stack would then show the dashboard with
 * no session and no way back to the login screen. An expired session is not ended: its screens stay.
 */
internal fun sessionEndedWhileAway(restoredStartLoggedIn: Boolean?, state: SessionState): Boolean =
    restoredStartLoggedIn == true && state == SessionState.LOGGED_OUT

/**
 * Whether the dashboard is the first screen. An expired session always starts there, even with a login to complete:
 * its cached content must stay reachable below the login screen in case that login fails. So does an active one, which has
 * no login to complete: the link that claims so may come from any page or app.
 */
internal fun startsAtDashboard(state: SessionState): Boolean = state != SessionState.LOGGED_OUT

/** The banner belongs to the screens that show cached content or the account: never over login or the file viewer. */
internal fun showsSessionExpiredBanner(state: SessionState, destination: NavDestination?): Boolean = state == SessionState.EXPIRED &&
    destination != null &&
    (destination.hasRoute<Dashboard>() || destination.hasRoute<CourseDetail>() || destination.hasRoute<Settings>())
