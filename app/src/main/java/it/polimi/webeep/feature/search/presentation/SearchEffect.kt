package it.polimi.webeep.feature.search.presentation

import it.polimi.webeep.navigation.FileViewer

/** One-shot events the route performs. */
sealed interface SearchEffect {
    data class OpenCourse(val courseId: Int) : SearchEffect

    /** Show the file in the app. */
    data class OpenViewer(val route: FileViewer) : SearchEffect

    /** Open a link, or the page of an activity on WeBeep, in a Custom Tab. */
    data class OpenLink(val url: String) : SearchEffect
}
