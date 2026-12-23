package it.polimi.webeep.core.network

import dagger.Lazy
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.resourceOf
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.network.dto.SiteInfoDto
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Which web-service functions the server lets the current session call. */
interface ServerFunctions {

    /** Asks the server when it is not known yet. `false` also when it cannot be asked: that is not remembered. */
    suspend fun supports(function: String): Boolean

    /** Drops what is known, when the session ends or changes user. */
    fun forget()
}

/**
 * [ServerFunctions] in memory, filled by every site info answer the app receives (see [remember]).
 *
 * The answer is tied to the user it describes, so the one that validated a login is never taken for another user's.
 */
@Singleton
class ServerFunctionsCache @Inject constructor(private val apiService: Lazy<MoodleApiService>, private val tokenProvider: TokenProvider) :
    ServerFunctions {

    private data class Known(val userId: Int, val functions: Set<String>)

    @Volatile
    private var known: Known? = null

    // Courses are checked in parallel: they must not all ask at once.
    private val asking = Mutex()

    /** Keeps the functions of [siteInfo]; a server that lists none supports none. */
    fun remember(siteInfo: SiteInfoDto) {
        known = Known(siteInfo.userid, siteInfo.functions.orEmpty().map { it.name }.toSet())
    }

    override suspend fun supports(function: String): Boolean = asking.withLock {
        val userId = tokenProvider.getUserId()
        val remembered = known?.takeIf { it.userId == userId }
        if (remembered != null) return@withLock function in remembered.functions

        when (val answer = resourceOf { apiService.get().getSiteInfo() }) {
            is Resource.Success -> {
                remember(answer.data)
                answer.data.functions.orEmpty().any { it.name == function }
            }
            is Resource.Error -> false
        }
    }

    override fun forget() {
        known = null
    }
}
