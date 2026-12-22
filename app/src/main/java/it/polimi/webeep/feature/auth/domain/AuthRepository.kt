package it.polimi.webeep.feature.auth.domain

import it.polimi.webeep.core.common.Resource

/** Session lifecycle: validating a token, storing it, and wiping local state on logout. */
interface AuthRepository {
    /** Checks [token] against Moodle without saving it, so a rejected token never replaces a working session. */
    suspend fun validateToken(token: String): Resource<UserSession>

    /**
     * Persists a token that [validateToken] accepted, together with the user id of [session]. Local data left by a
     * different or unknown user is wiped first.
     */
    suspend fun saveAuthData(token: String, session: UserSession)

    /** Whether the session is active (an expired one is not); loads the secure store first, so it is safe to call at startup. */
    suspend fun isLoggedIn(): Boolean

    /** Erases credentials and all local user data and stops background sync. Idempotent; concurrent calls run one at a time. */
    suspend fun logout()

    /**
     * Wipes local data only if nobody owns it (neither a token nor a user id), keeping pending SSO state.
     * The check happens when the call gets its turn, so data of a login that completed meanwhile is kept.
     */
    suspend fun clearOrphanedData()
}
