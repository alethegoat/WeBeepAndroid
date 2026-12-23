package it.polimi.webeep.util.fakes

import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.dashboard.domain.DashboardRepository
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.dashboard.domain.model.UserProfile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDashboardRepository : DashboardRepository {
    val cachedCoursesFlow = MutableStateFlow<List<Course>>(emptyList())
    val lastSyncFlow = MutableStateFlow<Long?>(null)
    var syncResult: Resource<List<Course>> = Resource.Success(emptyList())
    var userInfoResult: Resource<UserProfile> = Resource.Success(UserProfile("", ""))
    var syncCount = 0

    /** When set, [syncCourses] answers only once it is completed. */
    var syncGate: CompletableDeferred<Unit>? = null

    /** Syncs that were cancelled while waiting at [syncGate]. */
    var cancelledSyncs = 0

    val syncCalled: Boolean
        get() = syncCount > 0

    override fun getCoursesFromCache(): Flow<List<Course>> = cachedCoursesFlow

    override fun getLastSync(): Flow<Long?> = lastSyncFlow

    override suspend fun syncCourses(): Resource<List<Course>> {
        syncCount++
        var answered = false
        try {
            syncGate?.await()
            answered = true
        } finally {
            if (!answered) cancelledSyncs++
        }
        return syncResult
    }

    override suspend fun getUserInfo(): Resource<UserProfile> = userInfoResult
}
