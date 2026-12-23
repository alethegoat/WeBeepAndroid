package it.polimi.webeep.feature.deadlines.presentation

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.ui.util.RefreshProblem
import it.polimi.webeep.core.ui.util.refreshProblemOf

/** Everything the screen of the deadlines draws; how they are grouped depends on the time, which the screen gets apart. */
@Immutable
data class DeadlinesUiState(
    val content: DeadlinesContent = DeadlinesContent.Loading,
    /** A refresh the user asked for is running. */
    val isRefreshing: Boolean = false,
    val isOnline: Boolean = true,
    /** The outcome of the last refresh of the list. */
    val refresh: RefreshState = RefreshState.Running,
    /** When the cached list was fetched, in epoch milliseconds. */
    val lastUpdatedAt: Long? = null
) {
    val refreshProblem: RefreshProblem? get() = refreshProblemOf(refresh, isOnline)
}

/** The mutually exclusive stages of the list. */
@Immutable
sealed interface DeadlinesContent {
    /** Nothing cached yet and the first load is still running. */
    data object Loading : DeadlinesContent

    /** Soonest first; empty when there is nothing to do. */
    data class Items(val deadlines: List<DeadlineUiModel>) : DeadlinesContent

    /** Loading failed, or there is no connection, and there is nothing cached to show; [messageRes] is the text. */
    data class Error(@StringRes val messageRes: Int) : DeadlinesContent
}

/** A row of the list. [url] is null when there is no page to open, [name] blank when Moodle gives none. */
@Immutable
data class DeadlineUiModel(val id: Long, val name: String, val courseTitle: String, val modName: String, val dueAt: Long, val url: String?)
