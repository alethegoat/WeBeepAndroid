package it.polimi.webeep.feature.dashboard.domain

import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.dashboard.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

/** The user's enrolled courses and profile, from the local cache and from Moodle. */
interface DashboardRepository {
    /** Cached courses, re-emitted when the cache changes; empty before the first sync. */
    fun getCoursesFromCache(): Flow<List<Course>>

    /** When the cached list was fetched from Moodle, in epoch milliseconds; `null` while nothing is cached. */
    fun getLastSync(): Flow<Long?>

    /** Fetches the enrolled courses and replaces the cached list. Looks up and stores the user id when it is not known yet. */
    suspend fun syncCourses(): Resource<List<Course>>

    /** Whether the server lets this session mark courses as favourites. `false` also when it cannot be asked. */
    suspend fun canSetFavourite(): Boolean

    /**
     * Marks or unmarks [courseId] as a favourite: at once in the cache, then on Moodle. On a failure the cache goes back to
     * what Moodle holds. Calls made one after the other reach Moodle in that order. Cancelling the caller does not stop a call.
     */
    suspend fun setFavourite(courseId: Int, favourite: Boolean): Resource<Unit>

    /** Fetches the signed-in user's name and avatar (token-free URL) from Moodle. */
    suspend fun getUserInfo(): Resource<UserProfile>
}
