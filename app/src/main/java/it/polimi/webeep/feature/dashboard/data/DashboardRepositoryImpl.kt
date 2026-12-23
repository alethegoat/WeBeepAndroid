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
import it.polimi.webeep.core.network.dto.CourseDto
import it.polimi.webeep.feature.dashboard.domain.DashboardRepository
import it.polimi.webeep.feature.dashboard.domain.model.Course
import it.polimi.webeep.feature.dashboard.domain.model.UserProfile
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Dashboard repository backed by Room and the Moodle REST API.
 * Course images and avatars are stored without tokens (`stripAuthFromUrl`); a sync replaces the whole course table.
 */
class DashboardRepositoryImpl @Inject constructor(
    private val apiService: MoodleApiService,
    private val courseDao: CourseDao,
    private val tokenProvider: TokenProvider,
    private val contentLanguage: ContentLanguage,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : DashboardRepository {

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

        val courseDtos = apiService.getEnrolledCourses(userId = userId)

        val syncTimestamp = System.currentTimeMillis()
        val entities = withContext(defaultDispatcher) {
            val language = contentLanguage.current()
            courseDtos.map { dto -> dto.toEntity(syncTimestamp, language) }
        }

        // A logout or user switch while waiting for the answer must not repopulate the cache.
        if (tokenProvider.getToken() != token) throw MissingTokenException()
        courseDao.replaceAllCourses(entities)

        entities.map { it.toDomain() }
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
}
