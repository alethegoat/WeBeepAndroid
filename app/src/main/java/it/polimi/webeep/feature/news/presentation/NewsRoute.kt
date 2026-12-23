package it.polimi.webeep.feature.news.presentation

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.core.ui.util.ObserveEffects
import it.polimi.webeep.navigation.FileViewer
import it.polimi.webeep.navigation.dropUnlessResumedWith
import java.time.LocalDate

/** Stateful entry of the news screen: performs the one-shot effects (file viewer, Custom Tab, course). */
@Composable
fun NewsRoute(
    onOpenCourse: (courseId: Int) -> Unit,
    onOpenViewer: (FileViewer) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NewsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Effects arrive after the tap: drop them unless still resumed, so a double tap opens one target.
    val openLink = dropUnlessResumedWith<String> { url -> CustomTabsIntent.Builder().build().launchUrl(context, url.toUri()) }
    val openViewer = dropUnlessResumedWith(onOpenViewer)
    val openCourse = dropUnlessResumedWith(onOpenCourse)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is NewsEffect.OpenViewer -> openViewer(effect.route)
            is NewsEffect.OpenLink -> openLink(effect.url)
            is NewsEffect.OpenCourse -> openCourse(effect.courseId)
        }
    }

    // Read again on every resume, so that "today" does not outlive the day while the app waits in the background.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose {}
    }

    NewsScreen(state = state, today = today, onAction = viewModel::onAction, onBackClick = onBackClick, modifier = modifier)
}
