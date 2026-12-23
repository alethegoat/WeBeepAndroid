package it.polimi.webeep.core.ui.util

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.flow.filter

/** Leaves the whole screen to a list the user has started to read. Collected, not read in composition: scrolling never recomposes. */
@Composable
fun HideKeyboardOnScroll(state: ScrollableState) {
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(state, keyboard) {
        snapshotFlow { state.isScrollInProgress }
            .filter { it }
            .collect { keyboard?.hide() }
    }
}
