package it.polimi.webeep.feature.auth.presentation

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.util.setAppContent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LoginRouteTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `back leaves the screen only while no login is being completed`() {
        val state = MutableStateFlow<LoginUiState>(LoginUiState.Loading)
        val viewModel = mockk<LoginViewModel>(relaxed = true)
        every { viewModel.uiState } returns state
        every { viewModel.effects } returns emptyFlow()
        var left = 0
        compose.setAppContent {
            // Stands for the navigation host, which pops the screen.
            BackHandler { left++ }
            LoginRoute(onLoggedIn = {}, viewModel = viewModel)
        }

        pressBack()
        assertEquals("Leaving now would drop what follows the saved session", 0, left)

        state.value = LoginUiState.Idle
        pressBack()
        assertEquals(1, left)
    }

    private fun pressBack() {
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }
}
