package it.polimi.webeep.util.fakes

import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.auth.domain.AuthRepository
import it.polimi.webeep.feature.auth.domain.UserSession
import kotlinx.coroutines.CompletableDeferred

class FakeAuthRepository : AuthRepository {
    var validateResult: Resource<UserSession> = Resource.Error(DataError.Unknown)
    var savedToken: String? = null
    var savedSession: UserSession? = null
    var isLoggedInValue: Boolean = false
    var validateCalls = 0

    /** Suspends each validation until completed, to act while one is running. */
    var validateGate: CompletableDeferred<Unit>? = null

    override suspend fun validateToken(token: String): Resource<UserSession> {
        validateCalls++
        validateGate?.await()
        return validateResult
    }

    override suspend fun saveAuthData(token: String, session: UserSession) {
        savedToken = token
        savedSession = session
        isLoggedInValue = true
    }

    override suspend fun isLoggedIn(): Boolean = isLoggedInValue

    override suspend fun logout() {
        isLoggedInValue = false
    }

    override suspend fun clearOrphanedData() = Unit
}
