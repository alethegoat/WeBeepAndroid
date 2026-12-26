package it.polimi.webeep

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.session.SessionExpiryHandler
import it.polimi.webeep.feature.auth.domain.LoginUseCase
import it.polimi.webeep.feature.auth.domain.SsoCallbackParser
import it.polimi.webeep.feature.auth.domain.SsoCallbackRelay
import it.polimi.webeep.feature.deadlines.domain.DeadlineExtras
import it.polimi.webeep.feature.sync.domain.SyncExtras
import it.polimi.webeep.feature.sync.domain.SyncScheduling
import it.polimi.webeep.navigation.AppNavigator
import it.polimi.webeep.navigation.Deadlines
import it.polimi.webeep.navigation.navigateToLoginFor
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Single activity hosting the Compose UI. It also receives the SSO callback deep link (handed to the login screen
 * through `SsoCallbackRelay`) and the taps on the notifications.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var tokenProvider: TokenProvider

    @Inject
    lateinit var syncScheduler: SyncScheduling

    @Inject
    lateinit var ssoCallbackRelay: SsoCallbackRelay

    @Inject
    lateinit var sessionExpiryHandler: SessionExpiryHandler

    private val startViewModel: AppStartViewModel by viewModels()

    private var navigator: AppNavigator? = null
    private var pendingCourseId: Int? = null
    private var pendingDeadlines = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate: swaps Theme.WeBeep.Starting for Theme.WeBeep.
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        val splashGate = startViewModel.splashGate
        splashScreen.setKeepOnScreenCondition { splashGate.keepOnScreen }

        enableEdgeToEdge()

        // Intents are replayed on recreation (rotation, process death): consume them only once.
        val isFreshStart = savedInstanceState == null
        if (isFreshStart) {
            consumeSsoDeepLink(intent)
            checkNotificationIntent(intent)
        }

        setContent {
            WeBeepApp(
                tokenProvider = tokenProvider,
                themeSettings = startViewModel.themeSettings,
                splashGate = splashGate,
                sessionExpiryHandler = sessionExpiryHandler,
                onNavigatorReady = { ready ->
                    navigator = ready
                    if (ssoCallbackRelay.hasPending) {
                        ready.controller.navigateToLoginFor(tokenProvider.sessionState.value)
                    }
                    openPendingScreen(ready)
                }
            )
        }

        if (isFreshStart) {
            setupPeriodicSync()
        }
    }

    private fun setupPeriodicSync() {
        lifecycleScope.launch {
            syncScheduler.applyCurrentSettings(replaceExisting = false)
            syncScheduler.enqueueImmediate()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val hasSsoCallback = consumeSsoDeepLink(intent)
        checkNotificationIntent(intent)
        setIntent(intent)

        // Without a navigator yet, onNavigatorReady routes to login.
        val ready = navigator ?: return
        if (hasSsoCallback) {
            ready.controller.navigateToLoginFor(tokenProvider.sessionState.value)
        }
        openPendingScreen(ready)
    }

    private fun openPendingScreen(navigator: AppNavigator) {
        val courseId = pendingCourseId
        val opensDeadlines = pendingDeadlines
        pendingCourseId = null
        pendingDeadlines = false
        // What is cached is readable with an expired session.
        if (tokenProvider.sessionState.value == SessionState.LOGGED_OUT) return
        if (courseId != null) navigator.openCourse(courseId)
        if (opensDeadlines) navigator.controller.navigate(Deadlines) { launchSingleTop = true }
    }

    /**
     * Hands the SSO blob to [SsoCallbackRelay] and strips it from the intent, so it is
     * never kept by the Activity, the task record or saved state. False when there is nothing new to validate, such as
     * the second answer of a sign-in that the Auth Tab has already completed.
     */
    private fun consumeSsoDeepLink(intent: Intent): Boolean {
        val data = intent.data ?: return false
        if (data.scheme !in LoginUseCase.CALLBACK_SCHEMES) return false
        val token = SsoCallbackParser.extractToken(data.toString())
        intent.data = null
        // Nobody is signing in: any page or app can open this link, and it must not take the user to the login screen.
        if (tokenProvider.sessionState.value == SessionState.ACTIVE) return false
        return token != null && ssoCallbackRelay.offer(token)
    }

    private fun checkNotificationIntent(intent: Intent) {
        val courseId = intent.getIntExtra(SyncExtras.COURSE_ID, -1)
        if (courseId > 0) {
            pendingCourseId = courseId
            intent.removeExtra(SyncExtras.COURSE_ID)
        }
        if (intent.getBooleanExtra(DeadlineExtras.OPEN_DEADLINES, false)) {
            pendingDeadlines = true
            intent.removeExtra(DeadlineExtras.OPEN_DEADLINES)
        }
    }
}
