package it.polimi.webeep.feature.news.presentation

import it.polimi.webeep.navigation.FileViewer

/** One-shot events the news ViewModel asks the UI to perform. */
sealed interface NewsEffect {
    /** Show the file in the app. */
    data class OpenViewer(val route: FileViewer) : NewsEffect

    /** Open a web link outside WeBeep in a Custom Tab. */
    data class OpenLink(val url: String) : NewsEffect

    /** The file is gone: show its course instead. */
    data class OpenCourse(val courseId: Int) : NewsEffect
}
