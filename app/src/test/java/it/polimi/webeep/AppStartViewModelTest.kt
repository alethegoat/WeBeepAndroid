package it.polimi.webeep

import app.cash.turbine.test
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.settings.domain.model.ThemePreference
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeSettingsRepository
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppStartViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settings = FakeSettingsRepository()

    private fun viewModel(repository: SettingsRepository = settings) = AppStartViewModel(repository) { 0L }

    /** Preferences that are never, or never successfully, read. */
    private fun themeFrom(source: Flow<ThemePreference>) = object : SettingsRepository by settings {
        override val themePreference = source
    }

    @Test
    fun `the stored preferences are there from the start`() = runTest(mainDispatcherRule.testDispatcher) {
        settings.themePreference.value = ThemePreference.DARK
        settings.dynamicColorPreference.value = true

        assertEquals(ThemeSettings(ThemePreference.DARK, dynamicColor = true), viewModel().themeSettings.value)
    }

    @Test
    fun `a change of preference is followed`() = runTest(mainDispatcherRule.testDispatcher) {
        viewModel().themeSettings.test {
            assertEquals(ThemeSettings(), awaitItem())

            settings.setThemePreference(ThemePreference.LIGHT)

            assertEquals(ThemeSettings(ThemePreference.LIGHT), awaitItem())
        }
    }

    @Test
    fun `preferences that are not read in time give way to the defaults`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel(themeFrom(flow { awaitCancellation() }))

        advanceTimeBy(SplashGate.MAX_HOLD_MILLIS)
        assertNull(viewModel.themeSettings.value)

        runCurrent()
        assertEquals(ThemeSettings(), viewModel.themeSettings.value)
    }

    @Test
    fun `preferences that cannot be read end the wait and give the defaults`() = runTest(mainDispatcherRule.testDispatcher) {
        val viewModel = viewModel(themeFrom(flow { throw IOException("unreadable") }))

        assertEquals(ThemeSettings(), viewModel.themeSettings.value)
        assertFalse(viewModel.splashGate.keepOnScreen)
    }

    @Test
    fun `reading the preferences alone does not let the splash go`() = runTest(mainDispatcherRule.testDispatcher) {
        // The gate waits for the screen to report that it has drawn with them.
        assertTrue(viewModel().splashGate.keepOnScreen)
    }
}
