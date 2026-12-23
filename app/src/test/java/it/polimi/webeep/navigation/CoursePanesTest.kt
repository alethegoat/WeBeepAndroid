package it.polimi.webeep.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import it.polimi.webeep.R
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.string
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h800dp-land")
class CoursePanesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var layout by mutableStateOf<PaneLayout?>(PaneLayout(400.dp))
    private var courseId by mutableStateOf<Int?>(null)
    private lateinit var back: androidx.activity.OnBackPressedDispatcher

    /** The list and the course both count taps, to tell a screen that is still the same from a new one. */
    @Before
    fun show() = composeRule.setAppContent {
        back = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
        CoursePanes(
            layout = layout,
            courseId = courseId,
            onCourseClose = { courseId = null },
            course = { onBack ->
                composable<CourseDetail> { entry ->
                    val id = entry.toRoute<CourseDetail>().courseId
                    var taps by rememberSaveable { mutableIntStateOf(0) }
                    Row {
                        TextButton(onClick = { taps++ }) { Text("course $id, $taps taps") }
                        onBack()?.let { close -> TextButton(onClick = close) { Text("back") } }
                    }
                }
            }
        ) { chosen ->
            var taps by rememberSaveable { mutableIntStateOf(0) }
            Column {
                TextButton(onClick = { taps++ }) { Text("list, $taps taps, chosen $chosen") }
                TextButton(onClick = { courseId = 1 }) { Text("open 1") }
                TextButton(onClick = { courseId = 2 }) { Text("open 2") }
            }
        }
    }

    private fun node(text: String) = composeRule.onNodeWithText(text)

    @Test
    fun `beside the list there is an invitation, then the chosen course`() {
        node(string(R.string.pane_no_course_title)).assertIsDisplayed()

        node("open 1").performClick()

        node("list, 0 taps, chosen 1").assertIsDisplayed()
        node("course 1, 0 taps").assertIsDisplayed()
        node("back").assertDoesNotExist()
        node(string(R.string.pane_no_course_title)).assertDoesNotExist()
    }

    @Test
    fun `another course takes the place of the first, and back is left to the system`() {
        node("open 1").performClick()
        node("open 2").performClick()

        node("course 2, 0 taps").assertIsDisplayed()
        node("course 1, 0 taps").assertDoesNotExist()
        composeRule.runOnIdle { assertFalse(back.hasEnabledCallbacks()) }
    }

    @Test
    fun `the course stays as it was when the window shrinks and grows`() {
        node("list, 0 taps, chosen null").performClick()
        node("open 1").performClick()
        node("course 1, 0 taps").performClick()

        layout = null
        node("course 1, 1 taps").assertIsDisplayed()
        node("open 1").assertDoesNotExist()

        layout = PaneLayout(400.dp)
        node("course 1, 1 taps").assertIsDisplayed()
        node("list, 1 taps, chosen 1").assertIsDisplayed()
    }

    @Test
    fun `with one pane both backs return to the list as it was`() {
        layout = null
        listOf<() -> Unit>(
            { composeRule.runOnIdle { back.onBackPressed() } },
            { node("back").performClick() }
        ).forEachIndexed { index, goBack ->
            node("list, $index taps, chosen null").performClick()
            node("open 1").performClick()
            node("course 1, 0 taps").assertIsDisplayed().performClick()

            goBack()

            node("course 1, 1 taps").assertDoesNotExist()
            node("list, ${index + 1} taps, chosen null").assertIsDisplayed()
        }
    }

    @Test
    fun `nothing is drawn under the hinge`() {
        layout = PaneLayout(400.dp, gap = 40.dp)
        node("open 1").performClick()

        assertEquals(440.dp.value, node("course 1, 0 taps").getUnclippedBoundsInRoot().left.value, 1f)
        assertTrue(node("open 1").getUnclippedBoundsInRoot().right <= 400.dp)
    }
}
