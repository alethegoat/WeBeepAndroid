package it.polimi.webeep.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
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
     * the search or the news it is always over them, so that back returns to the results. A course already open stays where it is
     * when the window grows: moved beside the list it would be a new screen, without its open folders and its position.
     */
    fun openCourse(courseId: Int) {
        val entry = controller.currentBackStackEntry
        if (hasTwoPanes && entry?.destination?.hasRoute<Dashboard>() == true) {
            entry.savedStateHandle[COURSE_IN_PANE] = courseId
        } else {
            controller.navigate(CourseDetail(courseId))
        }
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
