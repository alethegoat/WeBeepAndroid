package it.polimi.webeep.feature.search.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import it.polimi.webeep.core.ui.util.LocalNavAnimatedVisibilityScope
import it.polimi.webeep.navigation.FileViewer
import it.polimi.webeep.navigation.Search

/** Back is dropped unless the entry is resumed; the route guards the targets of the rows the same way. */
fun NavGraphBuilder.searchDestination(onOpenCourse: (courseId: Int) -> Unit, onOpenViewer: (FileViewer) -> Unit, onBack: () -> Unit) {
    composable<Search> {
        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
            SearchRoute(
                onOpenCourse = onOpenCourse,
                onOpenViewer = onOpenViewer,
                onBackClick = dropUnlessResumed(block = onBack)
            )
        }
    }
}
