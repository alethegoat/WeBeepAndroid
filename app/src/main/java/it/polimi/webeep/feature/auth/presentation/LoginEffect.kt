package it.polimi.webeep.feature.auth.presentation

import androidx.annotation.StringRes

/** One-shot events the login ViewModel asks the UI to perform. */
sealed interface LoginEffect {
    /** A valid session exists; leave the login screen. */
    data object LoggedIn : LoginEffect

    /** Open the SSO page at [url] in the browser; [allowAuthTab] is false when the user asked for the plain tab. */
    data class OpenSso(val url: String, val allowAuthTab: Boolean = true) : LoginEffect

    /** Show [messageRes] in a snackbar with a retry action. */
    data class ShowError(@StringRes val messageRes: Int) : LoginEffect
}
