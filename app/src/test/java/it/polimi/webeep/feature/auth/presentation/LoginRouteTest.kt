package it.polimi.webeep.feature.auth.presentation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.browser.auth.AuthTabIntent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.app.ActivityOptionsCompat
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.util.setAppContent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class LoginRouteTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val state = MutableStateFlow<LoginUiState>(LoginUiState.Loading)
    private val effects = Channel<LoginEffect>(Channel.BUFFERED)
    private val actions = mutableListOf<LoginAction>()
    private val viewModel = mockk<LoginViewModel>(relaxed = true).also { viewModel ->
        every { viewModel.uiState } returns state
        every { viewModel.effects } returns effects.receiveAsFlow()
        every { viewModel.onAction(capture(actions)) } returns Unit
    }

    /** Keeps what was launched, so that a test can answer it. */
    private class RecordingRegistry : ActivityResultRegistry() {
        val launched = mutableListOf<Pair<Int, Intent>>()

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            launched += requestCode to input as Intent
        }
    }

    private val registry = RecordingRegistry()
    private val registryOwner = object : ActivityResultRegistryOwner {
        override val activityResultRegistry: ActivityResultRegistry = registry
    }

    @Test
    fun `back leaves the screen only while no login is being completed`() {
        var left = 0
        compose.setAppContent {
            // Stands for the navigation host, which pops the screen.
            BackHandler { left++ }
            LoginRoute(onLoggedIn = {}, viewModel = viewModel)
        }

        pressBack()
        assertEquals("Leaving now would drop what follows the saved session", 0, left)

        state.value = LoginUiState.Idle()
        pressBack()
        assertEquals(1, left)
    }

    @Test
    fun `the answer of the Auth Tab reaches the view model, also after the screen is recreated`() {
        compose.activity.installBrowser("org.example.browser")
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
                WeBeepTheme { LoginRoute(onLoggedIn = {}, viewModel = viewModel) }
            }
        }

        effects.trySend(LoginEffect.OpenSso(URL))
        compose.waitForIdle()
        val (requestCode, intent) = registry.launched.single()
        assertTrue(intent.getBooleanExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, false))

        restoration.emulateSavedInstanceStateRestore()
        compose.runOnUiThread {
            registry.dispatchResult(requestCode, Activity.RESULT_OK, Intent().setData(Uri.parse("moodlemobile://token=abc")))
        }
        compose.waitForIdle()

        assertEquals("moodlemobile://token=abc", (actions.single() as LoginAction.SignInTabClosed).redirect)
    }

    @Test
    fun `closing the Auth Tab reports no redirect`() {
        compose.activity.installBrowser("org.example.browser")
        showWithRegistry()

        effects.trySend(LoginEffect.OpenSso(URL))
        compose.waitForIdle()
        compose.runOnUiThread { registry.dispatchResult(registry.launched.single().first, Activity.RESULT_CANCELED, null) }
        compose.waitForIdle()

        assertNull((actions.single() as LoginAction.SignInTabClosed).redirect)
    }

    @Test
    fun `asking for the browser opens a Custom Tab, not an Auth Tab`() {
        compose.activity.installBrowser("org.example.browser")
        showWithRegistry()

        effects.trySend(LoginEffect.OpenSso(URL, allowAuthTab = false))
        compose.waitForIdle()

        assertTrue(registry.launched.isEmpty())
        val started = shadowOf(compose.activity).nextStartedActivity
        assertEquals(Uri.parse(URL), started.data)
        assertFalse(started.hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB))
    }

    private fun showWithRegistry() = compose.setAppContent {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides registryOwner) {
            LoginRoute(onLoggedIn = {}, viewModel = viewModel)
        }
    }

    private fun pressBack() {
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private companion object {
        const val URL = "https://example.com/login"
    }
}
