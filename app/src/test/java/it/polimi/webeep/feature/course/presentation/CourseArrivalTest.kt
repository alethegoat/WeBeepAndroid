package it.polimi.webeep.feature.course.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.core.ui.util.LocalNavAnimatedVisibilityScope
import it.polimi.webeep.util.setAppContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

private const val TRANSITION_MS = 350
private const val SECTION = "Lecture notes"

/** The course screen while the navigation brings it in and takes it away. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h1600dp")
class CourseArrivalTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val visible = MutableTransitionState(false)
    private var state by mutableStateOf(previewCourseState(CourseDetailContent.Loading))
    private val loaded = previewCourseState(CourseDetailContent.Content(previewList()))

    private fun enter() {
        composeRule.mainClock.autoAdvance = false
        visible.targetState = true
        composeRule.setAppContent {
            AnimatedVisibility(visibleState = visible, enter = fadeIn(tween(TRANSITION_MS)), exit = fadeOut(tween(TRANSITION_MS))) {
                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                    CourseDetailScreen(state = state, onAction = {}, onBackClick = {})
                }
            }
        }
    }

    private fun advance(millis: Int) = composeRule.mainClock.advanceTimeBy(millis.toLong())

    @Test
    fun `materials that land while the screen moves in wait for it to stop`() {
        enter()
        advance(TRANSITION_MS / 4)
        composeRule.runOnUiThread { state = loaded }
        advance(TRANSITION_MS / 4)

        composeRule.onNodeWithText(SECTION).assertDoesNotExist()

        advance(TRANSITION_MS * 2)

        composeRule.onNodeWithText(SECTION).assertIsDisplayed()
    }

    @Test
    fun `materials that are already there show from the first frame`() {
        state = loaded
        enter()
        advance(TRANSITION_MS / 4)

        composeRule.onNodeWithText(SECTION).assertIsDisplayed()
    }

    @Test
    fun `materials stay while the screen moves out`() {
        enter()
        composeRule.runOnUiThread { state = loaded }
        advance(TRANSITION_MS * 3)
        composeRule.runOnUiThread { visible.targetState = false }
        advance(TRANSITION_MS / 2)

        composeRule.onNodeWithText(SECTION).assertIsDisplayed()
    }
}
