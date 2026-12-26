package it.polimi.webeep.navigation

import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import it.polimi.webeep.core.datastore.SessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NavigationActionsTest {

    private fun TestNavHostController.stack() = currentBackStack.value
        .filter { it.destination.route != null && it.destination !is androidx.navigation.NavGraph }

    @Test
    fun `navigateToLogin clears the whole back stack`() {
        val controller = NavTestSupport.newController(Dashboard)
        controller.navigate(CourseDetail(3))
        controller.navigate(FileViewer("https://x/f.pdf", "f"))

        controller.navigateToLogin()

        assertTrue(controller.currentDestination!!.hasRoute<Login>())
        assertEquals(1, controller.stack().size)
        assertFalse(controller.popBackStack())
    }

    @Test
    fun `navigateToLogin is a no-op when login is already shown`() {
        val controller = NavTestSupport.newController(Login)
        val before = controller.currentBackStackEntry

        controller.navigateToLogin()

        assertTrue(controller.currentDestination!!.hasRoute<Login>())
        assertEquals(before, controller.currentBackStackEntry)
        assertEquals(1, controller.stack().size)
    }

    @Test
    fun `a login callback keeps the screens underneath only while the session is expired`() {
        mapOf(SessionState.EXPIRED to 2, SessionState.LOGGED_OUT to 1).forEach { (state, screens) ->
            val controller = NavTestSupport.newController(Dashboard)

            controller.navigateToLoginFor(state)

            assertTrue(controller.currentDestination!!.hasRoute<Login>())
            assertEquals(state.name, screens, controller.stack().size)
        }
    }

    @Test
    fun `a login callback nobody asked for leaves an active session where it is`() {
        val controller = NavTestSupport.newController(Dashboard)
        controller.navigate(CourseDetail(3))

        controller.navigateToLoginFor(SessionState.ACTIVE)

        assertEquals(3, controller.currentBackStackEntry!!.toRoute<CourseDetail>().courseId)
    }

    @Test
    fun `navigateToLoginOnTop keeps the screens underneath`() {
        val controller = NavTestSupport.newController(Dashboard)
        controller.navigate(CourseDetail(3))

        controller.navigateToLoginOnTop()

        assertTrue(controller.currentDestination!!.hasRoute<Login>())
        assertTrue(controller.popBackStack())
        assertEquals(3, controller.currentBackStackEntry!!.toRoute<CourseDetail>().courseId)
    }

    @Test
    fun `navigateToLoginOnTop is a no-op when login is already shown`() {
        val controller = NavTestSupport.newController(Dashboard)
        controller.navigateToLoginOnTop()
        val before = controller.currentBackStackEntry

        controller.navigateToLoginOnTop()

        assertEquals(before, controller.currentBackStackEntry)
        assertEquals(2, controller.stack().size)
    }

    @Test
    fun `navigateToDashboard replaces login so back never returns to it`() {
        val controller = NavTestSupport.newController(Login)

        controller.navigateToDashboard()

        assertTrue(controller.currentDestination!!.hasRoute<Dashboard>())
        assertEquals(1, controller.stack().size)
        assertFalse(controller.stack().any { it.destination.hasRoute<Login>() })
    }

    @Test
    fun `course detail keeps its id argument and back returns to the dashboard`() {
        val controller = NavTestSupport.newController(Dashboard)

        controller.navigate(CourseDetail(42))

        assertEquals(42, controller.currentBackStackEntry!!.toRoute<CourseDetail>().courseId)
        controller.navigateUp()
        assertTrue(controller.currentDestination!!.hasRoute<Dashboard>())
    }

    @Test
    fun `the search gets the query as typed, whatever is in it`() {
        val controller = NavTestSupport.newController(Dashboard)

        listOf("", "a/b & c?d=100% #1 è").forEach { query ->
            controller.navigate(Search(query))

            assertEquals(Search(query), controller.currentBackStackEntry!!.toRoute<Search>())
        }
    }
}
