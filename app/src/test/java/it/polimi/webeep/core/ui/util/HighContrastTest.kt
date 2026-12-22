package it.polimi.webeep.core.ui.util

import android.app.UiModeManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
class HighContrastTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var highContrast: Boolean? = null

    private val manager get() = compose.activity.getSystemService(UiModeManager::class.java)

    private fun listeners(): Int = ReflectionHelpers.getField<Map<*, *>>(manager, "mContrastChangeListeners").size

    @Test
    fun `a contrast already raised is seen at once and the listener is removed on leaving`() {
        var shown by mutableStateOf(true)
        compose.runOnUiThread { shadowOf(manager).setContrast(1f) }
        compose.setContent {
            if (shown) highContrast = rememberHighContrast()
        }

        compose.runOnIdle {
            assertEquals(true, highContrast)
            assertEquals(1, listeners())
        }

        shown = false

        compose.runOnIdle { assertEquals(0, listeners()) }
    }

    @Test
    @Config(sdk = [33])
    fun `it is off before Android 14`() {
        assertNull(highContrast)
        compose.setContent { highContrast = rememberHighContrast() }

        compose.runOnIdle { assertEquals(false, highContrast) }
    }
}
