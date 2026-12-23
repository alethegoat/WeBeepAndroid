package it.polimi.webeep.feature.deadlines.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import it.polimi.webeep.core.ui.util.LocalNavAnimatedVisibilityScope
import it.polimi.webeep.navigation.Deadlines

/** Back is dropped unless the entry is resumed; the route guards the pages it opens the same way. */
fun NavGraphBuilder.deadlinesDestination(onBack: () -> Unit) {
    composable<Deadlines> {
        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
            DeadlinesRoute(onBackClick = dropUnlessResumed(block = onBack))
        }
    }
}
