package it.polimi.webeep.feature.deadlines.data

import it.polimi.webeep.core.common.ContentLanguage
import it.polimi.webeep.core.common.MissingTokenException
import it.polimi.webeep.core.common.MoodleText
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.resourceOf
import it.polimi.webeep.core.database.dao.DeadlineDao
import it.polimi.webeep.core.database.entity.DeadlineEntity
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.di.DefaultDispatcher
import it.polimi.webeep.core.network.MoodleApiService
import it.polimi.webeep.core.network.MoodleFileUrlBuilder
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.core.network.dto.ActionEventDto
import it.polimi.webeep.feature.deadlines.domain.DeadlinesRepository
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** [DeadlinesRepository] over Moodle's calendar, which lists what the user has not done yet, and a Room table for the offline use. */
class DeadlinesRepositoryImpl @Inject constructor(
    private val apiService: MoodleApiService,
    private val deadlineDao: DeadlineDao,
    private val tokenProvider: TokenProvider,
    private val contentLanguage: ContentLanguage,
    private val serverFunctions: ServerFunctions,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : DeadlinesRepository {

    override fun observeDeadlines(): Flow<List<Deadline>> = deadlineDao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }
        // A refresh that changed nothing visible only moved the time, which has its own flow.
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)

    override fun observeLastSync(): Flow<Long?> = deadlineDao.observeLastSync()

    override suspend fun isSupported(): Boolean = serverFunctions.supports(ACTION_EVENTS)

    override suspend fun refresh(): Resource<List<Deadline>> = resourceOf {
        val token = tokenProvider.getToken() ?: throw MissingTokenException()
        val syncedAt = System.currentTimeMillis()
        val events = fetchEvents(TimeUnit.MILLISECONDS.toSeconds(syncedAt))
        val rows = withContext(defaultDispatcher) {
            val language = contentLanguage.current()
            events.mapNotNull { it.toEntity(language, syncedAt) }.distinctBy { it.eventId }
        }
        // A logout or user switch while waiting for the answer must not repopulate the cache.
        val written = deadlineDao.replaceAll(rows) { tokenProvider.getToken() == token }
        if (!written) throw MissingTokenException()
        rows.map { it.toDomain() }
    }

    private suspend fun fetchEvents(now: Long): List<ActionEventDto> {
        val events = mutableListOf<ActionEventDto>()
        var lastEventId: Long? = null
        repeat(MAX_PAGES) {
            val page = apiService.getActionEvents(now - PAST_SECONDS, now + FUTURE_SECONDS, PAGE_SIZE, lastEventId).events
            events += page
            lastEventId = page.lastOrNull()?.id
            if (page.size < PAGE_SIZE || lastEventId == null) return events
        }
        return events
    }

    private fun ActionEventDto.toEntity(language: String, syncedAt: Long): DeadlineEntity? {
        if (id == null || timeSort == null || eventType == OPENING) return null
        // The name of the event is a sentence, needed only when it is not about handing something in on time.
        val title = activityName?.takeIf { it.isNotBlank() && eventType in PLAIN_DEADLINES } ?: name
        return DeadlineEntity(
            eventId = id,
            courseId = course?.id ?: 0,
            courseName = MoodleText.parse(course?.fullname, language),
            name = MoodleText.parse(title, language),
            modName = moduleName.orEmpty(),
            dueAt = TimeUnit.SECONDS.toMillis(timeSort),
            url = url?.let(MoodleFileUrlBuilder::stripAuthFromUrl)?.takeIf(MoodleFileUrlBuilder::isTrustedWeBeepUrl),
            syncedAt = syncedAt
        )
    }

    private fun DeadlineEntity.toDomain() = Deadline(
        eventId = eventId,
        courseId = courseId,
        courseName = courseName,
        name = name,
        modName = modName,
        dueAt = dueAt,
        url = url
    )

    private companion object {
        const val ACTION_EVENTS = "core_calendar_get_action_events_by_timesort"

        /** The most that Moodle gives in one answer. */
        const val PAGE_SIZE = 50
        const val MAX_PAGES = 4
        val PAST_SECONDS = TimeUnit.DAYS.toSeconds(14)
        val FUTURE_SECONDS = TimeUnit.DAYS.toSeconds(180)

        /** Type of the event of an activity that only has a date from which it can be done: nothing is due then. */
        const val OPENING = "open"
        val PLAIN_DEADLINES = setOf("due", "close")
    }
}
