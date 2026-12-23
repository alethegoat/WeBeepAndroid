package it.polimi.webeep.feature.fileviewer.presentation

import android.graphics.Bitmap
import android.view.accessibility.AccessibilityManager
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.feature.fileviewer.domain.ViewerFile
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import java.io.File
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

/** Longer than the wait for a second tap, after which a single one counts. */
private const val PAST_DOUBLE_TAP_MS = 1_000L

/** The bar for page and zoom as the screen places it, on an image: a PDF cannot be opened under Robolectric. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ViewerChromeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val file = ViewerFile(url = "https://example.com/board.png", title = "Board.png", mimeType = "image/png")
    private val snackbarHostState = SnackbarHostState()

    private fun image(): File = folder.newFile("board.png").also { target ->
        target.outputStream().use { Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun show(content: FileContentState, message: String? = null) {
        composeRule.setAppContent {
            FileViewerScreen(
                state = FileViewerUiState(initialFile = file, files = listOf(file), contents = mapOf(file.url to content)),
                mediaCallFactory = OkHttpClient(),
                onAction = {},
                onBackClick = {},
                snackbarHostState = snackbarHostState
            )
            if (message != null) LaunchedEffect(Unit) { snackbarHostState.showSnackbar(message) }
        }
        composeRule.waitForIdle()
    }

    private fun tapContent() {
        composeRule.onRoot().performTouchInput { click(center) }
        composeRule.mainClock.advanceTimeBy(PAST_DOUBLE_TAP_MS)
        composeRule.waitForIdle()
    }

    private fun zoomIn() = composeRule.onNodeWithContentDescription(string(R.string.file_viewer_zoom_in))

    private fun back() = composeRule.onNodeWithContentDescription(string(R.string.cd_back))

    private fun zoomValue(percent: Int) = composeRule.onNodeWithText(string(R.string.file_viewer_zoom_value, percent))

    @Test
    fun `an image has a bar that zooms in steps and goes back to the original size`() {
        show(FileContentState.Image(image()))

        composeRule.onNodeWithContentDescription(string(R.string.file_viewer_zoom_out)).assertIsNotEnabled()
        zoomValue(100).assertIsDisplayed()
        zoomIn().performClick()
        zoomValue(150).assertIsDisplayed()
        zoomIn().performClick()
        zoomValue(200).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(string(R.string.file_viewer_original_size)).performClick()

        zoomValue(100).assertIsDisplayed()
    }

    @Test
    fun `a tap hides the bar together with the top bar and another brings both back`() {
        show(FileContentState.Image(image()))

        tapContent()

        zoomIn().assertDoesNotExist()
        back().assertDoesNotExist()

        tapContent()

        zoomIn().assertIsDisplayed()
        back().assertIsDisplayed()
    }

    @Test
    fun `with touch exploration the bars never hide`() {
        val manager = ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setTouchExplorationEnabled(true)
        show(FileContentState.Image(image()))

        tapContent()

        zoomIn().assertIsDisplayed()
        back().assertIsDisplayed()
    }

    @Test
    fun `messages appear above the bar`() {
        val message = string(R.string.file_viewer_no_app)
        show(FileContentState.Image(image()), message)

        val snackbar = composeRule.onNodeWithText(message).getUnclippedBoundsInRoot()
        assertTrue("The message covers the bar", snackbar.bottom <= zoomIn().getUnclippedBoundsInRoot().top)
    }

    @Test
    fun `code has no bar`() {
        show(FileContentState.Code(File("Answer.kt"), "val answer = 42"))

        zoomIn().assertDoesNotExist()
    }
}
