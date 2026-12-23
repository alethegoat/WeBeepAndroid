package it.polimi.webeep.feature.news.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.core.di.DefaultDispatcher
import it.polimi.webeep.core.ui.util.STOP_TIMEOUT_MILLIS
import it.polimi.webeep.feature.news.domain.CourseNewsRepository
import it.polimi.webeep.feature.news.domain.model.NewsItem
import it.polimi.webeep.navigation.FilePreviewTarget
import it.polimi.webeep.navigation.previewTargetFor
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Groups the news by day and course. A row counts as seen once it has been on screen, which clears it from the badges, but
 * it keeps its mark until it is opened or the visit ends: the user would otherwise never see which ones are new.
 */
@HiltViewModel
class NewsViewModel @Inject constructor(
    private val newsRepository: CourseNewsRepository,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : ViewModel() {

    /** The rows seen for the first time in this visit. */
    private val justSeen = MutableStateFlow<Set<Long>>(emptySet())

    val uiState: StateFlow<NewsUiState> = combine(newsRepository.observeNews(), justSeen) { items, justSeen ->
        NewsUiState(if (items.isEmpty()) NewsContent.Empty else NewsContent.Days(items.toDays(justSeen, ZoneId.systemDefault())))
    }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), NewsUiState())

    private val _effects = Channel<NewsEffect>(Channel.BUFFERED)
    val effects: Flow<NewsEffect> = _effects.receiveAsFlow()

    fun onAction(action: NewsAction) {
        when (action) {
            is NewsAction.FilesShown -> markShown(action.ids)
            is NewsAction.OpenFile -> open(action.file)
            NewsAction.MarkAllSeen -> markAllSeen()
        }
    }

    private fun markShown(ids: Set<Long>) {
        val newlySeen = unseenIds().intersect(ids) - justSeen.value
        if (newlySeen.isEmpty()) return
        // First, so that the row never loses its mark in between.
        justSeen.update { it + newlySeen }
        viewModelScope.launch { newsRepository.markSeen(newlySeen) }
    }

    private fun markAllSeen() {
        val unseen = unseenIds()
        viewModelScope.launch {
            newsRepository.markSeen(unseen)
            justSeen.value = emptySet()
        }
    }

    private fun open(file: NewsFile) {
        if (file.isUnseen) {
            viewModelScope.launch {
                newsRepository.markSeen(listOf(file.id))
                justSeen.update { it - file.id }
            }
        }
        _effects.trySend(effectFor(file))
    }

    private fun effectFor(file: NewsFile): NewsEffect {
        val resource = file.file ?: return NewsEffect.OpenCourse(file.courseId)
        val target = previewTargetFor(resource.fileUrl, resource.filename, resource.mimeType, resource.timeModified, file.courseId)
        return when (target) {
            is FilePreviewTarget.ExternalLink -> NewsEffect.OpenLink(target.url)
            is FilePreviewTarget.Viewer -> NewsEffect.OpenViewer(target.route)
        }
    }

    private fun unseenIds(): Set<Long> {
        val days = (uiState.value.content as? NewsContent.Days)?.days.orEmpty()
        return days.flatMap { it.courses }.flatMap { it.files }.filter { it.isUnseen }.map { it.id }.toSet()
    }
}

/** Keeps the order of the items, newest first, for the days and for the courses in each. */
private fun List<NewsItem>.toDays(justSeen: Set<Long>, zone: ZoneId): List<NewsDay> =
    groupBy { Instant.ofEpochMilli(it.detectedAt).atZone(zone).toLocalDate() }
        .map { (date, items) ->
            NewsDay(
                date = date,
                courses = items.groupBy { it.courseId }.map { (courseId, news) ->
                    NewsCourse(
                        courseId = courseId,
                        title = CourseTitleParser.parse(news.first().courseName).name,
                        files = news.map { it.toRow(isUnseen = !it.isSeen || it.id in justSeen) }
                    )
                }
            )
        }

private fun NewsItem.toRow(isUnseen: Boolean) = NewsFile(
    id = id,
    courseId = courseId,
    filename = filename,
    change = type,
    detectedAt = detectedAt,
    isUnseen = isUnseen,
    file = file
)
