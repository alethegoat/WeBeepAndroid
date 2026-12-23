package it.polimi.webeep.util

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.robolectric.shadows.ShadowSystemClock

/** Resolves a string resource the way the screen under test does, in whatever locale Robolectric runs. */
fun string(@StringRes id: Int, vararg args: Any): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

/** Resolves a plural resource whose only argument is [quantity]. */
fun plural(@PluralsRes id: Int, quantity: Int): String =
    InstrumentationRegistry.getInstrumentation().targetContext.resources.getQuantityString(id, quantity, quantity)

/** Hosts [content] in the app theme, fixed to light so the colors never depend on the test device. */
fun ComposeContentTestRule.setAppContent(content: @Composable () -> Unit) {
    // bouncyClickable ignores taps within 250 ms of the clock's zero, which Robolectric starts at.
    ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
    setContent {
        WeBeepTheme(darkTheme = false) { content() }
    }
}

/** Like [setAppContent], with the system font size multiplied by [fontScale]. */
fun ComposeContentTestRule.setAppContentAtFontScale(fontScale: Float, content: @Composable () -> Unit) = setAppContent {
    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale), content = content)
}

/**
 * The whole text of this node is on screen: its lines fit the room it was given and nothing around it
 * clips it. Text is only measured for real with Robolectric's native graphics.
 */
fun SemanticsNodeInteraction.assertTextNotCut() {
    val layouts = mutableListOf<TextLayoutResult>()
    performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
    val layout = layouts.single()
    // Not hasVisualOverflow: the layout this action returns can be wider than the node with nothing left out.
    assertFalse("Lines are missing", layout.didOverflowHeight)
    repeat(layout.lineCount) { line ->
        assertFalse("A line ends with an ellipsis", layout.isLineEllipsized(line))
        // The width of the line, not its right edge: centred lines are placed in that wider layout.
        assertTrue("A line is wider than its room", layout.getLineRight(line) - layout.getLineLeft(line) <= layout.size.width + 1f)
    }
    val node = fetchSemanticsNode()
    assertEquals("The text is clipped sideways", node.size.width.toFloat(), node.boundsInRoot.width, 1f)
    assertEquals("The text is clipped vertically", node.size.height.toFloat(), node.boundsInRoot.height, 1f)
}
