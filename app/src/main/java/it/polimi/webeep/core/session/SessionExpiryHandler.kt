package it.polimi.webeep.core.session

import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.auth.domain.AuthRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.withContext

/**
 * Wipes the local data once nobody owns it, and reports the end of the session so collectors can route back to
 * the login screen. A rejected token alone is not the end: the session is then [SessionState.EXPIRED] and the data
 * stays for its owner.
 */
@Singleton
class SessionExpiryHandler @Inject constructor(private val tokenProvider: TokenProvider, private val authRepository: AuthRepository) {

    /** Emits once each time an active or expired session becomes [SessionState.LOGGED_OUT], after the wipe. */
    val sessionLost: Flow<Unit> = tokenProvider.sessionState
        .runningFold<SessionState, Pair<SessionState?, SessionState?>>(null to null) { (_, previous), current -> previous to current }
        .filter { (previous, current) -> previous != null && previous != SessionState.LOGGED_OUT && current == SessionState.LOGGED_OUT }
        .map {
            // Finish the wipe even if the collector goes away.
            withContext(NonCancellable) { authRepository.clearOrphanedData() }
        }

    /** Data left without an owner while the app was not running (e.g. an interrupted logout) is wiped at startup. */
    suspend fun wipeStaleDataIfLoggedOut() {
        withContext(NonCancellable) { authRepository.clearOrphanedData() }
    }
}
