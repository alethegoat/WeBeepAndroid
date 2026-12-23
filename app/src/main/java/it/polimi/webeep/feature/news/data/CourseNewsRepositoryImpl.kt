package it.polimi.webeep.feature.news.data

import it.polimi.webeep.core.common.stripAuthFromUrl
import it.polimi.webeep.core.database.dao.CourseChangeDao
import it.polimi.webeep.core.database.dao.CourseChangeWithFile
import it.polimi.webeep.core.database.entity.CourseChangeEntity
import it.polimi.webeep.core.di.DefaultDispatcher
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.news.domain.CourseNewsRepository
import it.polimi.webeep.feature.news.domain.model.NewsItem
import it.polimi.webeep.feature.news.domain.model.UnseenFile
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.feature.sync.domain.model.CourseChanges
import it.polimi.webeep.feature.sync.domain.model.FileChange
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** [CourseNewsRepository] over Room, where the news go away with their course and at logout like the rest of the cache. */
class CourseNewsRepositoryImpl @Inject constructor(
    private val changeDao: CourseChangeDao,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : CourseNewsRepository {

    override fun observeNews(): Flow<List<NewsItem>> = changeDao.observeAll()
        .map { rows -> rows.map { it.toDomain() } }
        // The query also runs again when an unrelated course is refreshed.
        .distinctUntilChanged()
        .flowOn(defaultDispatcher)

    override fun observeUnseenCounts(): Flow<Map<Int, Int>> = changeDao.observeUnseenCounts()
        .map { rows -> rows.associate { it.courseId to it.count } }
        .distinctUntilChanged()

    override fun observeUnseen(courseId: Int): Flow<List<UnseenFile>> = changeDao.observeUnseen(courseId)
        .map { rows -> rows.map { UnseenFile(it.id, FileChange(it.moduleId, it.filepath, it.filename, it.changeType())) } }
        .distinctUntilChanged()

    override suspend fun record(changes: List<CourseChanges>, detectedAt: Long) {
        val rows = changes.flatMap { course -> course.changes.map { it.toEntity(course.courseId, detectedAt) } }
        // Also without changes: every sync forgets what has become old.
        changeDao.record(rows, forgetBefore = detectedAt - KEPT_MILLIS)
    }

    override suspend fun markSeen(ids: Collection<Long>) {
        val seenAt = System.currentTimeMillis()
        ids.chunked(MAX_QUERY_IDS).forEach { changeDao.markSeen(it, seenAt) }
    }

    private fun FileChange.toEntity(courseId: Int, detectedAt: Long) = CourseChangeEntity(
        courseId = courseId,
        moduleId = moduleId,
        filepath = filepath,
        filename = filename,
        type = when (type) {
            ChangeType.ADDED -> CourseChangeEntity.ADDED
            ChangeType.UPDATED -> CourseChangeEntity.UPDATED
        },
        detectedAt = detectedAt
    )

    private fun CourseChangeWithFile.toDomain() = NewsItem(
        id = change.id,
        courseId = change.courseId,
        courseName = courseName,
        filename = change.filename,
        type = change.changeType(),
        detectedAt = change.detectedAt,
        isSeen = change.seenAt != null,
        file = fileUrl?.let { url ->
            FileResource(
                filename = change.filename,
                filepath = change.filepath,
                fileUrl = stripAuthFromUrl(url),
                fileSize = fileSize ?: 0L,
                mimeType = mimeType,
                timeModified = timeModified
            )
        }
    )

    private fun CourseChangeEntity.changeType() = if (type == CourseChangeEntity.ADDED) ChangeType.ADDED else ChangeType.UPDATED

    private companion object {
        val KEPT_MILLIS = TimeUnit.DAYS.toMillis(60)

        /** Under the 999 parameters that SQLite takes in one query on older devices. */
        const val MAX_QUERY_IDS = 500
    }
}
