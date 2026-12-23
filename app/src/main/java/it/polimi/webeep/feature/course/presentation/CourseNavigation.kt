package it.polimi.webeep.feature.course.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import it.polimi.webeep.core.ui.util.LocalNavAnimatedVisibilityScope
import it.polimi.webeep.navigation.CourseDetail
import it.polimi.webeep.navigation.FileViewer

/**
 * The course beside the list of the dashboard. It has no part in the transform from the card, which stays on screen. [onBack] is
 * read at each composition, and gives null while there is nothing to go back to.
 */
fun NavGraphBuilder.coursePaneDestination(onOpenViewer: (FileViewer) -> Unit, onBack: () -> (() -> Unit)?) {
    composable<CourseDetail> {
        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides null) {
            CourseDetailRoute(
                onOpenViewer = onOpenViewer,
                onBackClick = onBack()?.let { dropUnlessResumed(block = it) }
            )
        }
    }
}

/** Back is dropped unless the entry is resumed; the route guards its own open-file targets the same way. */
fun NavGraphBuilder.courseDestination(onOpenViewer: (FileViewer) -> Unit, onBack: () -> Unit) {
    composable<CourseDetail> {
        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
            CourseDetailRoute(
                onOpenViewer = onOpenViewer,
                onBackClick = dropUnlessResumed(block = onBack)
            )
        }
    }
}
