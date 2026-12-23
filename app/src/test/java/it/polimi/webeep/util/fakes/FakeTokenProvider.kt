package it.polimi.webeep.util.fakes

import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeTokenProvider : TokenProvider {
    /** Token returned by [getToken]; null simulates a logged-out session. */
    var token: String? = null

    /** User id returned by [getUserId]. */
    var userId: Int? = null

    /** Pending SSO passports; tests may seed or clear it directly. */
    val passports = mutableListOf<String>()
    override val sessionState: StateFlow<SessionState> = MutableStateFlow(SessionState.LOGGED_OUT)
    override val wsToken: Flow<String?> = MutableStateFlow(null)
    override fun getTokenSync(): String? = null
    override suspend fun saveAuthData(token: String, userId: Int) = Unit
    override suspend fun updateUserId(token: String, userId: Int) = Unit
    override suspend fun getToken(): String? = token
    override suspend fun getUserId(): Int? = userId
    override suspend fun clearAll() = Unit
    override fun expireSessionSync(rejectedToken: String) = Unit
    override suspend fun savePendingPassport(passport: String) {
        passports.add(passport)
    }
    override suspend fun getPendingPassports(): List<String> = passports.toList()
    override suspend fun clearPendingPassport() {
        passports.clear()
    }
}
