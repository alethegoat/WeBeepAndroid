package it.polimi.webeep.feature.search.presentation

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.core.ui.util.ObserveEffects
import it.polimi.webeep.navigation.FileViewer
import it.polimi.webeep.navigation.dropUnlessResumedWith

/** Stateful entry of the search: performs the one-shot effects (course, file viewer, Custom Tab). */
@Composable
fun SearchRoute(
    onOpenCourse: (courseId: Int) -> Unit,
    onOpenViewer: (FileViewer) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Effects arrive after the tap: drop them unless still resumed, so a double tap opens one target.
    val openLink = dropUnlessResumedWith<String> { url -> CustomTabsIntent.Builder().build().launchUrl(context, url.toUri()) }
    val openViewer = dropUnlessResumedWith(onOpenViewer)
    val openCourse = dropUnlessResumedWith(onOpenCourse)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is SearchEffect.OpenCourse -> openCourse(effect.courseId)
            is SearchEffect.OpenViewer -> openViewer(effect.route)
            is SearchEffect.OpenLink -> openLink(effect.url)
        }
    }

    SearchScreen(
        // The text field reads the synchronous query; everything else comes from the flow.
        state = state.copy(query = viewModel.query),
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        modifier = modifier
    )
}
