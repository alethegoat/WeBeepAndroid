package it.polimi.webeep.feature.deadlines.presentation

/** One-shot events the route performs. */
sealed interface DeadlinesEffect {
    /** Open the page of the activity on WeBeep, in a Custom Tab. */
    data class OpenLink(val url: String) : DeadlinesEffect
}
