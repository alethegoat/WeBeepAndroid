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
import it.polimi.webeep.feature.sync.domain.SyncExtras
import it.polimi.webeep.feature.sync.domain.SyncScheduling
import it.polimi.webeep.navigation.CourseDetail
import it.polimi.webeep.navigation.navigateToLoginFor
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Single activity hosting the Compose UI. It also receives the SSO callback deep link (handed to the login screen
 * through `SsoCallbackRelay`) and the taps on sync notifications.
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
            checkCourseIntent(intent)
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
                    openPendingCourse(controller)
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
        checkCourseIntent(intent)
        setIntent(intent)

        // Without a NavController yet, onNavControllerReady routes to login.
        val controller = navController ?: return
        if (hasSsoCallback) {
            controller.navigateToLoginFor(tokenProvider.sessionState.value)
        }
        openPendingCourse(controller)
    }

    private fun openPendingCourse(controller: NavHostController) {
        val courseId = pendingCourseId ?: return
        pendingCourseId = null
        // A cached course is readable with an expired session.
        if (tokenProvider.sessionState.value != SessionState.LOGGED_OUT) {
            controller.navigate(CourseDetail(courseId))
        }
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

    private fun checkCourseIntent(intent: Intent) {
        val courseId = intent.getIntExtra(SyncExtras.COURSE_ID, -1)
        if (courseId > 0) {
            pendingCourseId = courseId
            intent.removeExtra(SyncExtras.COURSE_ID)
        }
    }

    private companion object {
        val SSO_CALLBACK_SCHEMES = setOf(LoginUseCase.SSO_URL_SCHEME, "moodlemobile")
    }
}
