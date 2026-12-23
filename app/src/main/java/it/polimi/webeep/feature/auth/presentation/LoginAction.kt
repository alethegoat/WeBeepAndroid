package it.polimi.webeep.feature.auth.presentation

/** User intents of the login screen. */
sealed interface LoginAction {
    /** The login button was tapped: start an SSO attempt. */
    data object StartSso : LoginAction

    /** "Open in the browser" was tapped: start an SSO attempt without the sign-in tab. */
    data object StartSsoInBrowser : LoginAction

    /**
     * The sign-in tab closed. [redirect] is where the server sent it, or null when the user closed it first.
     * Not a data class: the redirect carries the token, which a generated `toString` would print.
     */
    class SignInTabClosed(val redirect: String?) : LoginAction
}
