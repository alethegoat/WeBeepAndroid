package it.polimi.webeep

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import it.polimi.webeep.feature.settings.domain.SettingsRepository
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
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var syncScheduler: SyncScheduling

    @Inject
    lateinit var ssoCallbackRelay: SsoCallbackRelay

    @Inject
    lateinit var sessionExpiryHandler: SessionExpiryHandler

    private var navController: NavHostController? = null
    private var pendingCourseId: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate: swaps Theme.WeBeep.Starting for Theme.WeBeep.
        installSplashScreen()
        super.onCreate(savedInstanceState)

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
                settingsRepository = settingsRepository,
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
     * never kept by the Activity, the task record or saved state. False when there is nothing new to validate, such as
     * the second answer of a sign-in that the Auth Tab has already completed.
     */
    private fun consumeSsoDeepLink(intent: Intent): Boolean {
        val data = intent.data ?: return false
        if (data.scheme !in LoginUseCase.CALLBACK_SCHEMES) return false
        val token = SsoCallbackParser.extractToken(data.toString())
        intent.data = null
        return token != null && ssoCallbackRelay.offer(token)
    }

    private fun checkCourseIntent(intent: Intent) {
        val courseId = intent.getIntExtra(SyncExtras.COURSE_ID, -1)
        if (courseId > 0) {
            pendingCourseId = courseId
            intent.removeExtra(SyncExtras.COURSE_ID)
        }
    }
}
