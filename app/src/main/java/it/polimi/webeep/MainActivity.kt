package it.polimi.webeep

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavHostController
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
import it.polimi.webeep.navigation.CourseDetail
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

    private var navController: NavHostController? = null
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
        val startAtLogin = ssoCallbackRelay.hasPending

        setContent {
            WeBeepApp(
                tokenProvider = tokenProvider,
                themeSettings = startViewModel.themeSettings,
                splashGate = splashGate,
                sessionExpiryHandler = sessionExpiryHandler,
                startAtLogin = startAtLogin,
                onNavControllerReady = { controller ->
                    navController = controller
                    if (ssoCallbackRelay.hasPending) {
                        controller.navigateToLoginFor(tokenProvider.sessionState.value)
                    }
                    openPendingScreen(controller)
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

        // Without a NavController yet, onNavControllerReady routes to login.
        val controller = navController ?: return
        if (hasSsoCallback) {
            controller.navigateToLoginFor(tokenProvider.sessionState.value)
        }
        openPendingScreen(controller)
    }

    private fun openPendingScreen(controller: NavHostController) {
        val courseId = pendingCourseId
        val opensDeadlines = pendingDeadlines
        pendingCourseId = null
        pendingDeadlines = false
        // What is cached is readable with an expired session.
        if (tokenProvider.sessionState.value == SessionState.LOGGED_OUT) return
        if (courseId != null) controller.navigate(CourseDetail(courseId))
        if (opensDeadlines) controller.navigate(Deadlines) { launchSingleTop = true }
    }

    /**
     * Hands the SSO blob to [SsoCallbackRelay] and strips it from the intent, so it is
     * never kept by the Activity, the task record or saved state.
     */
    private fun consumeSsoDeepLink(intent: Intent): Boolean {
        val data = intent.data ?: return false
        if (data.scheme !in SSO_CALLBACK_SCHEMES) return false
        val token = SsoCallbackParser.extractToken(data.toString())
        intent.data = null
        token?.let(ssoCallbackRelay::offer)
        return token != null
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

    private companion object {
        val SSO_CALLBACK_SCHEMES = setOf(LoginUseCase.SSO_URL_SCHEME, "moodlemobile")
    }
}
