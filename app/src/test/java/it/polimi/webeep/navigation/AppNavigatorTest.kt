package it.polimi.webeep.navigation

import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppNavigatorTest {

    private val controller = NavTestSupport.newController(Dashboard, ViewModelStore())
    private val navigator = AppNavigator(controller)
    private val dashboard: NavBackStackEntry = controller.currentBackStackEntry!!
    private val inPane get() = dashboard.savedStateHandle.courseInPane().value
    private val current get() = controller.currentBackStackEntry!!

    @Test
    fun `with one pane a course opens over the dashboard`() {
        navigator.openCourse(3)

        assertEquals(CourseDetail(3), current.toRoute<CourseDetail>())
        assertNull(inPane)
    }

    @Test
    fun `with two panes a course opens beside the list, in place of the one before`() {
        navigator.hasTwoPanes = true

        navigator.openCourse(3)
        navigator.openCourse(4)

        assertEquals(dashboard, current)
        assertEquals(4, inPane)
    }

    @Test
    fun `a course found in the search opens over it, so that back returns to the results`() {
        navigator.hasTwoPanes = true
        controller.navigate(Search("quiz"))

        navigator.openCourse(3)
        navigator.moveCourseIntoPane()

        assertEquals(CourseDetail(3), current.toRoute<CourseDetail>())
        controller.popBackStack()
        assertTrue(current.destination.hasRoute<Search>())
    }

    @Test
    fun `when the window grows the open course moves beside the list`() {
        navigator.openCourse(3)

        navigator.moveCourseIntoPane()

        assertEquals(dashboard, current)
        assertEquals(3, inPane)
    }

    @Test
    fun `when the window grows any other screen stays`() {
        controller.navigate(Settings)

        navigator.moveCourseIntoPane()

        assertTrue(current.destination.hasRoute<Settings>())
        assertNull(inPane)
    }

    @Test
    fun `closing the course leaves the list alone`() {
        navigator.hasTwoPanes = true
        navigator.openCourse(3)

        dashboard.savedStateHandle.closeCourseInPane()

        assertNull(inPane)
    }
}
