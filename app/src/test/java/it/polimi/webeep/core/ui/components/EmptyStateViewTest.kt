package it.polimi.webeep.core.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import it.polimi.webeep.util.setAppContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h480dp")
class EmptyStateViewTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `with large text everything of an illustrated state can be reached`() {
        var taps = 0
        rule.setAppContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                EmptyStateView(
                    illustration = StateIllustration.Offline,
                    title = TITLE,
                    subtitle = SUBTITLE,
                    actionLabel = ACTION,
                    onAction = { taps++ }
                )
            }
        }

        rule.onNodeWithText(TITLE).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(SUBTITLE).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(ACTION).performScrollTo().assertIsDisplayed().performClick()

        assertEquals(1, taps)
    }

    @Test
    fun `every illustration draws`() {
        rule.setAppContent {
            StateIllustration.entries.forEach { StateIllustrationArt(it) }
        }

        rule.waitForIdle()
    }

    private companion object {
        const val TITLE = "Impossibile caricare i corsi"
        const val SUBTITLE = "Controlla la connessione a Internet e riprova tra qualche istante, i dati salvati restano sul dispositivo."
        const val ACTION = "Riprova"
    }
}
