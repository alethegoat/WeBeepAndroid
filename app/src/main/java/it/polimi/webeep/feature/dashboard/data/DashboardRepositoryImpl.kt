package it.polimi.webeep.feature.dashboard.data

import it.polimi.webeep.core.common.ContentLanguage
import it.polimi.webeep.core.common.MissingTokenException
import it.polimi.webeep.core.common.MoodleText
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.resourceOf
import it.polimi.webeep.core.database.dao.CourseDao
import it.polimi.webeep.core.database.entity.CourseEntity
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.di.DefaultDispatcher
import it.polimi.webeep.core.network.MoodleApiService
import it.polimi.webeep.core.network.MoodleFileUrlBuilder
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.core.network.dto.CourseDto
import it.polimi.webeep.feature.dashboard.domain.DashboardRepository
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.dashboard.domain.model.UserProfile
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Dashboard repository backed by Room and the Moodle REST API.
 * Course images and avatars are stored without tokens (`stripAuthFromUrl`); a sync replaces the whole course table.
 *
 * A list asked for before a favourite changed still holds the old value, so the changes are remembered and win over it.
 * The app has one instance, which this relies on.
 */
class DashboardRepositoryImpl @Inject constructor(
    private val apiService: MoodleApiService,
    private val courseDao: CourseDao,
    private val tokenProvider: TokenProvider,
    private val contentLanguage: ContentLanguage,
    private val serverFunctions: ServerFunctions,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : DashboardRepository {

    /**
     * A favourite set by the user in this process.
     *
     * @property value What the course has to show.
     * @property confirmed The last value Moodle is known to hold.
     * @property request Number of the latest call that set it.
     * @property settledAt When that call ended, on the same count; `null` while it is on its way.
     */
    private data class FavouriteChange(val value: Boolean, val confirmed: Boolean, val request: Long, val settledAt: Long? = null)

    // Writes of the course table and [changes] go together: a refresh must not write between the two.
    private val cacheLock = Mutex()

    // Changes reach Moodle one at a time, in the order they were made.
    private val sendLock = Mutex()

    private val changes = mutableMapOf<Int, FavouriteChange>()

    /** Orders the requests for the list and the changes; only used under [cacheLock]. */
    private var count = 0L

    override fun getCoursesFromCache(): Flow<List<Course>> = courseDao.getAllCourses().map { entities ->
        entities.map { entity ->
            val courseImage = entity.courseImage?.let { MoodleFileUrlBuilder.stripAuthFromUrl(it) }
            entity.copy(courseImage = courseImage).toDomain()
        }
    }
        // A refresh that changed nothing visible only moved the time, which has its own flow.
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)

    override fun getLastSync(): Flow<Long?> = courseDao.getLastSyncTimestamp()

    override suspend fun syncCourses(): Resource<List<Course>> = resourceOf {
        val token = tokenProvider.getToken() ?: throw MissingTokenException()

        var userId = tokenProvider.getUserId()?.takeIf { it > 0 }
        if (userId == null) {
            val siteInfo = apiService.getSiteInfo(wsToken = token)
            tokenProvider.updateUserId(token, siteInfo.userid)
            userId = siteInfo.userid
        }

        val askedAt = cacheLock.withLock { ++count }
        val courseDtos = apiService.getEnrolledCourses(userId = userId)

        val syncTimestamp = System.currentTimeMillis()
        val entities = withContext(defaultDispatcher) {
            val language = contentLanguage.current()
            courseDtos.map { dto -> dto.toEntity(syncTimestamp, language) }
        }

        val written = cacheLock.withLock {
            entities.map { it.withChangeSince(askedAt) }.also { courses ->
                // A logout or user switch while waiting for the answer must not repopulate the cache.
                if (!courseDao.replaceAllCoursesIf(courses) { tokenProvider.getToken() == token }) throw MissingTokenException()
            }
        }

        written.map { it.toDomain() }
    }

    override suspend fun canSetFavourite(): Boolean = serverFunctions.supports(SET_FAVOURITES)

    override suspend fun setFavourite(courseId: Int, favourite: Boolean): Resource<Unit> = resourceOf {
        // To the end, whoever stops waiting: leaving the screen must not lose the change, nor the ones queued behind it.
        withContext(NonCancellable) {
            val token = tokenProvider.getToken() ?: throw MissingTokenException()
            val userId = tokenProvider.getUserId()
            val request = cacheLock.withLock { startChange(courseId, favourite) }
            var accepted = false
            try {
                sendLock.withLock {
                    // A logout or user switch while waiting: the write must not reach another account.
                    if (tokenProvider.getToken() != token) throw MissingTokenException()
                    apiService.setFavouriteCourse(courseId, favourite)
                }
                accepted = true
            } finally {
                cacheLock.withLock { endChange(courseId, request, favourite, accepted, userId) }
            }
        }
    }

    // Under [cacheLock].
    private suspend fun startChange(courseId: Int, favourite: Boolean): Long {
        // While an earlier call is on its way the cache holds what was asked, not what Moodle holds.
        val confirmed = changes[courseId]?.takeIf { it.settledAt == null }?.confirmed
            ?: courseDao.getCourseById(courseId)?.isFavourite
            ?: !favourite
        courseDao.setFavourite(courseId, favourite)
        val request = ++count
        changes[courseId] = FavouriteChange(value = favourite, confirmed = confirmed, request = request)
        return request
    }

    // Under [cacheLock].
    private suspend fun endChange(courseId: Int, request: Long, favourite: Boolean, accepted: Boolean, userId: Int?) {
        val change = changes[courseId] ?: return
        val confirmed = if (accepted) favourite else change.confirmed
        // A newer call has the last word on what the course shows.
        if (change.request != request) {
            changes[courseId] = change.copy(confirmed = confirmed)
            return
        }
        changes[courseId] = change.copy(value = confirmed, confirmed = confirmed, settledAt = ++count)
        // By user and not by token: a rejected token is already gone here, but the cache still belongs to the same user.
        if (!accepted && tokenProvider.getUserId() == userId) courseDao.setFavourite(courseId, confirmed)
    }

    // Under [cacheLock].
    private fun CourseEntity.withChangeSince(askedAt: Long): CourseEntity {
        val change = changes[id] ?: return this
        val mayBeOlder = change.settledAt == null || change.settledAt > askedAt
        return if (mayBeOlder) copy(isFavourite = change.value) else this
    }

    override suspend fun getUserInfo(): Resource<UserProfile> = resourceOf {
        val token = tokenProvider.getToken() ?: throw MissingTokenException()
        val siteInfo = apiService.getSiteInfo(wsToken = token)

        tokenProvider.updateUserId(token, siteInfo.userid)

        val avatarUrl = MoodleFileUrlBuilder.stripAuthFromUrl(siteInfo.userpictureurl)
        UserProfile(fullName = siteInfo.fullname, avatarUrl = avatarUrl)
    }

    private fun CourseDto.toEntity(syncTimestamp: Long, language: String): CourseEntity {
        val imageUrl = overviewfiles?.firstOrNull()?.fileurl?.let { url ->
            MoodleFileUrlBuilder.stripAuthFromUrl(url)
        }

        return CourseEntity(
            id = id,
            shortname = MoodleText.parse(shortname, language),
            fullname = MoodleText.parse(fullname, language),
            displayname = MoodleText.parse(displayname, language),
            summary = MoodleText.resolveLanguage(summary, language),
            startdate = startdate,
            enddate = enddate,
            progress = progress,
            courseImage = imageUrl,
            category = category?.toString(),
            isFavourite = isfavourite ?: false,
            lastSyncTimestamp = syncTimestamp
        )
    }

    private fun CourseEntity.toDomain() = Course(
        id = id,
        shortname = shortname,
        fullname = fullname,
        summary = summary,
        courseImage = courseImage,
        progress = progress?.toFloat(),
        isFavourite = isFavourite,
        category = category,
        startDate = startdate,
        endDate = enddate
    )

    private companion object {
        const val SET_FAVOURITES = "core_course_set_favourite_courses"
    }
}
