package it.polimi.webeep.util.fakes

import it.polimi.webeep.feature.news.domain.CourseNewsRepository
import it.polimi.webeep.feature.news.domain.model.NewsItem
import it.polimi.webeep.feature.news.domain.model.UnseenFile
import it.polimi.webeep.feature.sync.domain.model.CourseChanges
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeCourseNewsRepository : CourseNewsRepository {
    val news = MutableStateFlow<List<NewsItem>>(emptyList())
    val unseenCounts = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val unseen = MutableStateFlow<List<UnseenFile>>(emptyList())
    val recorded = mutableListOf<List<CourseChanges>>()
    val seenIds = mutableListOf<Long>()

    /** Runs before anything is recorded; throws to simulate a failure. */
    var onRecord: () -> Unit = {}

    override fun observeNews(): Flow<List<NewsItem>> = news

    override fun observeUnseenCounts(): Flow<Map<Int, Int>> = unseenCounts

    override fun observeUnseen(courseId: Int): Flow<List<UnseenFile>> = unseen

    override suspend fun record(changes: List<CourseChanges>, detectedAt: Long) {
        onRecord()
        recorded += changes
    }

    override suspend fun markSeen(ids: Collection<Long>) {
        seenIds += ids
        news.update { items -> items.map { if (it.id in ids) it.copy(isSeen = true) else it } }
        unseen.update { files -> files.filterNot { it.id in ids } }
    }
}
