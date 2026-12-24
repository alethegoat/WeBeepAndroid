package it.polimi.webeep.core.ui.theme

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration

/** Behind the three navigation buttons before Android 10, which does not add a contrast of its own: the library's defaults. */
private val LightNavigationScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DarkNavigationScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)

/**
 * Keeps the clock and the icons of the system bars readable on the theme of the app. [enableEdgeToEdge] alone follows the
 * theme of the phone, which is another one when the user picks light or dark in the settings.
 */
@Composable
internal fun SystemBarIcons(darkTheme: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    // A key too: the library applies the style of its first call again whenever the window changes.
    val configuration = LocalConfiguration.current
    DisposableEffect(activity, darkTheme, configuration) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
            navigationBarStyle = SystemBarStyle.auto(LightNavigationScrim, DarkNavigationScrim) { darkTheme }
        )
        onDispose {}
    }
}
