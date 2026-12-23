package it.polimi.webeep.feature.download.presentation

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import it.polimi.webeep.feature.download.domain.model.StoredFile
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeDownloadRepository
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class StorageViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val downloads = FakeDownloadRepository()

    private val analisi = "000001 - ANALISI MATEMATICA (ROSSI MARIO) [2026-27]"

    private val files = listOf(
        StoredFile("a1", 10L, 1, analisi),
        StoredFile("b1", 100L, 2, "Fisica"),
        StoredFile("a2", 10L, 1, analisi),
        StoredFile("left", 500L, 3, null),
        StoredFile("unknown", 1L, null, null)
    )

    private fun viewModel() = StorageViewModel(downloads, UnconfinedTestDispatcher())

    private suspend fun ReceiveTurbine<StorageUiState>.awaitFiles(): StorageUiState {
        var state = awaitItem()
        while (state.content !is StorageContent.Files) state = awaitItem()
        return state
    }

    @Test
    fun `files are grouped by course, biggest first, with the unknown ones last`() = runTest {
        downloads.storedFiles.value = files
        downloads.free = 1_000L

        viewModel().uiState.test {
            assertEquals(
                StorageContent.Files(
                    fileCount = 5,
                    totalBytes = 621L,
                    freeBytes = 1_000L,
                    courses = listOf(
                        CourseStorage(2, "Fisica", 100L, listOf("b1"), artKey = "Fisica"),
                        CourseStorage(1, "Analisi Matematica", 20L, listOf("a1", "a2"), artKey = "000001"),
                        CourseStorage(null, null, 501L, listOf("left", "unknown"))
                    )
                ),
                awaitFiles().content
            )
        }
    }

    @Test
    fun `no file means empty`() = runTest {
        viewModel().uiState.test {
            assertEquals(StorageContent.Empty, expectMostRecentItem().content)
        }
    }

    @Test
    fun `a confirmed deletion removes the files of that course only`() = runTest {
        downloads.storedFiles.value = files
        val vm = viewModel()

        vm.uiState.test {
            awaitFiles()
            vm.onAction(StorageAction.RequestDelete(DeleteTarget.Course(1)))
            assertEquals(DeleteTarget.Course(1), awaitItem().pendingDelete)
            assertEquals(emptyList<String>(), downloads.deleted)

            vm.onAction(StorageAction.ConfirmDelete)

            assertNull(awaitItem().pendingDelete)
            assertEquals(listOf("a1", "a2"), downloads.deleted)
        }
    }

    @Test
    fun `the other files can be deleted together`() = runTest {
        downloads.storedFiles.value = files
        val vm = viewModel()

        vm.uiState.test {
            awaitFiles()
            vm.onAction(StorageAction.RequestDelete(DeleteTarget.Course(null)))
            vm.onAction(StorageAction.ConfirmDelete)

            assertEquals(listOf("left", "unknown"), downloads.deleted)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `deleting everything clears the downloads`() = runTest {
        downloads.storedFiles.value = files
        val vm = viewModel()

        vm.uiState.test {
            awaitFiles()
            vm.onAction(StorageAction.RequestDelete(DeleteTarget.All))
            vm.onAction(StorageAction.ConfirmDelete)

            assertEquals(1, downloads.clears)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a deletion that fails keeps the list on screen`() = runTest {
        downloads.storedFiles.value = files
        downloads.clearFailure = IllegalStateException("database")
        val vm = viewModel()

        vm.uiState.test {
            awaitFiles()
            vm.onAction(StorageAction.RequestDelete(DeleteTarget.All))
            vm.onAction(StorageAction.ConfirmDelete)

            val state = expectMostRecentItem()
            assertNull(state.pendingDelete)
            assertEquals(5, (state.content as StorageContent.Files).fileCount)
        }
    }

    @Test
    fun `dismissing keeps the files`() = runTest {
        downloads.storedFiles.value = files
        val vm = viewModel()

        vm.uiState.test {
            awaitFiles()
            vm.onAction(StorageAction.RequestDelete(DeleteTarget.All))
            vm.onAction(StorageAction.DismissDelete)
            vm.onAction(StorageAction.ConfirmDelete)

            assertEquals(0, downloads.clears)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a question about files that are gone is withdrawn for good`() = runTest {
        downloads.storedFiles.value = files
        val vm = viewModel()

        vm.uiState.test {
            awaitFiles()
            vm.onAction(StorageAction.RequestDelete(DeleteTarget.Course(2)))
            awaitItem()

            downloads.storedFiles.value = files.filter { it.courseId != 2 }
            assertNull(expectMostRecentItem().pendingDelete)
            downloads.storedFiles.value = files
            assertNull(expectMostRecentItem().pendingDelete)
        }
    }
}
