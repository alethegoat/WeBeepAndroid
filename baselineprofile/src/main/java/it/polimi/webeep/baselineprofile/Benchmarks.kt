package it.polimi.webeep.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val STARTUP_ITERATIONS = 10
private const val SCROLL_ITERATIONS = 5

/** What the baseline profile is compared against: nothing compiled ahead of time, and only the profile. */
private val withoutProfile = CompilationMode.None()
private val withProfile = CompilationMode.Partial(BaselineProfileMode.Require)

/** Cold start up to the login screen. On an emulator the figures are only good for comparing the two modes. */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun coldStartWithoutProfile() = coldStart(withoutProfile)

    @Test
    fun coldStartWithProfile() = coldStart(withProfile)

    private fun coldStart(mode: CompilationMode) = rule.measureRepeated(
        packageName = targetAppId,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = STARTUP_ITERATIONS
    ) {
        startToLogin()
    }
}

/** Frame times while the dashboard is scrolled. */
@RunWith(AndroidJUnit4::class)
class DashboardScrollBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun scrollWithoutProfile() = scroll(withoutProfile)

    @Test
    fun scrollWithProfile() = scroll(withProfile)

    private fun scroll(mode: CompilationMode) = rule.measureRepeated(
        packageName = targetAppId,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = mode,
        iterations = SCROLL_ITERATIONS,
        setupBlock = {
            killProcess()
            startDashboard()
        }
    ) {
        scrollDashboard()
    }
}
