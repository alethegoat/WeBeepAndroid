package it.polimi.webeep.feature.deadlines.presentation

/** User intents the screen of the deadlines sends to its ViewModel. */
sealed interface DeadlinesAction {
    /** Pull-to-refresh, or "retry" on the notice: ask the server now, keeping what is on screen. */
    data object Refresh : DeadlinesAction

    /** Reload after an error. */
    data object Retry : DeadlinesAction

    /** A row was tapped. */
    data class OpenDeadline(val deadline: DeadlineUiModel) : DeadlinesAction
}
