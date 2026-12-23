package it.polimi.webeep.feature.deadlines.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.core.common.CachedList
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.common.waitsForNetwork
import it.polimi.webeep.core.ui.util.toMessageRes
import it.polimi.webeep.feature.deadlines.domain.DeadlinesRepository
import it.polimi.webeep.feature.deadlines.domain.GetDeadlinesUseCase
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Loads the deadlines, cache first. A load that lacked the network is repeated when the connection returns. */
@HiltViewModel
class DeadlinesViewModel @Inject constructor(
    private val getDeadlines: GetDeadlinesUseCase,
    repository: DeadlinesRepository,
    connectivityObserver: ConnectivityObserver
) : ViewModel() {

    private var loadJob: Job? = null

    private val _uiState = MutableStateFlow(DeadlinesUiState())
    val uiState: StateFlow<DeadlinesUiState> = _uiState.asStateFlow()

    private val _effects = Channel<DeadlinesEffect>(Channel.BUFFERED)
    val effects: Flow<DeadlinesEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch { connectivityObserver.isOnline.collect(::onConnectivity) }
        viewModelScope.launch {
            repository.observeLastSync().collect { syncedAt -> _uiState.update { it.copy(lastUpdatedAt = syncedAt) } }
        }
        load()
    }

    fun onAction(action: DeadlinesAction) {
        when (action) {
            DeadlinesAction.Refresh -> load(isUserRefresh = true)
            DeadlinesAction.Retry -> load()
            is DeadlinesAction.OpenDeadline -> action.deadline.url?.let { _effects.trySend(DeadlinesEffect.OpenLink(it)) }
        }
    }

    private fun onConnectivity(online: Boolean) {
        val state = _uiState.value
        _uiState.update { it.copy(isOnline = online) }
        if (online && !state.isOnline && state.refresh.waitsForNetwork) load()
    }

    /** The only way to load: it replaces a load in flight and leaves the list on screen while it runs. */
    private fun load(isUserRefresh: Boolean = false) {
        loadJob?.cancel()
        _uiState.update {
            it.copy(
                content = it.content as? DeadlinesContent.Items ?: DeadlinesContent.Loading,
                refresh = RefreshState.Running,
                isRefreshing = isUserRefresh
            )
        }
        loadJob = viewModelScope.launch { getDeadlines().collect(::show) }
    }

    private fun show(result: CachedList<Deadline>) {
        val rows = result.items.map { it.toUiModel() }
        _uiState.update {
            it.copy(
                content = it.contentFor(rows, result.refresh),
                refresh = result.refresh,
                isRefreshing = it.isRefreshing && result.refresh == RefreshState.Running
            )
        }
    }

    /** The deadlines are shown whatever the refresh says; without any, the refresh says why. */
    private fun DeadlinesUiState.contentFor(rows: List<DeadlineUiModel>, refresh: RefreshState): DeadlinesContent {
        val items = DeadlinesContent.Items(rows)
        if (rows.isNotEmpty()) return items
        return when (refresh) {
            RefreshState.Done -> items
            // "Nothing to do", already on screen, stays there while it is being refreshed.
            RefreshState.Running -> if (content is DeadlinesContent.Items) items else DeadlinesContent.Loading
            RefreshState.Offline -> DeadlinesContent.Error(DataError.Network.toMessageRes())
            is RefreshState.Failed -> DeadlinesContent.Error(refresh.error.toMessageRes())
        }
    }

    private fun Deadline.toUiModel() = DeadlineUiModel(
        id = eventId,
        name = name,
        courseTitle = CourseTitleParser.parse(courseName).name,
        modName = modName,
        dueAt = dueAt,
        url = url
    )
}
