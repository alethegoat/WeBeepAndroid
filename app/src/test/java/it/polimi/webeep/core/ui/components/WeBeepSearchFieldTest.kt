package it.polimi.webeep.core.ui.components

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.util.assertTextNotCut
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The course screen shares the field with the dashboard, and its placeholder is the longer one. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeBeepSearchFieldTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun assertFitsAtDoubleFontSize(value: String, shown: String, placeholder: String) {
        composeRule.setAppContentAtFontScale(2f) {
            WeBeepSearchField(value = value, onValueChange = {}, placeholder = placeholder)
        }
        val text = composeRule.onNodeWithText(shown, useUnmergedTree = true)
        val field = composeRule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        val line = text.getUnclippedBoundsInRoot()

        assertTrue(field.top <= line.top && field.bottom >= line.bottom)
    }

    @Test
    fun `with a font twice as large the placeholder of the materials is not cut`() {
        val placeholder = string(R.string.search_materials_placeholder)

        assertFitsAtDoubleFontSize(value = "", shown = placeholder, placeholder = placeholder)
        composeRule.onNodeWithText(placeholder, useUnmergedTree = true).assertTextNotCut()
    }

    @Test
    fun `with a font twice as large the typed text stays inside the field`() {
        assertFitsAtDoubleFontSize(value = "reti", shown = "reti", placeholder = string(R.string.search_materials_placeholder))
    }
}
