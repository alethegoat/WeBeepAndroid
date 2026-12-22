package it.polimi.webeep

import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.navigation.CourseDetail
import it.polimi.webeep.navigation.Dashboard
import it.polimi.webeep.navigation.FileViewer
import it.polimi.webeep.navigation.Login
import it.polimi.webeep.navigation.NavTestSupport
import it.polimi.webeep.navigation.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeBeepAppTest {

    @Test
    fun `a restored logged-in start without a session means the session ended while away`() {
        assertTrue(sessionEndedWhileAway(restoredStartLoggedIn = true, state = SessionState.LOGGED_OUT))
    }

    @Test
    fun `an active or expired session is not reported as ended`() {
        assertFalse(sessionEndedWhileAway(restoredStartLoggedIn = true, state = SessionState.ACTIVE))
        assertFalse(sessionEndedWhileAway(restoredStartLoggedIn = true, state = SessionState.EXPIRED))
    }

    @Test
    fun `a cold start or a start at login is not reported as ended`() {
        assertFalse(sessionEndedWhileAway(restoredStartLoggedIn = null, state = SessionState.LOGGED_OUT))
        assertFalse(sessionEndedWhileAway(restoredStartLoggedIn = false, state = SessionState.LOGGED_OUT))
    }

    @Test
    fun `an expired session starts at the dashboard even with a login to complete`() {
        assertTrue(startsAtDashboard(SessionState.EXPIRED, startAtLogin = true))
        assertTrue(startsAtDashboard(SessionState.EXPIRED, startAtLogin = false))
    }

    @Test
    fun `other sessions start at the dashboard only when active and with no login to complete`() {
        assertTrue(startsAtDashboard(SessionState.ACTIVE, startAtLogin = false))
        assertFalse(startsAtDashboard(SessionState.ACTIVE, startAtLogin = true))
        assertFalse(startsAtDashboard(SessionState.LOGGED_OUT, startAtLogin = false))
        assertFalse(startsAtDashboard(SessionState.LOGGED_OUT, startAtLogin = true))
    }

    @Test
    fun `the banner shows over the dashboard, a course and settings while expired`() {
        listOf<Any>(Dashboard, CourseDetail(1), Settings).forEach { route ->
            assertTrue(route.toString(), bannerOn(route, SessionState.EXPIRED))
        }
    }

    @Test
    fun `the banner never shows over login or the file viewer`() {
        assertFalse(bannerOn(Login, SessionState.EXPIRED))
        assertFalse(bannerOn(FileViewer("https://x/f.pdf", "f"), SessionState.EXPIRED))
    }

    @Test
    fun `the banner is hidden without an expired session or a destination`() {
        assertFalse(bannerOn(Dashboard, SessionState.ACTIVE))
        assertFalse(bannerOn(Dashboard, SessionState.LOGGED_OUT))
        assertEquals(false, showsSessionExpiredBanner(SessionState.EXPIRED, destination = null))
    }

    private fun bannerOn(route: Any, state: SessionState) =
        showsSessionExpiredBanner(state, NavTestSupport.newController(route).currentDestination)
}
