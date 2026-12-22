package it.polimi.webeep.core.datastore

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Authentication token management contract.
 * Allows fake implementations in tests.
 *
 * Two families of members exist on purpose. The `suspend` ones switch to an IO dispatcher and are meant
 * for coroutines, so they are safe to call from the main thread. The `*Sync` ones exist for OkHttp
 * interceptors, which run on OkHttp's own threads where a coroutine cannot be awaited: reads come from
 * the in-memory copy, writes block briefly on the secure store, so keep them off the main thread. Until
 * [ensureLoaded] has completed the in-memory copy is still empty and the `*Sync` reads see a logged-out
 * session.
 */
interface TokenProvider {
    /** The state of the stored session; [SessionState.LOGGED_OUT] until [ensureLoaded] completes. */
    val sessionState: StateFlow<SessionState>

    /** The current session token, or `null` without an active session. Treat it as a secret: never log it. */
    val wsToken: Flow<String?>

    /** In-memory token for interceptors on OkHttp threads, `null` before [ensureLoaded] or when logged out. */
    fun getTokenSync(): String?

    /** Persists the token and user id together or throws `SecurityException`; credentials are never stored in clear. */
    suspend fun saveAuthData(token: String, userId: Int)

    /**
     * Updates only the user id of the current session, e.g. once the profile has been fetched; throws if it cannot be persisted.
     * Does nothing unless [token] is still the current one: a late profile answer must not leave a user id behind after
     * a logout, which would read as an expired session, or relabel the data of the next user.
     */
    suspend fun updateUserId(token: String, userId: Int)

    /** Suspending counterpart of [getTokenSync] that loads the store first, so it is correct even before [ensureLoaded]. */
    suspend fun getToken(): String?

    /** The stored user id, also available while the session is expired; `null` when logged out or not yet known. */
    suspend fun getUserId(): Int?

    /** Erases the whole stored session (token, user id and pending passports). Idempotent. */
    suspend fun clearAll()

    /**
     * For threads that cannot suspend, such as an interceptor that just saw the server reject a token.
     * Erases only the token, and only if [rejectedToken] is still the current one, so a late answer to a request
     * made with an older or explicit token cannot end a newer session. The user id and pending passports stay:
     * the local data keeps its owner and a login already in progress can finish. Idempotent.
     */
    fun expireSessionSync(rejectedToken: String)

    /**
     * Remembers an SSO passport sent to the login page, so the callback can later be checked against it.
     * Persisted (not just in memory) because the process may die while the browser is in front. Entries
     * expire after a few minutes and the list is bounded.
     */
    suspend fun savePendingPassport(passport: String)

    /** Passports saved by [savePendingPassport] that have not expired yet, oldest first. */
    suspend fun getPendingPassports(): List<String>

    /** Forgets all pending passports once a login has completed. */
    suspend fun clearPendingPassport()

    /** Loads the persisted session off the main thread. No-op for in-memory fakes. */
    suspend fun ensureLoaded() {}

    /** True once [ensureLoaded] has completed in this process. */
    val isLoaded: Boolean get() = true
}
