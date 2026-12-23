package it.polimi.webeep.feature.news.domain

import it.polimi.webeep.feature.news.domain.model.NewsItem
import it.polimi.webeep.feature.news.domain.model.UnseenFile
import it.polimi.webeep.feature.sync.domain.model.CourseChanges
import kotlinx.coroutines.flow.Flow

/** The files added or updated in the courses in the last two months, and which of them the user has seen. */
interface CourseNewsRepository {
    /** Every item, newest first. */
    fun observeNews(): Flow<List<NewsItem>>

    /** How many items are unseen in each course; courses without any are left out. */
    fun observeUnseenCounts(): Flow<Map<Int, Int>>

    /** The unseen items of [courseId]. */
    fun observeUnseen(courseId: Int): Flow<List<UnseenFile>>

    /**
     * Adds what a sync found at [detectedAt] (epoch milliseconds). A file has one item: a new change makes it unseen again.
     * Recording the same changes twice is harmless. Items older than two months are forgotten, even when [changes] is empty.
     */
    suspend fun record(changes: List<CourseChanges>, detectedAt: Long)

    /** Marks the items with these [ids] as seen. */
    suspend fun markSeen(ids: Collection<Long>)
}
