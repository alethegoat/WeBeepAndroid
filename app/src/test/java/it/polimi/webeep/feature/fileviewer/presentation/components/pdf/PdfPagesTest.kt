package it.polimi.webeep.feature.fileviewer.presentation.components.pdf

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import it.polimi.webeep.R
import it.polimi.webeep.feature.fileviewer.presentation.components.BarPageButton
import it.polimi.webeep.util.assertTextNotCut
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Robolectric cannot rasterise PDFs: the session never opens, so pages stay blank and only list, bar and dialog behaviour is checked.
@RunWith(RobolectricTestRunner::class)
class PdfPagesTest {

    @get:Rule
    val rule = createComposeRule()

    private val zoomed = mutableListOf<Boolean>()

    private val read = mutableListOf<Int>()
    private var shown by mutableStateOf(true)
    private var chromeVisible by mutableStateOf(true)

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
                    onPageRead = { read.add(it) },
                    chromeVisible = chromeVisible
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
    fun `go to page from the bar jumps there and closes the dialog`() {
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

    private fun zoomIn() = rule.onNodeWithContentDescription(string(R.string.file_viewer_zoom_in))

    private fun zoomOut() = rule.onNodeWithContentDescription(string(R.string.file_viewer_zoom_out))

    @Test
    fun `the page button says where the reader is`() {
        show(12, initialPage = 2)

        rule.onNodeWithContentDescription(string(R.string.cd_file_viewer_page, 3, 12)).assertHasClickAction()
    }

    @Test
    fun `the zoom buttons step to the ends, are disabled there and report the zoom`() {
        show(20)

        zoomOut().assertIsNotEnabled()
        // 1.5, 2, 3 and 5.
        repeat(4) {
            zoomIn().assertIsEnabled().performClick()
            rule.waitForIdle()
        }
        zoomIn().assertIsNotEnabled()
        repeat(4) {
            zoomOut().assertIsEnabled().performClick()
            rule.waitForIdle()
        }
        zoomOut().assertIsNotEnabled()
        zoomIn().assertIsEnabled()
        assertEquals(listOf(false, true, false), zoomed)
    }

    @Test
    fun `while zoomed the page number follows what is on screen`() {
        show(20)
        repeat(4) {
            zoomIn().performClick()
            rule.waitForIdle()
        }

        // Starts above the bar. Most of this drag only moves the zoomed viewport, the list itself scrolls for a small part of it.
        repeat(4) {
            rule.onRoot().performTouchInput {
                swipe(start = Offset(centerX, height * 0.75f), end = Offset(centerX, height * 0.1f), durationMillis = 2_000)
            }
            rule.waitForIdle()
        }

        rule.onNodeWithText("2 / 20").assertIsDisplayed()
    }

    @Test
    fun `the bar goes away with the chrome`() {
        show(20)

        chromeVisible = false
        rule.waitForIdle()

        zoomIn().assertDoesNotExist()
        rule.onNodeWithText("1 / 20").assertDoesNotExist()
    }

    @Test
    fun `without the bar the page number stays for a moment while scrolling, out of the way of screen readers`() {
        chromeVisible = false
        show(20)
        rule.onNodeWithText("1 / 20").assertDoesNotExist()
        rule.mainClock.autoAdvance = false

        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(5)
        rule.mainClock.advanceTimeBy(500)

        rule.onNodeWithText("6 / 20", substring = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
            .assertHasNoClickAction()

        rule.mainClock.advanceTimeBy(2_000)

        rule.onNodeWithText("/ 20", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the bar leaves the end of the last page in sight`() {
        show(20)

        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(19)
        rule.onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        rule.waitForIdle()

        val page = rule.onNodeWithContentDescription(string(R.string.cd_pdf_page, 20)).getUnclippedBoundsInRoot()
        val bar = zoomIn().getUnclippedBoundsInRoot()
        assertTrue("The bar covers the last page", page.bottom <= bar.top)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h640dp")
    fun `at twice the font size the page numbers are not cut`() {
        rule.setAppContentAtFontScale(2f) { BarPageButton(currentPage = 998, pageCount = 1000, onClick = {}) }

        rule.onNodeWithText("999 / 1000", useUnmergedTree = true).assertTextNotCut()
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
