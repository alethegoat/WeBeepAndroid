package it.polimi.webeep.baselineprofile

import android.content.Intent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

private const val TIMEOUT_MILLIS = 15_000L

/** Flings do not all travel the same distance: enough more of them to be sure to be back at the top. */
private const val MAX_FLINGS_TO_TOP = 6

/** Swipes keep clear of the edges, where they would be taken as system gestures. */
private const val EDGE_MARGIN_DIVISOR = 5

/** And of the top bar, which lies over the list and takes a swipe that starts on it. */
private const val TOP_MARGIN_DIVISOR = 4

/** The sign-in button, in the two languages of the app. */
private val loginButton = Pattern.compile("Login with SSO|Accedi con SSO")

private const val PROFILING_ACTIVITY = "it.polimi.webeep.profiling.ProfilingActivity"

/** The first course of the invented list; see `ProfilingData` in the app. */
private const val FIRST_COURSE = "Mathematical Analysis 1"
private const val FIRST_SECTION = "Week 1"

/** The application under test, as the build passes it in. */
internal val targetAppId: String
    get() = checkNotNull(InstrumentationRegistry.getArguments().getString("targetAppId")) { "targetAppId not passed to the tests" }

/** Cold start of a fresh install, up to the login screen. */
internal fun MacrobenchmarkScope.startToLogin() {
    pressHome()
    startActivityAndWait()
    check(device.wait(Until.hasObject(By.text(loginButton)), TIMEOUT_MILLIS)) { "The login screen did not show" }
}

/** Opens the dashboard with invented courses. */
internal fun MacrobenchmarkScope.startDashboard() {
    startActivityAndWait(Intent().setClassName(packageName, PROFILING_ACTIVITY))
    check(device.wait(Until.hasObject(By.textContains(FIRST_COURSE)), TIMEOUT_MILLIS)) { "The dashboard did not show" }
}

internal fun MacrobenchmarkScope.scrollDashboard() = flingDownAndUp()

/** From the dashboard: scrolls to the top, opens a course, scrolls it and comes back. */
internal fun MacrobenchmarkScope.openAndScrollCourse() {
    openCourse()
    flingDownAndUp()
    leaveCourse()
}

/** Opens the first course and waits for its materials. */
internal fun MacrobenchmarkScope.openCourse() {
    var flings = 0
    while (!device.hasObject(By.textContains(FIRST_COURSE)) && flings++ < MAX_FLINGS_TO_TOP) {
        list().fling(Direction.UP)
        device.waitForIdle()
    }
    checkNotNull(device.wait(Until.findObject(By.textContains(FIRST_COURSE)), TIMEOUT_MILLIS)) { "No course to open" }.click()
    check(device.wait(Until.hasObject(By.text(FIRST_SECTION)), TIMEOUT_MILLIS)) { "The course did not open" }
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.leaveCourse() {
    device.pressBack()
    check(device.wait(Until.hasObject(By.textContains(FIRST_COURSE)), TIMEOUT_MILLIS)) { "The dashboard did not come back" }
    device.waitForIdle()
}

private fun MacrobenchmarkScope.flingDownAndUp() {
    device.waitForIdle()
    // Found again for each gesture: a scroll can recompose the list and leave the old handle stale.
    repeat(2) {
        list().fling(Direction.DOWN)
        device.waitForIdle()
    }
    repeat(2) {
        list().fling(Direction.UP)
        device.waitForIdle()
    }
}

/** The list of the screen: the tallest thing that scrolls. */
private fun MacrobenchmarkScope.list(): UiObject2 {
    val list = checkNotNull(device.findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.height() }) { "Nothing to scroll" }
    val side = device.displayWidth / EDGE_MARGIN_DIVISOR
    list.setGestureMargins(side, device.displayHeight / TOP_MARGIN_DIVISOR, side, device.displayHeight / EDGE_MARGIN_DIVISOR)
    return list
}
