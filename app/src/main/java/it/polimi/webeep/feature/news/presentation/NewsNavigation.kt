package it.polimi.webeep.feature.news.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import it.polimi.webeep.core.ui.util.LocalNavAnimatedVisibilityScope
import it.polimi.webeep.navigation.CourseNews
import it.polimi.webeep.navigation.FileViewer

/** Back is dropped unless the entry is resumed; the route guards the targets of the rows the same way. */
fun NavGraphBuilder.newsDestination(onOpenCourse: (courseId: Int) -> Unit, onOpenViewer: (FileViewer) -> Unit, onBack: () -> Unit) {
    composable<CourseNews> {
        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
            NewsRoute(
                onOpenCourse = onOpenCourse,
                onOpenViewer = onOpenViewer,
                onBackClick = dropUnlessResumed(block = onBack)
            )
        }
    }
}
