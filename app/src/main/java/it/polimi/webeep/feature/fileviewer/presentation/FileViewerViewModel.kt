package it.polimi.webeep.feature.fileviewer.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.common.resourceOf
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.network.MoodleFileUrlBuilder
import it.polimi.webeep.feature.course.domain.CourseRepository
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.fileviewer.domain.FileContentRepository
import it.polimi.webeep.feature.fileviewer.domain.ReadingPositionRepository
import it.polimi.webeep.feature.fileviewer.domain.ViewerFile
import it.polimi.webeep.feature.fileviewer.domain.findSiblings
import it.polimi.webeep.navigation.FileViewer
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel for file preview. Auth tokens are added only by OkHttp interceptors
 * (pluginfile): no URL in the UI state carries a token.
 *
 * When opened from a course, the files next to the requested one (same folder,
 * or single-file modules of the same section) can be swiped through; their
 * contents load lazily and only the current page and its neighbours stay loaded.
 */
@HiltViewModel
class FileViewerViewModel @Inject constructor(
    private val loader: FileContentRepository,
    private val courseRepository: CourseRepository,
    private val downloadRepository: DownloadRepository,
    private val readingPositions: ReadingPositionRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val route = savedStateHandle.toRoute<FileViewer>()

    private val initialFile = ViewerFile(
        url = MoodleFileUrlBuilder.stripAuthFromUrl(route.url),
        title = route.title,
        mimeType = route.mimeType.orEmpty(),
        timeModified = route.timeModified
    )
    private val courseId: Int? = route.courseId

    private val _uiState = MutableStateFlow(FileViewerUiState(initialFile = initialFile))
    val uiState: StateFlow<FileViewerUiState> = _uiState.asStateFlow()

    private val _effects = Channel<FileViewerEffect>(Channel.BUFFERED)
    val effects: Flow<FileViewerEffect> = _effects.receiveAsFlow()

    private val loadJobs = mutableMapOf<String, Job>()
    private var autoLaunchConsumed = false

    /** Null until the first snapshot, so that nothing is claimed about files before it is known. */
    private var downloads: DownloadSnapshot? = null
    private val downloadables = mutableMapOf<ViewerFile, DownloadableFile>()

    init {
        // Start the requested file right away; siblings resolve in parallel.
        onPageVisible(initialFile)
        viewModelScope.launch { resolveFiles() }
        viewModelScope.launch {
            downloadRepository.snapshot.collect {
                downloads = it
                updateDownloadStates()
            }
        }
    }

    fun onAction(action: FileViewerAction) {
        when (action) {
            is FileViewerAction.PageVisible -> onPageVisible(action.file)
            is FileViewerAction.PageSettled -> onPageSettled(action.index)
            is FileViewerAction.Retry -> retry(action.file)
            is FileViewerAction.PageRead -> savePage(action.file, action.page)
            is FileViewerAction.Download -> download(action.file)
            is FileViewerAction.CancelDownload -> viewModelScope.launch { downloadRepository.cancel(downloadable(action.file)) }
            is FileViewerAction.Share -> withLocalFile(action.file) { local ->
                FileViewerEffect.Share(local, loader.resolveMimeType(action.file), action.file.title)
            }
            is FileViewerAction.OpenWith -> withLocalFile(action.file) { local ->
                FileViewerEffect.OpenExternally(local, loader.resolveMimeType(action.file), action.file.title)
            }
            is FileViewerAction.OpenExternally ->
                _effects.trySend(FileViewerEffect.OpenExternally(action.file, action.mimeType, action.title))
        }
    }

    private suspend fun resolveFiles() {
        val resolved = if (courseId == null) {
            listOf(initialFile) to 0
        } else {
            val siblings = runCatchingCancellable {
                findSiblings(courseRepository.getCachedCourseContents(courseId).first(), initialFile.url)
            }.getOrDefault(emptyList())
            val index = siblings.indexOfFirst { it.url == initialFile.url }
            if (index < 0) {
                listOf(initialFile) to 0
            } else {
                // Keep the title/mime the caller passed for the opened file.
                siblings.toMutableList().also {
                    it[index] = initialFile.copy(size = it[index].size, timeModified = it[index].timeModified)
                } to index
            }
        }
        _uiState.update { it.copy(files = resolved.first, initialIndex = resolved.second) }
        updateDownloadStates()
    }

    private fun onPageVisible(file: ViewerFile) {
        startLoading(file)
    }

    /** A copy that could not be shown must not be served again, so it is dropped before loading anew. */
    private fun retry(file: ViewerFile) {
        evict(file.url)
        startLoading(file, discardCached = true)
    }

    /** The last save is made while the screen is going away, so it must not be cancelled with the ViewModel. */
    private fun savePage(file: ViewerFile, page: Int) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) { readingPositions.save(file.url, page) }
        }
    }

    /**
     * Keeps [index] and its neighbours, drops the rest, and preloads small
     * neighbours so swiping lands on a ready page.
     */
    private fun onPageSettled(index: Int) {
        val list = _uiState.value.files ?: return
        val keep = ((index - 1)..(index + 1)).mapNotNull { list.getOrNull(it)?.url }.toSet()
        (loadJobs.keys - keep).forEach(::evict)
        listOfNotNull(list.getOrNull(index + 1), list.getOrNull(index - 1))
            .filter { it.size in 1..PRELOAD_MAX_BYTES }
            .forEach { startLoading(it) }
    }

    private fun download(file: ViewerFile) {
        val state = _uiState.value.downloadStates[file.url]
        if (state is DownloadState.Queued || state is DownloadState.Downloading) return
        viewModelScope.launch { downloadRepository.enqueue(downloadable(file)) }
    }

    private fun updateDownloadStates() {
        val snapshot = downloads ?: return
        _uiState.update { state ->
            val files = state.files ?: listOf(state.initialFile)
            state.copy(downloadStates = files.associate { it.url to snapshot.stateOf(downloadable(it)) })
        }
    }

    private fun downloadable(file: ViewerFile): DownloadableFile = downloadables.getOrPut(file) {
        DownloadableFile.of(file.url, file.title, file.size, file.timeModified, courseId)
    }

    /** Prepares a local copy of [file] for share / open-with and emits the resulting [effect]. */
    private fun withLocalFile(file: ViewerFile, effect: (File) -> FileViewerEffect) {
        viewModelScope.launch {
            when (val local = localFileFor(file)) {
                is Resource.Success -> _effects.send(effect(local.data))
                is Resource.Error -> _effects.send(FileViewerEffect.ShowMessage(local.error.toViewerError().messageRes))
            }
        }
    }

    /**
     * Local copy for share / open-with, reusing what the page already downloaded if it is still there: a page can outlive
     * its cached file, which the cache or the system may delete.
     */
    private suspend fun localFileFor(file: ViewerFile): Resource<File> {
        _uiState.value.contents[file.url]?.localFile?.takeIf { it.exists() }?.let { return Resource.Success(it) }
        _uiState.update { it.copy(preparingShare = true) }
        return try {
            resourceOf { loader.localCopy(file) }
        } finally {
            _uiState.update { it.copy(preparingShare = false) }
        }
    }

    private fun startLoading(file: ViewerFile, discardCached: Boolean = false) {
        if (file.url in loadJobs) return
        setContent(file, FileContentState.Downloading(0L, null))
        loadJobs[file.url] = viewModelScope.launch {
            if (discardCached) runCatchingCancellable { loader.discardCached(file) }
            loader.load(file).collect { onContent(file, it.toContentState()) }
        }
    }

    private fun onContent(file: ViewerFile, content: FileContentState) {
        setContent(file, content)
        // Only the file the viewer was opened on opens by itself, and only once.
        if (content is FileContentState.External && file.url == initialFile.url && !autoLaunchConsumed) {
            autoLaunchConsumed = true
            _effects.trySend(FileViewerEffect.OpenExternally(content.file, content.mimeType, file.title))
        }
    }

    private fun evict(url: String) {
        loadJobs.remove(url)?.cancel()
        _uiState.update { it.copy(contents = it.contents - url) }
    }

    private fun setContent(file: ViewerFile, content: FileContentState) {
        _uiState.update { it.copy(contents = it.contents + (file.url to content)) }
    }

    private companion object {
        const val PRELOAD_MAX_BYTES = 5L * 1024L * 1024L
    }
}
