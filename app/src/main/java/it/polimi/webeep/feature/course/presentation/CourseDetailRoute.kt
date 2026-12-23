package it.polimi.webeep.feature.course.presentation

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.WeBeepSnackbarVisuals
import it.polimi.webeep.core.ui.util.ObserveEffects
import it.polimi.webeep.core.ui.util.canOpenWithExternalApp
import it.polimi.webeep.core.ui.util.openWithExternalApp
import it.polimi.webeep.navigation.FileViewer
import it.polimi.webeep.navigation.dropUnlessResumedWith
import kotlinx.coroutines.launch

/**
 * Stateful entry of the course screen: performs the one-shot effects (open in another app, Custom Tab, file viewer). Without
 * [onBackClick] the screen has no back arrow.
 */
@Composable
fun CourseDetailRoute(
    onOpenViewer: (FileViewer) -> Unit,
    onBackClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: CourseDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Effects arrive after the tap: drop them unless still resumed, so a double tap opens one target.
    val openLink = dropUnlessResumedWith<String> { url ->
        CustomTabsIntent.Builder().build().launchUrl(context, url.toUri())
    }
    val openViewer = dropUnlessResumedWith(onOpenViewer)
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is CourseDetailEffect.OpenFile -> {
                // The chooser opens empty rather than failing when no app fits, so that is checked first.
                val opened = canOpenWithExternalApp(context, effect.file, effect.mimeType, effect.title) &&
                    openWithExternalApp(context, effect.file, effect.mimeType, effect.title, chooserTitle = null)
                // Launched apart: showing a message suspends, and must not hold back the next effect.
                if (!opened) {
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(WeBeepSnackbarVisuals(resources.getString(R.string.file_viewer_no_app)))
                    }
                }
            }
            is CourseDetailEffect.OpenLink -> openLink(effect.url)
            is CourseDetailEffect.OpenViewer -> openViewer(effect.route)
        }
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onAction(CourseDetailAction.VisibilityChange(isVisible = true))
        onPauseOrDispose { viewModel.onAction(CourseDetailAction.VisibilityChange(isVisible = false)) }
    }

    CourseDetailScreen(
        // The text field reads the synchronous query; everything else comes from the flow.
        state = state.copy(searchQuery = viewModel.searchQuery),
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    )
}
