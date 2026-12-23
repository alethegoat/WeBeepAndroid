package it.polimi.webeep.feature.auth.presentation

/** What the login screen renders: the button, or a spinner while a callback is being validated. */
sealed interface LoginUiState {
    /** [offerBrowser] shows "open in the browser", after a sign-in tab closed without an answer. */
    data class Idle(val offerBrowser: Boolean = false) : LoginUiState

    data object Loading : LoginUiState
}
