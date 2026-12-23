package it.polimi.webeep.feature.search.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.core.di.DefaultDispatcher
import it.polimi.webeep.core.ui.util.STOP_TIMEOUT_MILLIS
import it.polimi.webeep.feature.dashboard.domain.DashboardRepository
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.search.domain.SearchIndex
import it.polimi.webeep.feature.search.domain.SearchRepository
import it.polimi.webeep.feature.search.domain.isSearchable
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import it.polimi.webeep.navigation.FilePreviewTarget
import it.polimi.webeep.navigation.Search
import it.polimi.webeep.navigation.previewTargetFor
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn

/** The route's argument: what is typed takes its place in the saved state. */
private val QUERY_KEY = Search::query.name
private const val DEBOUNCE_MILLIS = 150L

/**
 * Searches the names of everything on the device while the user types. They are read once, when the screen opens, and
 * again only if a course changes meanwhile.
 */
@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    searchRepository: SearchRepository,
    dashboardRepository: DashboardRepository,
    downloadRepository: DownloadRepository,
    private val savedStateHandle: SavedStateHandle,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : ViewModel() {

    /** The text field's value: Compose state, so that typing stays synchronous (no dropped characters or cursor jumps). */
    var query by mutableStateOf(savedStateHandle[QUERY_KEY] ?: "")
        private set

    // Unknown until the names are read, so that a query typed before says that it is waiting. A state of its own: coming back
    // from a file builds it again, and the results stay on screen, where they were, because the last one is still here.
    private val index: StateFlow<SearchIndex?> = combine(
        dashboardRepository.getCoursesFromCache(),
        searchRepository.observeEntries()
    ) { courses, entries -> SearchIndex(courses, entries, TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis())) }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val results: Flow<SearchContent> = combine(
        index,
        // Clearing the field empties the screen at once.
        savedStateHandle.getStateFlow(QUERY_KEY, query).debounce { if (isSearchable(it)) DEBOUNCE_MILLIS else 0L }
    ) { index, query ->
        when {
            !isSearchable(query) -> SearchContent.Idle
            index == null -> SearchContent.Loading
            else -> index.search(query).toContent(query)
        }
    }

    val uiState: StateFlow<SearchUiState> = combine(
        results,
        downloadRepository.snapshot,
        searchRepository.observeMissingCourses()
    ) { content, downloads, missing -> SearchUiState(content = content.withDownloads(downloads), missingCourses = missing) }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), initialState())

    private val _effects = Channel<SearchEffect>(Channel.BUFFERED)
    val effects: Flow<SearchEffect> = _effects.receiveAsFlow()

    /** With a query from the dashboard the first frame must not say that nothing was typed. */
    private fun initialState() = SearchUiState(content = if (isSearchable(query)) SearchContent.Loading else SearchContent.Idle)

    /** Runs the user's [action]. */
    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.QueryChange -> {
                query = action.query
                savedStateHandle[QUERY_KEY] = action.query
            }
            is SearchAction.OpenCourse -> _effects.trySend(SearchEffect.OpenCourse(action.row.courseId))
            is SearchAction.OpenEntry -> _effects.trySend(effectFor(action.row))
        }
    }

    private fun effectFor(row: EntryRow): SearchEffect = when (val target = row.target) {
        SearchTarget.Folder -> SearchEffect.OpenCourse(row.courseId)
        is SearchTarget.Activity -> pageEffect(target.url, row)
        is SearchTarget.Link -> pageEffect(target.url, row)
        is SearchTarget.File -> with(target.file) {
            previewTargetFor(fileUrl, filename, mimeType, timeModified, row.courseId).toEffect()
        }
    }

    /** As the course screen opens the page of a module. */
    private fun pageEffect(url: String, row: EntryRow): SearchEffect =
        previewTargetFor(url, row.title.text, mimeType = "text/html", timeModified = null, courseId = row.courseId).toEffect()

    private fun FilePreviewTarget.toEffect(): SearchEffect = when (this) {
        is FilePreviewTarget.ExternalLink -> SearchEffect.OpenLink(url)
        is FilePreviewTarget.Viewer -> SearchEffect.OpenViewer(route)
    }
}
