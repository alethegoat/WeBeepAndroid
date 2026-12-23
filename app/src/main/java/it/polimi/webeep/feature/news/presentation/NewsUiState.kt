package it.polimi.webeep.feature.news.presentation

import androidx.compose.runtime.Immutable
import it.polimi.webeep.feature.course.domain.model.FileResource
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import java.time.LocalDate

/** Everything the news screen draws. */
@Immutable
data class NewsUiState(val content: NewsContent = NewsContent.Loading) {
    val hasUnseen: Boolean
        get() = content is NewsContent.Days && content.days.any { day -> day.courses.any { course -> course.files.any { it.isUnseen } } }
}

/** The stages of the list. */
@Immutable
sealed interface NewsContent {
    /** The stored news have not been read yet. */
    data object Loading : NewsContent

    /** No file has changed in the last two months, or since the app was installed. */
    data object Empty : NewsContent

    /** The [days] with news, latest first. */
    data class Days(val days: List<NewsDay>) : NewsContent
}

/** What the sync found on [date], course by course, latest first. */
@Immutable
data class NewsDay(val date: LocalDate, val courses: List<NewsCourse>)

/** The files of a course that changed on the same day. */
@Immutable
data class NewsCourse(val courseId: Int, val title: String, val files: List<NewsFile>)

/**
 * A row of the list.
 *
 * @property isUnseen it was not seen before this visit, or has not been opened during it.
 * @property file what a tap opens; null when the file is no longer in the course.
 */
@Immutable
data class NewsFile(
    val id: Long,
    val courseId: Int,
    val filename: String,
    val change: ChangeType,
    val detectedAt: Long,
    val isUnseen: Boolean,
    val file: FileResource?
)
