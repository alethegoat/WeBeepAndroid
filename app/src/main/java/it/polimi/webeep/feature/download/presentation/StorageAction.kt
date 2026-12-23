package it.polimi.webeep.feature.download.presentation

/** User intents the storage screen sends to its ViewModel. */
sealed interface StorageAction {
    /** Ask to confirm the deletion of [target]. */
    data class RequestDelete(val target: DeleteTarget) : StorageAction

    /** Delete what was asked about. */
    data object ConfirmDelete : StorageAction

    /** Keep the files. */
    data object DismissDelete : StorageAction
}
