package it.polimi.webeep.core.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import it.polimi.webeep.R
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SessionExpiredBannerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var clicks = 0

    private fun show(visible: Boolean) = compose.setAppContent {
        SessionExpiredHost(visible = visible, onLoginClick = { clicks++ }) { Text("content") }
    }

    @Test
    fun `the message and the button are shown above the content while visible`() {
        show(visible = true)

        compose.onNodeWithText(string(R.string.session_expired_banner)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.session_expired_action)).assertHasClickAction()
        compose.onNodeWithText("content").assertIsDisplayed()
    }

    @Test
    fun `only the content is shown while not visible`() {
        show(visible = false)

        compose.onNodeWithText(string(R.string.session_expired_banner)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.session_expired_action)).assertDoesNotExist()
        compose.onNodeWithText("content").assertIsDisplayed()
    }

    @Test
    fun `tapping the button is reported`() {
        show(visible = true)

        compose.onNodeWithText(string(R.string.session_expired_action)).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `the status bar is padded once, by the banner while it shows and by the content otherwise`() {
        var visible by mutableStateOf(false)
        compose.setAppContent {
            SessionExpiredHost(visible = visible, onLoginClick = {}, modifier = Modifier.fillMaxSize().testTag("host")) {
                Box(Modifier.fillMaxSize().testTag("content").windowInsetsPadding(WindowInsets.statusBars)) {
                    Box(Modifier.fillMaxSize().testTag("padded"))
                }
            }
        }
        dispatchStatusBar()

        assertEquals("Without the banner the content clears the status bar", STATUS_BAR_PX, top("padded") - top("host"))

        visible = true
        dispatchStatusBar()

        assertTrue("The banner is above the content", top("content") > STATUS_BAR_PX)
        assertEquals("The content does not pad again", top("content"), top("padded"))
    }

    private fun top(tag: String): Int = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top.toInt()

    private fun dispatchStatusBar() {
        compose.waitForIdle()
        compose.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, STATUS_BAR_PX, 0, 0))
                .build()
            // Below the decor view, which would otherwise consume the insets itself.
            ViewCompat.dispatchApplyWindowInsets(compose.activity.findViewById(android.R.id.content), insets)
        }
        compose.waitForIdle()
    }

    private companion object {
        const val STATUS_BAR_PX = 48
    }
}
