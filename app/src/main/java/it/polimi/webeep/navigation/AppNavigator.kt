package it.polimi.webeep.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.StateFlow

/** Key, in the saved state of the dashboard's entry, of the course open beside the list. */
private const val COURSE_IN_PANE = "courseInPane"

/** The app's [controller], and the choice of where a course opens. */
@Stable
class AppNavigator(val controller: NavHostController) {

    /** Whether the dashboard has room for a course beside its list; kept up to date by the graph. */
    internal var hasTwoPanes = false

    /**
     * Opens a course: beside the list if that is the screen shown and there is room, over the current screen otherwise. From
     * the search or the news it is always over them, so that back returns to the results.
     */
    fun openCourse(courseId: Int) {
        val entry = controller.currentBackStackEntry
        if (hasTwoPanes && entry?.destination?.hasRoute<Dashboard>() == true) {
            entry.savedStateHandle[COURSE_IN_PANE] = courseId
        } else {
            controller.navigate(CourseDetail(courseId))
        }
    }

    /** After the window has grown: a course opened over the dashboard takes its place beside the list. */
    internal fun moveCourseIntoPane() {
        val course = controller.currentBackStackEntry?.takeIf { it.destination.hasRoute<CourseDetail>() } ?: return
        val dashboard = controller.previousBackStackEntry?.takeIf { it.destination.hasRoute<Dashboard>() } ?: return
        dashboard.savedStateHandle[COURSE_IN_PANE] = course.toRoute<CourseDetail>().courseId
        controller.popBackStack()
    }
}

/** An [AppNavigator] whose back stack survives recreation. */
@Composable
fun rememberAppNavigator(): AppNavigator {
    val controller = rememberNavController()
    return remember(controller) { AppNavigator(controller) }
}

/** The course open beside the list, from the saved state of the dashboard's entry; null when none was chosen. */
internal fun SavedStateHandle.courseInPane(): StateFlow<Int?> = getStateFlow(COURSE_IN_PANE, null)

/** Closes the course open beside the list. */
internal fun SavedStateHandle.closeCourseInPane() {
    this[COURSE_IN_PANE] = null
}
