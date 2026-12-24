package it.polimi.webeep

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.session.SessionExpiryHandler
import it.polimi.webeep.feature.settings.domain.model.ThemePreference
import it.polimi.webeep.util.fakes.FakeAuthRepository
import it.polimi.webeep.util.fakes.FakeTokenProvider
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The clock and the icons of the system bars stay readable whatever the themes of the app and of the phone are. */
@RunWith(RobolectricTestRunner::class)
class WeBeepAppSystemBarsTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val theme = MutableStateFlow<ThemeSettings?>(null)

    /** The session never loads: the bars are the same on every screen, so none has to open. */
    private val tokenProvider = object : TokenProvider by FakeTokenProvider() {
        override val isLoaded = false
        override suspend fun ensureLoaded() = awaitCancellation()
    }

    private fun open(preference: ThemePreference) {
        theme.value = ThemeSettings(preference)
        compose.runOnUiThread { compose.activity.enableEdgeToEdge() }
        compose.setContent {
            WeBeepApp(
                tokenProvider = tokenProvider,
                themeSettings = theme,
                splashGate = SplashGate { 0L },
                sessionExpiryHandler = SessionExpiryHandler(tokenProvider, FakeAuthRepository()),
                startAtLogin = false
            )
        }
    }

    private fun assertBarIcons(dark: Boolean) = compose.runOnIdle {
        val window = compose.activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        assertEquals("status bar", dark, bars.isAppearanceLightStatusBars)
        assertEquals("navigation bar", dark, bars.isAppearanceLightNavigationBars)
    }

    @Test
    fun `a dark app on a light phone has light icons`() {
        open(ThemePreference.DARK)

        assertBarIcons(dark = false)
    }

    @Test
    @Config(qualifiers = "night")
    fun `a light app on a dark phone has dark icons`() {
        open(ThemePreference.LIGHT)

        assertBarIcons(dark = true)
    }

    @Test
    fun `the icons change with the theme picked in the settings`() {
        open(ThemePreference.SYSTEM_DEFAULT)
        assertBarIcons(dark = true)

        theme.value = ThemeSettings(ThemePreference.DARK)
        assertBarIcons(dark = false)

        theme.value = ThemeSettings(ThemePreference.LIGHT)
        assertBarIcons(dark = true)
    }

    @Test
    fun `resizing the window keeps the icons`() {
        open(ThemePreference.DARK)
        assertBarIcons(dark = false)

        compose.runOnUiThread {
            val resized = Configuration(compose.activity.resources.configuration).apply { screenWidthDp += 40 }
            compose.activity.window.decorView.dispatchConfigurationChanged(resized)
        }

        assertBarIcons(dark = false)
    }
}
