package it.polimi.webeep.feature.news.domain.model

import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.sync.domain.model.ChangeType

/**
 * A file that the background sync found new or updated.
 *
 * @property detectedAt When the sync found it, in epoch milliseconds: Moodle does not say when a file was published.
 * @property file The file as it is in the course now; `null` when it is no longer there.
 */
data class NewsItem(
    val id: Long,
    val courseId: Int,
    val courseName: String,
    val filename: String,
    val type: ChangeType,
    val detectedAt: Long,
    val isSeen: Boolean,
    val file: FileResource?
)
