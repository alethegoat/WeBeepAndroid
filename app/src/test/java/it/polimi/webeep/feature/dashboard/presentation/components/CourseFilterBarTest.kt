package it.polimi.webeep.feature.dashboard.presentation.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.feature.dashboard.presentation.CourseFilter
import it.polimi.webeep.util.assertTextNotCut
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
class CourseFilterBarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var selected by mutableStateOf(CourseFilter.ACTIVE)
    private val chosen = mutableListOf<CourseFilter>()
    private val labels = listOf(R.string.filter_active, R.string.filter_past, R.string.filter_all)

    private fun show() = composeRule.setAppContent {
        CourseFilterBar(
            selected = selected,
            onSelect = {
                chosen += it
                selected = it
            }
        )
    }

    private fun chip(label: Int) = composeRule.onNodeWithText(string(label))

    @Test
    fun `the filters are a radio group with one of them selected`() {
        show()

        val group = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
        group.onChildren().assertCountEquals(labels.size)
        // A chip is drawn smaller than it can be touched: the row makes room for the whole target.
        group.assertHeightIsAtLeast(48.dp)
        labels.forEach { label ->
            chip(label)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
                .assertTouchHeightIsEqualTo(48.dp)
        }
        chip(R.string.filter_active).assertIsSelected()
        chip(R.string.filter_past).assertIsNotSelected()
        chip(R.string.filter_all).assertIsNotSelected()
    }

    @Test
    fun `tapping another filter selects it`() {
        show()

        chip(R.string.filter_past).performClick()

        assertEquals(listOf(CourseFilter.PAST), chosen)
        chip(R.string.filter_past).assertIsSelected()
        chip(R.string.filter_active).assertIsNotSelected()
    }

    @Test
    fun `tapping the selected filter does nothing`() {
        show()

        chip(R.string.filter_active).performClick()

        assertEquals(emptyList<CourseFilter>(), chosen)
        chip(R.string.filter_active).assertIsSelected()
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `with a font twice as large every label stays whole`() {
        composeRule.setAppContentAtFontScale(2f) {
            CourseFilterBar(selected = CourseFilter.ACTIVE, onSelect = {})
        }

        labels.forEach { label ->
            chip(label).assertIsDisplayed()
            composeRule.onNodeWithText(string(label), useUnmergedTree = true).assertTextNotCut()
        }
    }
}
