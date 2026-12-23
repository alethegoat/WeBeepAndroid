package it.polimi.webeep.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.EmptyStateView
import it.polimi.webeep.core.ui.components.StateIllustration
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.util.LocalReduceMotion
import kotlinx.serialization.Serializable

private const val LIST_PANE = "list"
private const val COURSE_PANE = "course"

/** What the pane of the course shows before one is chosen. Not private: the serializer is looked up by reflection. */
@Serializable
internal data object NoCourse

/**
 * The dashboard with room for a course: [courses] and the course [courseId] side by side as [layout] says or, without a layout,
 * one of the two. So a course chosen beside the list stays open, as it was, when the window shrinks; back then returns to
 * the list. [courses] gets the course to mark as chosen; [course] adds the destination of [CourseDetail], and is told how to go
 * back, or null while there is nothing to go back to.
 */
@Composable
internal fun CoursePanes(
    layout: PaneLayout?,
    courseId: Int?,
    onCourseClose: () -> Unit,
    course: NavGraphBuilder.(onBack: () -> (() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier,
    courses: @Composable (chosenCourseId: Int?) -> Unit
) {
    val panes = rememberSaveableStateHolder()
    val closeCourse = {
        panes.removeState(COURSE_PANE)
        onCourseClose()
    }
    BackHandler(enabled = layout == null && courseId != null, onBack = closeCourse)

    Row(modifier = modifier.fillMaxSize()) {
        if (layout != null || courseId == null) {
            panes.SaveableStateProvider(LIST_PANE) {
                Box(modifier = if (layout == null) Modifier.weight(1f) else Modifier.listPane(layout)) {
                    courses(courseId.takeIf { layout != null })
                }
            }
        }
        if (layout != null) PaneSeparator(layout)
        if (layout != null || courseId != null) {
            panes.SaveableStateProvider(COURSE_PANE) {
                CoursePane(
                    courseId = courseId,
                    onBack = closeCourse.takeIf { layout == null },
                    course = course,
                    modifier = Modifier
                        .weight(1f)
                        .then(if (layout == null) Modifier else Modifier.consumeWindowInsets(insetsAt(WindowInsetsSides.Start)))
                )
            }
        }
    }
}

// The side bars and the camera are at the edges of the window, not where the panes meet.
@Composable
private fun insetsAt(side: WindowInsetsSides) = WindowInsets.safeDrawing.only(side)

@Composable
private fun Modifier.listPane(layout: PaneLayout) = width(layout.listWidth).consumeWindowInsets(insetsAt(WindowInsetsSides.End))

@Composable
private fun PaneSeparator(layout: PaneLayout) {
    if (layout.gap > 0.dp) {
        Spacer(modifier = Modifier.width(layout.gap))
    } else {
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * The course [courseId], or the invitation to choose one. A graph of its own, so that each course has its ViewModel, with the
 * route it reads its id from, and loses it when another takes its place.
 */
@Composable
private fun CoursePane(
    courseId: Int?,
    onBack: (() -> Unit)?,
    course: NavGraphBuilder.(onBack: () -> (() -> Unit)?) -> Unit,
    modifier: Modifier = Modifier
) {
    val controller = rememberNavController()
    val currentOnBack by rememberUpdatedState(onBack)
    val reduceMotion = LocalReduceMotion.current
    NavHost(
        navController = controller,
        startDestination = NoCourse,
        enterTransition = { fadeIn(WeBeepMotion.enter(reduceMotion = reduceMotion)) },
        exitTransition = { fadeOut(WeBeepMotion.exit(reduceMotion = reduceMotion)) },
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.background)
    ) {
        composable<NoCourse> {
            EmptyStateView(
                illustration = StateIllustration.NoCourses,
                title = stringResource(R.string.pane_no_course_title),
                subtitle = stringResource(R.string.pane_no_course_subtitle)
            )
        }
        course { currentOnBack }
    }
    LaunchedEffect(controller, courseId) { controller.showOnly(courseId) }
}

/** Replaces what is shown, so that there is never anything to go back to in the pane. */
private fun NavController.showOnly(courseId: Int?) {
    val shown = currentBackStackEntry?.takeIf { it.destination.hasRoute<CourseDetail>() }?.toRoute<CourseDetail>()?.courseId
    if (shown == courseId) return
    val route: Any = courseId?.let(::CourseDetail) ?: NoCourse
    navigate(route) { popUpTo(graph.id) { inclusive = true } }
}
