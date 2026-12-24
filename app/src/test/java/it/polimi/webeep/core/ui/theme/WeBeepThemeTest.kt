package it.polimi.webeep.core.ui.theme

import android.app.UiModeManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class WeBeepThemeTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var scheme: ColorScheme
    private lateinit var colors: WeBeepColors
    private lateinit var motion: MotionScheme

    private fun show(darkTheme: Boolean, highContrast: Boolean? = null, dynamicColor: Boolean = false) = compose.setContent {
        val probe = @Composable {
            scheme = MaterialTheme.colorScheme
            colors = WeBeepTheme.colors
            motion = MaterialTheme.motionScheme
        }
        if (highContrast == null) {
            WeBeepTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = probe)
        } else {
            WeBeepTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, highContrast = highContrast, content = probe)
        }
    }

    private fun setSystemContrast(contrast: Float) {
        compose.runOnUiThread { shadowOf(compose.activity.getSystemService(UiModeManager::class.java)).setContrast(contrast) }
        compose.waitForIdle()
    }

    @Test
    fun `components move without bounces`() {
        show(darkTheme = false)

        compose.runOnIdle { assertEquals(MotionScheme.standard(), motion) }
    }

    @Test
    fun `high contrast picks the high contrast brand colors`() {
        show(darkTheme = false, highContrast = true)

        compose.runOnIdle {
            assertEquals(LightHighContrastColorScheme.primary, scheme.primary)
            assertEquals(LightHighContrastWeBeepColors, colors)
        }
    }

    @Test
    fun `dark high contrast picks its own scheme`() {
        show(darkTheme = true, highContrast = true)

        compose.runOnIdle {
            assertEquals(DarkHighContrastColorScheme.primary, scheme.primary)
            assertEquals(DarkWeBeepColors, colors)
        }
    }

    @Test
    fun `with dynamic color only the extended colors follow high contrast`() {
        show(darkTheme = false, highContrast = true, dynamicColor = true)

        compose.runOnIdle {
            assertEquals(LightHighContrastWeBeepColors, colors)
            assertNotEquals(LightHighContrastColorScheme.primary, scheme.primary)
        }
    }

    @Test
    fun `the system setting is followed while the app is open`() {
        show(darkTheme = false)
        compose.runOnIdle { assertEquals(LightColorScheme.primary, scheme.primary) }

        setSystemContrast(0.5f)
        compose.runOnIdle { assertEquals(LightHighContrastColorScheme.primary, scheme.primary) }

        setSystemContrast(0f)
        compose.runOnIdle { assertEquals(LightColorScheme.primary, scheme.primary) }
    }
}
