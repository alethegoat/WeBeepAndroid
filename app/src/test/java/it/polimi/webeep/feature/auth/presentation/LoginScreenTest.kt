package it.polimi.webeep.feature.auth.presentation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.showErrorSnackbar
import it.polimi.webeep.util.assertTextNotCut
import it.polimi.webeep.util.setAppContent
import it.polimi.webeep.util.setAppContentAtFontScale
import it.polimi.webeep.util.string
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
class LoginScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var loginClicks = 0
    private var browserClicks = 0
    private val snackbarHostState = SnackbarHostState()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun show(state: LoginUiState) {
        composeRule.setAppContent {
            LoginScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                onLoginClick = { loginClicks++ },
                onOpenInBrowserClick = { browserClicks++ }
            )
        }
    }

    @Test
    fun `idle shows the SSO button and the subtitle`() {
        show(LoginUiState.Idle())

        composeRule.onNodeWithText(string(R.string.login_sso_button)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.login_subtitle)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.login_disclaimer)).assertIsDisplayed()
    }

    @Test
    fun `clicking the SSO button calls onLoginClick`() {
        show(LoginUiState.Idle())

        composeRule.onNodeWithText(string(R.string.login_sso_button)).performClick()

        assertEquals(1, loginClicks)
    }

    @Test
    fun `loading swaps the SSO button for a spinner`() {
        show(LoginUiState.Loading)

        composeRule.onNodeWithText(string(R.string.login_sso_button)).assertDoesNotExist()
        composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
    }

    @Test
    fun `the browser is offered only after a tab closed without an answer`() {
        var state by mutableStateOf<LoginUiState>(LoginUiState.Idle())
        composeRule.setAppContent {
            LoginScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                onLoginClick = {},
                onOpenInBrowserClick = { browserClicks++ }
            )
        }
        val offer = composeRule.onNodeWithText(string(R.string.login_open_in_browser))
        offer.assertDoesNotExist()

        state = LoginUiState.Idle(offerBrowser = true)
        offer.performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, browserClicks)

        state = LoginUiState.Loading
        offer.assertDoesNotExist()
    }

    @Test
    fun `while loading the button says so, is disabled and takes no press`() {
        show(LoginUiState.Loading)

        val button = composeRule.onNode(hasStateDescription(string(R.string.login_loading)))
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).assertIsNotEnabled()
        button.performClick()

        assertEquals(0, loginClicks)
    }

    @Test
    fun `the app name is a heading and the logo is not read out`() {
        show(LoginUiState.Idle())

        composeRule.onNodeWithText(string(R.string.app_name)).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithContentDescription(string(R.string.app_name)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `at twice the font size nothing is cut in portrait`() = assertReadableAtTwiceTheFontSize()

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `at twice the font size nothing is cut in landscape`() = assertReadableAtTwiceTheFontSize()

    private fun assertReadableAtTwiceTheFontSize() {
        composeRule.setAppContentAtFontScale(2f) {
            LoginScreen(
                state = LoginUiState.Idle(offerBrowser = true),
                snackbarHostState = snackbarHostState,
                onLoginClick = {},
                onOpenInBrowserClick = {}
            )
        }

        listOf(R.string.app_name, R.string.login_sso_button, R.string.login_open_in_browser).forEach { text ->
            val node = composeRule.onNodeWithText(string(text), useUnmergedTree = true)
            node.performScrollTo().assertIsDisplayed()
            node.assertTextNotCut()
        }
    }

    @Test
    fun `a message shown through the host appears with its retry action`() {
        show(LoginUiState.Idle())

        composeRule.runOnUiThread {
            scope.launch { showErrorSnackbar(snackbarHostState, message = "Token non valido", actionLabel = "Riprova") }
        }

        composeRule.onNodeWithText("Token non valido").assertIsDisplayed()
        composeRule.onNodeWithText("Riprova").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.cd_dismiss)).assertIsDisplayed()
    }
}
