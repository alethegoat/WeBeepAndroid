package it.polimi.webeep.feature.course.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.core.common.CachedList
import it.polimi.webeep.core.common.ConnectivityObserver
import it.polimi.webeep.core.common.ContentLanguage
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.RefreshState
import it.polimi.webeep.core.common.waitsForNetwork
import it.polimi.webeep.core.di.DefaultDispatcher
import it.polimi.webeep.core.di.IoDispatcher
import it.polimi.webeep.core.storage.mimeTypeForFileName
import it.polimi.webeep.core.ui.util.STOP_TIMEOUT_MILLIS
import it.polimi.webeep.core.ui.util.toMessageRes
import it.polimi.webeep.feature.course.domain.CourseRepository
import it.polimi.webeep.feature.course.domain.GetCourseContentsUseCase
import it.polimi.webeep.feature.course.domain.model.Section
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.news.domain.CourseNewsRepository
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.navigation.CourseDetail
import it.polimi.webeep.navigation.FilePreviewTarget
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val EXPANDED_FOLDERS_KEY = "expandedFolders"
private const val SEARCH_QUERY_KEY = "searchQuery"

/** What was last loaded, before it is filtered and flattened into [CourseDetailUiState]. */
private sealed interface Loaded {
    data object Loading : Loaded
    data class Sections(val sections: List<SectionUiModel>) : Loaded
    data class Error(val messageRes: Int) : Loaded
}

/** How up to date [Loaded] is. Apart from it, so that none of this rebuilds the rows. */
private data class Freshness(
    val isOnline: Boolean = true,
    val refresh: RefreshState = RefreshState.Done,
    val isRefreshing: Boolean = false,
    val lastUpdatedAt: Long? = null
)

/**
 * Loads the course contents (cache first), builds the filtered rows off the main thread and joins them with the state
 * of the downloads, which run on their own whether or not the screen is open.
 * A load that lacked the network is repeated when the connection returns.
 * Open folders and the search query live in the saved state.
 * Files that are news say so for the whole visit, although they count as seen as soon as the course is on screen.
 */
