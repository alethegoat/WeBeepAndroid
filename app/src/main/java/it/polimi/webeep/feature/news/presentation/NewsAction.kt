package it.polimi.webeep.feature.news.presentation

/** User intents the news screen sends to its ViewModel. */
sealed interface NewsAction {
    /** These rows came to rest on screen: they count as seen. */
    data class FilesShown(val ids: Set<Long>) : NewsAction

    /** A row was tapped. */
    data class OpenFile(val file: NewsFile) : NewsAction

    /** "Mark all as read". */
    data object MarkAllSeen : NewsAction
}
