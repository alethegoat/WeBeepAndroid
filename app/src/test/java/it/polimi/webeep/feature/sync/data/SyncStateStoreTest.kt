package it.polimi.webeep.feature.sync.data

import android.app.Application
import it.polimi.webeep.feature.sync.domain.PendingChanges
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.feature.sync.domain.model.CourseChanges
import it.polimi.webeep.feature.sync.domain.model.FileChange
import it.polimi.webeep.feature.sync.domain.model.FileEntry
import it.polimi.webeep.feature.sync.domain.model.SyncState
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SyncStateStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun store(file: File) = SyncStateStore({ file }, Dispatchers.Unconfined)

    @Test
    fun `state survives a new store instance`() = runTest {
        val file = File(tempFolder.root, SyncStateStore.FILE_NAME)
        val snapshot = listOf(FileEntry(10, "/", "a.pdf", 100L, 1_000L))
        val pending = listOf(CourseChanges(7, "Analisi", listOf(FileChange(10, "/", "a.pdf", ChangeType.ADDED))))

        store(file).update { it.copy(snapshots = mapOf(7 to snapshot), pending = pending) to Unit }

        val reloaded = store(file).update { it to it }
        assertEquals(mapOf(7 to snapshot), reloaded.snapshots)
        assertEquals(pending, reloaded.pending)
    }

    @Test
    fun `corrupt file falls back to an empty state`() = runTest {
        val file = File(tempFolder.root, SyncStateStore.FILE_NAME).apply { writeText("{not json") }

        assertEquals(SyncState(), store(file).update { it to it })
    }

    @Test
    fun `clear deletes the file`() = runTest {
        val file = File(tempFolder.root, SyncStateStore.FILE_NAME)
        val store = store(file)
        store.update { it.copy(snapshots = mapOf(1 to emptyList())) to Unit }

        store.clear()

        assertFalse(file.exists())
    }

    @Test
    fun `a file written by an earlier version is read and written back unchanged`() = runTest {
        val file = File(tempFolder.root, SyncStateStore.FILE_NAME).apply { writeText(EARLIER_VERSION_FILE) }
        val change = FileChange(10, "/", "a.pdf", ChangeType.ADDED)
        val expected = SyncState(
            snapshots = mapOf(7 to listOf(FileEntry(10, "/", "a.pdf", 100L, 1_000L))),
            undelivered = listOf(CourseChanges(7, "Analisi", listOf(change))),
            pending = listOf(CourseChanges(8, "Fisica", listOf(change.copy(type = ChangeType.UPDATED)))),
            lastCheckAt = 1_000L
        )

        assertEquals(expected, store(file).update { it to it })

        store(file).update { SyncState() to Unit }
        store(file).update { expected to Unit }
        assertEquals(EARLIER_VERSION_FILE, file.readText())
    }

    @Test
    fun `a write that fails keeps the old content and throws`() = runTest {
        val file = File(tempFolder.root, SyncStateStore.FILE_NAME).apply { writeText(EARLIER_VERSION_FILE) }
        // A non-empty directory where AtomicFile writes the new content.
        File(tempFolder.root, "${SyncStateStore.FILE_NAME}.new/blocker").mkdirs()

        val failure = runCatching { store(file).update { it.copy(lastCheckAt = 2_000L) to Unit } }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(EARLIER_VERSION_FILE, file.readText())
    }

    @Test
    fun `every clear is counted, also without a file`() = runTest {
        val store = store(File(tempFolder.root, SyncStateStore.FILE_NAME))

        repeat(2) { store.clear() }

        assertEquals(2, store.clearCount)
    }

    @Test
    fun `clear also removes the temporary file of earlier versions`() = runTest {
        val file = File(tempFolder.root, SyncStateStore.FILE_NAME).apply { writeText(EARLIER_VERSION_FILE) }
        val leftover = File(tempFolder.root, "${SyncStateStore.FILE_NAME}.tmp").apply { writeText("{") }

        store(file).clear()

        assertFalse(file.exists())
        assertFalse(leftover.exists())
    }

    @Test
    fun `undelivered changes and last check survive a new store instance`() = runTest {
        val file = File(tempFolder.root, SyncStateStore.FILE_NAME)
        val undelivered = listOf(CourseChanges(7, "Analisi", listOf(FileChange(10, "/", "a.pdf", ChangeType.ADDED))))

        store(file).update { it.copy(undelivered = undelivered, lastCheckAt = 1_000L) to Unit }

        val reloaded = store(file).update { it to it }
        assertEquals(undelivered, reloaded.undelivered)
        assertEquals(1_000L, reloaded.lastCheckAt)
    }

    @Test
    fun `lastCheckAt emits the new value after an update`() = runTest {
        val store = store(File(tempFolder.root, SyncStateStore.FILE_NAME))
        assertEquals(null, store.lastCheckAt.first())

        store.update { it.copy(lastCheckAt = 5_000L) to Unit }

        assertEquals(5_000L, store.lastCheckAt.first())
    }

    @Test
    fun `appendChanges merges into the same course and adds new courses`() {
        val a = FileChange(10, "/", "a.pdf", ChangeType.ADDED)
        val b = FileChange(10, "/", "b.pdf", ChangeType.UPDATED)
        val c = FileChange(20, "/", "c.pdf", ChangeType.ADDED)
        val existing = listOf(CourseChanges(1, "Uno", listOf(a)))

        val sameCourse = PendingChanges.append(existing, CourseChanges(1, "Uno", listOf(b)))
        val otherCourse = PendingChanges.append(existing, CourseChanges(2, "Due", listOf(c)))
        val nothing = PendingChanges.append(existing, CourseChanges(3, "Tre", emptyList()))

        assertEquals(listOf(CourseChanges(1, "Uno", listOf(b, a))), sameCourse)
        assertEquals(listOf(CourseChanges(1, "Uno", listOf(a)), CourseChanges(2, "Due", listOf(c))), otherCourse)
        assertEquals(existing, nothing)
    }

    @Test
    fun `mergePending drops dismissed notifications and accumulates visible ones`() {
        val a = FileChange(10, "/", "a.pdf", ChangeType.ADDED)
        val b = FileChange(10, "/", "b.pdf", ChangeType.ADDED)
        val c = FileChange(20, "/", "c.pdf", ChangeType.UPDATED)
        val pending = listOf(CourseChanges(1, "Visible", listOf(a)), CourseChanges(2, "Dismissed", listOf(c)))
        val fresh = listOf(CourseChanges(1, "Visible", listOf(b)), CourseChanges(3, "Other", emptyList()))

        val merged = PendingChanges.mergePending(pending, activeIds = setOf(1), fresh = fresh)

        assertEquals(listOf(CourseChanges(1, "Visible", listOf(b, a))), merged)
    }

    private companion object {
        const val EARLIER_VERSION_FILE =
            """{"snapshots":{"7":[{"moduleId":10,"filepath":"/","filename":"a.pdf","timeModified":100,"fileSize":1000}]},""" +
                """"undelivered":[{"courseId":7,"courseName":"Analisi",""" +
                """"changes":[{"moduleId":10,"filepath":"/","filename":"a.pdf","type":"ADDED"}]}],""" +
                """"pending":[{"courseId":8,"courseName":"Fisica",""" +
                """"changes":[{"moduleId":10,"filepath":"/","filename":"a.pdf","type":"UPDATED"}]}],""" +
                """"lastCheckAt":1000}"""
    }
}
