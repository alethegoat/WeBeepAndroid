package it.polimi.webeep.feature.auth.data

import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.resourceOf
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.network.MoodleApiService
import it.polimi.webeep.core.network.MoodleFileUrlBuilder
import it.polimi.webeep.core.network.dto.SiteInfoDto
import it.polimi.webeep.core.session.SessionDataCleaner
import it.polimi.webeep.feature.auth.domain.AuthRepository
import it.polimi.webeep.feature.auth.domain.UserSession
import it.polimi.webeep.feature.sync.domain.SyncNotifications
import it.polimi.webeep.feature.sync.domain.SyncScheduling
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * [AuthRepository] over Moodle and [TokenProvider]. Local data is tied to the user who created it: it is wiped on logout,
 * before another user's session is saved, or when nobody owns it.
 */
class AuthRepositoryImpl @Inject constructor(
    private val apiService: MoodleApiService,
    private val tokenProvider: TokenProvider,
    private val syncScheduler: SyncScheduling,
    private val sessionDataCleaner: SessionDataCleaner,
    private val syncNotifications: SyncNotifications
) : AuthRepository {

    // Login, logout and SessionExpiryHandler may overlap: change the session and wipe one at a time.
    private val sessionMutex = Mutex()

    override suspend fun validateToken(token: String): Resource<UserSession> = resourceOf {
        apiService.getSiteInfo(wsToken = token).toUserSession()
    }

    override suspend fun saveAuthData(token: String, session: UserSession) {
        sessionMutex.withLock {
            // A half-done user switch would leave the data of one user under the session of another.
            withContext(NonCancellable) {
                val sameUser = session.userId > 0 && tokenProvider.getUserId() == session.userId
                // The credentials are not cleared first: going through LOGGED_OUT would make SessionExpiryHandler wipe again,
                // after the new login.
                if (!sameUser) wipeLocalData(clearCredentials = false)
                tokenProvider.saveAuthData(token = token, userId = session.userId)
                syncNotifications.cancelSessionExpired()
            }
        }
    }

    override suspend fun isLoggedIn(): Boolean {
        tokenProvider.ensureLoaded()
        return tokenProvider.sessionState.value == SessionState.ACTIVE
    }

    override suspend fun logout() {
        sessionMutex.withLock { wipeLocalData(clearCredentials = true) }
    }

    override suspend fun clearOrphanedData() {
        sessionMutex.withLock {
            tokenProvider.ensureLoaded()
            // Read under the lock: a login that finished while this call was waiting owns the data now.
            if (tokenProvider.sessionState.value == SessionState.LOGGED_OUT) wipeLocalData(clearCredentials = false)
        }
    }

    private suspend fun wipeLocalData(clearCredentials: Boolean) {
        syncScheduler.cancelAll()
        if (clearCredentials) {
            tokenProvider.clearAll()
        }
        sessionDataCleaner.wipe()
    }

    private fun SiteInfoDto.toUserSession(): UserSession = UserSession(
        userId = userid,
        fullName = fullname,
        userName = username,
        siteUrl = siteurl,
        avatarUrl = MoodleFileUrlBuilder.stripAuthFromUrl(userpictureurl)
    )
}
