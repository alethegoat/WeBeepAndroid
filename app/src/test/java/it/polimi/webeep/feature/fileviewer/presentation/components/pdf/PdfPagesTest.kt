package it.polimi.webeep.feature.fileviewer.presentation.components.pdf

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import it.polimi.webeep.R
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// Robolectric cannot rasterise PDFs: the session never opens, so pages stay blank and only list, indicator and dialog behaviour is checked.
@RunWith(RobolectricTestRunner::class)
class PdfPagesTest {

    @get:Rule
    val rule = createComposeRule()

    private val zoomed = mutableListOf<Boolean>()

    private val read = mutableListOf<Int>()
    private var shown by mutableStateOf(true)

    private fun show(pageCount: Int = 20, initialPage: Int = 0) {
        rule.setAppContent {
            if (shown) {
                PdfPages(
                    session = PdfRendererSession(Dispatchers.Unconfined),
                    pageCount = pageCount,
                    defaultAspectRatio = 0.7f,
                    highResWidth = 1000,
                    onToggleFullScreen = {},
                    onZoomedChange = { zoomed.add(it) },
                    contentPadding = PaddingValues(),
                    initialPage = initialPage,
                    onPageRead = { read.add(it) }
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `starts on the first page and reports not zoomed`() {
        show(20)

        rule.onNodeWithText("1 / 20").assertExists()
        assertEquals(listOf(false), zoomed)
    }

    @Test
    fun `go to page from the indicator jumps there and closes the dialog`() {
        show(20)

        rule.onNodeWithText("1 / 20").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("20")
        rule.onNodeWithText(string(R.string.file_viewer_go)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText(string(R.string.file_viewer_go_to_page)).assertDoesNotExist()
        rule.onNodeWithText("20 / 20").assertExists()
    }

    @Test
    fun `cancelling the go to page dialog keeps the current page`() {
        show(20)

        rule.onNodeWithText("1 / 20").performClick()
        rule.onNodeWithText(string(R.string.cancel)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText(string(R.string.file_viewer_go_to_page)).assertDoesNotExist()
        rule.onNodeWithText("1 / 20").assertExists()
    }

    @Test
    fun `opens at the initial page`() {
        show(20, initialPage = 4)

        rule.onNodeWithText("5 / 20").assertExists()
    }

    @Test
    fun `the page is reported once it has been still`() {
        show(20, initialPage = 4)

        rule.mainClock.advanceTimeBy(600)

        assertEquals(listOf(4), read)
    }

    @Test
    fun `the page is reported when the viewer is left before it settles`() {
        rule.mainClock.autoAdvance = false
        show(20, initialPage = 7)

        rule.runOnUiThread { shown = false }
        // Long enough to recompose, too short for the page to count as still.
        rule.mainClock.advanceTimeBy(100)
        rule.waitForIdle()

        assertEquals(listOf(7), read)
    }
}
