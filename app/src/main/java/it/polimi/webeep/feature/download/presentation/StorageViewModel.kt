package it.polimi.webeep.feature.download.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import it.polimi.webeep.core.common.CourseTitleParser
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.di.DefaultDispatcher
import it.polimi.webeep.core.ui.components.courseArtKey
import it.polimi.webeep.core.ui.util.STOP_TIMEOUT_MILLIS
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.download.domain.model.StoredFile
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Groups the downloads by course and deletes them once the user has confirmed. */
@HiltViewModel
class StorageViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : ViewModel() {

    private val pendingDelete = MutableStateFlow<DeleteTarget?>(null)

    private val content = downloadRepository.storedFiles
        .map { files -> contentOf(files, downloadRepository.freeSpace()) }
        // A question about files that are gone is withdrawn, so that it cannot come back with new ones.
        .onEach { content -> pendingDelete.update { target -> target?.takeIf { content.has(it) } } }

    val uiState: StateFlow<StorageUiState> = combine(content, pendingDelete) { content, target ->
        StorageUiState(content, target?.takeIf { content.has(it) })
    }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), StorageUiState())

    fun onAction(action: StorageAction) {
        when (action) {
            is StorageAction.RequestDelete -> pendingDelete.value = action.target
            StorageAction.DismissDelete -> pendingDelete.value = null
            StorageAction.ConfirmDelete -> confirmDelete()
        }
    }

    private fun confirmDelete() {
        val target = pendingDelete.value ?: return
        pendingDelete.value = null
        val files = uiState.value.content as? StorageContent.Files ?: return
        viewModelScope.launch {
            when (target) {
                // Leaving the screen must not leave some of the files behind. Logout needs to know when this fails;
                // here the list simply keeps what is still recorded.
                DeleteTarget.All -> withContext(NonCancellable) { runCatchingCancellable { downloadRepository.clearAll() } }
                is DeleteTarget.Course -> files.courses.firstOrNull { it.courseId == target.courseId }?.let {
                    downloadRepository.deleteCopies(it.localNames)
                }
            }
        }
    }

    private fun contentOf(files: List<StoredFile>, freeBytes: Long): StorageContent {
        if (files.isEmpty()) return StorageContent.Empty
        val courses = files
            .groupBy { file -> file.courseId.takeIf { file.courseName != null } }
            .map { (courseId, rows) ->
                val fullName = rows.first().courseName?.takeIf { courseId != null }
                CourseStorage(
                    courseId = courseId,
                    title = fullName?.let { CourseTitleParser.parse(it).name },
                    sizeBytes = rows.sumOf { it.sizeBytes },
                    localNames = rows.map { it.localName },
                    artKey = fullName?.let(::courseArtKey)
                )
            }
            .sortedWith(compareBy<CourseStorage> { it.courseId == null }.thenByDescending { it.sizeBytes }.thenBy { it.title })
        return StorageContent.Files(files.size, files.sumOf { it.sizeBytes }, freeBytes, courses)
    }

    private fun StorageContent.has(target: DeleteTarget): Boolean = this is StorageContent.Files &&
        (target is DeleteTarget.All || courses.any { it.courseId == (target as DeleteTarget.Course).courseId })
}