@HiltViewModel
class CourseDetailViewModel @Inject constructor(
    private val getCourseContentsUseCase: GetCourseContentsUseCase,
    private val downloadRepository: DownloadRepository,
    private val courseRepository: CourseRepository,
    private val newsRepository: CourseNewsRepository,
    private val connectivityObserver: ConnectivityObserver,
    private val contentLanguage: ContentLanguage,
    private val savedStateHandle: SavedStateHandle,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : ViewModel() {

    val courseId: Int = savedStateHandle.toRoute<CourseDetail>().courseId

    /**
     * The search field's value. Compose state, not part of the flow round-trip, so typing stays
     * synchronous (no dropped characters or cursor jumps); [uiState] mirrors it for filtering.
     */
    var searchQuery by mutableStateOf(savedStateHandle[SEARCH_QUERY_KEY] ?: "")
        private set

    private val loaded = MutableStateFlow<Loaded>(Loaded.Loading)
    private val header = MutableStateFlow<CourseHeaderUiModel?>(null)
    private val freshness = MutableStateFlow(Freshness())

    /** The news of this visit, seen or not. */
    private val changes = MutableStateFlow<Map<CourseFileId, ChangeType>>(emptyMap())
    private val isVisible = MutableStateFlow(false)

    /**
     * Open folders, keyed by [folderRootKey] / [folderKey]. Kept in the saved state so folders
     * stay open when coming back from the file viewer.
     */
    private val expandedFolders: Flow<Set<String>> = savedStateHandle
        .getStateFlow(EXPANDED_FOLDERS_KEY, arrayListOf<String>())
        .map { it.toSet() }

    /** Rows are rebuilt off the main thread whenever contents, open folders or the search change. */
    private val screen: Flow<CourseDetailUiState> = combine(
        loaded,
        header,
        expandedFolders,
        savedStateHandle.getStateFlow(SEARCH_QUERY_KEY, searchQuery),
        changes
    ) { loaded, header, folders, query, changes ->
        CourseDetailUiState(
            courseId = courseId,
            header = header,
            content = loaded.toContent(folders, query, changes),
            searchQuery = query,
            expandedFolders = folders
        )
    }

    private val bulkDownload = MutableStateFlow<BulkDownloadPrompt?>(null)

    /** Download progress and freshness are joined afterwards, so they never rebuild the rows. */
    val uiState: StateFlow<CourseDetailUiState> = combine(
        screen,
        downloadRepository.snapshot,
        bulkDownload,
        freshness
    ) { state, downloads, prompt, fresh ->
        state.copy(
            downloads = downloads,
            bulkDownload = prompt,
            isRefreshing = fresh.isRefreshing,
            isOnline = fresh.isOnline,
            refresh = fresh.refresh,
            lastUpdatedAt = fresh.lastUpdatedAt
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            CourseDetailUiState(courseId = courseId, searchQuery = searchQuery)
        )

    private val _effects = Channel<CourseDetailEffect>(Channel.BUFFERED)
    val effects: Flow<CourseDetailEffect> = _effects.receiveAsFlow()

    private var contentsJob: Job? = null

    init {
        loadHeader()
        observeConnectivity()
        observeLastSync()
        observeNews()
        loadContents()
    }

    fun onAction(action: CourseDetailAction) {
        when (action) {
            CourseDetailAction.Retry -> loadContents()
            CourseDetailAction.Refresh -> loadContents(isUserRefresh = true)
            is CourseDetailAction.VisibilityChange -> isVisible.value = action.isVisible
            is CourseDetailAction.ToggleSection -> toggleSection(action.sectionId)
            is CourseDetailAction.ToggleFolder -> toggleFolder(action.key)
            is CourseDetailAction.SearchQueryChange -> updateSearchQuery(action.query)
            is CourseDetailAction.PreviewFile -> previewFile(action.file)
            is CourseDetailAction.DownloadFile -> viewModelScope.launch { downloadRepository.enqueue(action.file.download) }
            is CourseDetailAction.CancelDownload -> viewModelScope.launch { downloadRepository.cancel(action.file.download) }
            is CourseDetailAction.OpenFile -> openFile(action.file)
            is CourseDetailAction.RequestBulkDownload -> askToDownload(action.files)
            CourseDetailAction.ConfirmBulkDownload -> confirmBulkDownload()
            CourseDetailAction.DismissBulkDownload -> bulkDownload.value = null
            is CourseDetailAction.CancelBulkDownload -> viewModelScope.launch { downloadRepository.cancelAll(action.files) }
        }
    }

    private fun askToDownload(files: List<DownloadableFile>) {
        val request = bulkActionFor(files, uiState.value.downloads) as? BulkAction.Download ?: return
        viewModelScope.launch {
            bulkDownload.value = BulkDownloadPrompt(
                files = request.files,
                knownBytes = request.knownBytes,
                hasUnknownSizes = request.hasUnknownSizes,
                freeBytes = downloadRepository.freeSpace()
            )
        }
    }

    private fun confirmBulkDownload() {
        val prompt = bulkDownload.value?.takeUnless { it.notEnoughSpace } ?: return
        bulkDownload.value = null
        // Some may have been downloaded or started while the question was on screen.
        val downloads = uiState.value.downloads
        viewModelScope.launch { downloadRepository.enqueueAll(prompt.files.filter { downloads.stateOf(it).isPending() }) }
    }

    private fun loadHeader() {
        viewModelScope.launch {
            header.value = courseHeaderOf(courseId, courseRepository.getCourseSummary(courseId))
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            connectivityObserver.isOnline.collect { online ->
                val before = freshness.value
                freshness.update { it.copy(isOnline = online) }
                val reconnected = online && !before.isOnline
                if (reconnected && before.refresh.waitsForNetwork) loadContents()
            }
        }
    }

    private fun observeLastSync() {
        viewModelScope.launch {
            courseRepository.getLastSync(courseId).collect { syncedAt -> freshness.update { it.copy(lastUpdatedAt = syncedAt) } }
        }
    }

    private fun observeNews() {
        viewModelScope.launch {
            val contentsOnScreen = combine(isVisible, loaded) { visible, loaded -> visible && loaded is Loaded.Sections }
            combine(newsRepository.observeUnseen(courseId), contentsOnScreen.distinctUntilChanged(), ::Pair)
                .collect { (unseen, onScreen) ->
                    // Kept before they are marked: from then on they are no longer among the unseen.
                    changes.update { it + unseen.changesByFile() }
                    if (onScreen && unseen.isNotEmpty()) newsRepository.markSeen(unseen.map { it.id })
                }
        }
    }

    /** The only way to load: it replaces a load in flight and leaves the contents on screen while it runs. */
    private fun loadContents(isUserRefresh: Boolean = false) {
        contentsJob?.cancel()
        if (loaded.value !is Loaded.Sections) {
            loaded.value = Loaded.Loading
        }
        freshness.update { it.copy(refresh = RefreshState.Running, isRefreshing = isUserRefresh) }
        contentsJob = viewModelScope.launch {
            getCourseContentsUseCase(courseId).collectLatest(::show)
        }
    }

    /** Sections are shown whatever the refresh says; without any, the refresh says why. */
    private suspend fun show(result: CachedList<Section>) {
        val refresh = result.refresh
        if (result.items.isNotEmpty() || refresh == RefreshState.Done) {
            showSections(result.items)
        } else {
            when (refresh) {
                // An empty course already on screen stays there while it is being refreshed.
                RefreshState.Running -> if (loaded.value !is Loaded.Sections) loaded.value = Loaded.Loading
                RefreshState.Offline -> loaded.value = Loaded.Error(DataError.Network.toMessageRes())
                is RefreshState.Failed -> loaded.value = Loaded.Error(refresh.error.toMessageRes())
                RefreshState.Done -> Unit
            }
        }
        freshness.update { it.copy(refresh = refresh, isRefreshing = it.isRefreshing && refresh == RefreshState.Running) }
    }

    private suspend fun showSections(sections: List<Section>) {
        val previous = (loaded.value as? Loaded.Sections)?.sections.orEmpty()
        val uiSections = withContext(ioDispatcher) {
            val context = FileTextContext(
                now = System.currentTimeMillis(),
                zone = ZoneId.systemDefault(),
                // Dates are written in the language of the texts, which is not always the device's.
                locale = Locale.forLanguageTag(contentLanguage.current())
            )
            sections.toUiModels(previous.expansionById(), courseId, context)
        }
        loaded.value = Loaded.Sections(uiSections)
    }

    private fun Loaded.toContent(folders: Set<String>, query: String, changes: Map<CourseFileId, ChangeType>): CourseDetailContent =
        when (this) {
            Loaded.Loading -> CourseDetailContent.Loading
            is Loaded.Error -> CourseDetailContent.Error(messageRes)
            is Loaded.Sections ->
                if (sections.isEmpty()) {
                    CourseDetailContent.Empty
                } else {
                    CourseDetailContent.Content(buildCourseListItems(sections.withChanges(changes), folders, query))
                }
        }

    private fun toggleSection(sectionId: Int) {
        updateSections { sections ->
            sections.map { if (it.id == sectionId) it.copy(isExpanded = !it.isExpanded) else it }
        }
    }

    private fun updateSearchQuery(query: String) {
        searchQuery = query
        savedStateHandle[SEARCH_QUERY_KEY] = query
    }

    private fun toggleFolder(key: String) {
        val current = savedStateHandle.get<ArrayList<String>>(EXPANDED_FOLDERS_KEY).orEmpty()
        val updated = if (key in current) current - key else current + key
        savedStateHandle[EXPANDED_FOLDERS_KEY] = ArrayList(updated)
    }

    private fun previewFile(file: FileUiModel) {
        _effects.trySend(
            when (val target = previewTargetFor(file, courseId)) {
                is FilePreviewTarget.ExternalLink -> CourseDetailEffect.OpenLink(target.url)
                is FilePreviewTarget.Viewer -> CourseDetailEffect.OpenViewer(target.route)
            }
        )
    }

    /** The ViewModel only locates the finished copy; starting the chooser is the route's job. */
    private fun openFile(file: FileUiModel) {
        viewModelScope.launch {
            val local = downloadRepository.downloadedCopy(file.download) ?: return@launch
            _effects.send(CourseDetailEffect.OpenFile(local, mimeTypeForFileName(local.name), file.filename))
        }
    }

    private fun updateSections(transform: (List<SectionUiModel>) -> List<SectionUiModel>) {
        loaded.update { current ->
            if (current is Loaded.Sections) Loaded.Sections(transform(current.sections)) else current
        }
    }
}
