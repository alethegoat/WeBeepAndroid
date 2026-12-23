package it.polimi.webeep.feature.dashboard.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import it.polimi.webeep.core.ui.util.LocalNavAnimatedVisibilityScope
import it.polimi.webeep.navigation.Dashboard
import it.polimi.webeep.navigation.dropUnlessResumedWith

/**
 * Callbacks are dropped unless the entry is resumed, so taps during a transition do not stack screens. [panes] lays out the
 * dashboard it is given, with whatever goes beside it, and says which course is open there.
 */
fun NavGraphBuilder.dashboardDestination(
    onOpenCourse: (courseId: Int) -> Unit,
    onOpenNews: () -> Unit,
    onOpenDeadlines: () -> Unit,
    onOpenSearch: (query: String) -> Unit,
    onOpenSettings: () -> Unit,
    panes: @Composable (entry: NavBackStackEntry, courses: @Composable (chosenCourseId: Int?) -> Unit) -> Unit
) {
    composable<Dashboard> { entry ->
        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
            panes(entry) { chosenCourseId ->
                DashboardRoute(
                    onCourseClick = dropUnlessResumedWith(onOpenCourse),
                    onNewsClick = dropUnlessResumed(block = onOpenNews),
                    onDeadlinesClick = dropUnlessResumed(block = onOpenDeadlines),
                    onSearchClick = dropUnlessResumedWith(onOpenSearch),
                    onSettingsClick = dropUnlessResumed(block = onOpenSettings),
                    chosenCourseId = chosenCourseId
                )
            }
        }
    }
}
