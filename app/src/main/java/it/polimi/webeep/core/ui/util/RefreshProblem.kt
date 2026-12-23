package it.polimi.webeep.core.ui.util

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState

/** What a screen with content on it has to say about keeping it up to date. */
@Immutable
sealed interface RefreshProblem {
    /** No connection: information, not an error. */
    data object Offline : RefreshProblem

    /** The last refresh failed; [messageRes] says why. */
    data class Failed(@StringRes val messageRes: Int) : RefreshProblem
}

/** An expired session is left out on purpose: the banner above every screen already says it. */
fun refreshProblemOf(refresh: RefreshState, isOnline: Boolean): RefreshProblem? = when {
    !isOnline || refresh == RefreshState.Offline -> RefreshProblem.Offline
    refresh is RefreshState.Failed && refresh.error != DataError.Unauthorized -> RefreshProblem.Failed(refresh.error.toMessageRes())
    else -> null
}
