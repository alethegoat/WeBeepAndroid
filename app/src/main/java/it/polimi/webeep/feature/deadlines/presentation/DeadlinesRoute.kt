package it.polimi.webeep.feature.deadlines.presentation

import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.polimi.webeep.core.ui.util.ObserveEffects
import it.polimi.webeep.core.ui.util.rememberCurrentTime
import it.polimi.webeep.navigation.dropUnlessResumedWith

/** Stateful entry of the deadlines: opens their pages in a Custom Tab and keeps the time of the screen up to date. */
@Composable
fun DeadlinesRoute(onBackClick: () -> Unit, modifier: Modifier = Modifier, viewModel: DeadlinesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Effects arrive after the tap: drop them unless still resumed, so a double tap opens one page.
    val openLink = dropUnlessResumedWith<String> { url -> CustomTabsIntent.Builder().build().launchUrl(context, url.toUri()) }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is DeadlinesEffect.OpenLink -> openLink(effect.url)
        }
    }

    DeadlinesScreen(
        state = state,
        now = rememberCurrentTime(),
        onAction = viewModel::onAction,
        onBackClick = onBackClick,
        modifier = modifier
    )
}
