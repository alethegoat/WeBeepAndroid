package it.polimi.webeep.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records what the app runs on its main journeys; the result is compiled ahead of time on users' devices. Run it with
 * `:app:generateBaselineProfile`, after the screens of these journeys or their libraries changed.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    /** Also the startup profile, which orders the code in the dex files. */
    @Test
    fun startup() = rule.collect(packageName = targetAppId, includeInStartupProfile = true) {
        startToLogin()
    }

    @Test
    fun dashboardAndCourse() = rule.collect(packageName = targetAppId) {
        pressHome()
        startDashboard()
        scrollDashboard()
        openAndScrollCourse()
    }
}
