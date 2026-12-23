package it.polimi.webeep.feature.download.data

import android.app.Application
import it.polimi.webeep.core.database.entity.CourseEntity
import it.polimi.webeep.core.database.entity.CourseModuleEntity
import it.polimi.webeep.core.database.entity.CourseSectionEntity
import it.polimi.webeep.core.database.entity.DownloadEntity
import it.polimi.webeep.core.database.entity.ModuleContentEntity
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadStorageTest {

    private val env = DownloadTestEnvironment()

    @After
    fun tearDown() = env.close()

    @Test
    fun `a committed file is on disk and recorded`() = runBlocking {
        val storage = env.storage()
        val file = resourceFile()

        assertTrue(storage.save(file, "hello"))

        assertEquals(listOf(file.localName), env.names())
        assertEquals("hello", storage.copyOf(file.key)!!.readText())
        val copy = storage.observeCopies().first().getValue(file.key)
        assertEquals(5L, copy.sizeBytes)
        assertEquals(100L, copy.timeModified)
        assertEquals(7, env.dao.getAll().single().courseId)
    }

    @Test
    fun `an empty transfer is not committed`() = runBlocking {
        val storage = env.storage()

        assertFalse(storage.save(resourceFile(), ""))

        assertTrue(env.dao.getAll().isEmpty())
    }

    @Test
    fun `a hostile name stays inside the directory`() = runBlocking {
        val storage = env.storage()
        val file = DownloadableFile.of("https://webeep.polimi.it/webservice/pluginfile.php/1/a", "../../evil.pdf")

        assertTrue(storage.save(file))

        val saved = storage.copyOf(file.key)!!
        assertEquals(env.directory.canonicalPath, saved.parentFile!!.canonicalPath)
        assertFalse(File(env.context.filesDir, "evil.pdf").exists())
        storage.discard("../outside")
        assertTrue(saved.exists())
    }

    @Test
    fun `a new version replaces the older one`() = runBlocking {
        val storage = env.storage()
        val old = resourceFile(revision = 1, time = 100L)
        val new = resourceFile(revision = 2, time = 200L)

        storage.save(old, "old")
        storage.save(new, "new")

        assertEquals(listOf(new.localName), env.names())
        assertEquals(listOf(new.localName), env.dao.getAll().map { it.localName })
        assertEquals("new", storage.copyOf(old.key)!!.readText())
    }

    @Test
    fun `the current copy is found after the module was edited but not after the file changed`() = runBlocking {
        val storage = env.storage()
        storage.save(resourceFile(revision = 1, time = 100L), "saved")

        assertEquals("saved", storage.currentCopyOf(resourceFile(revision = 2, time = 100L))!!.readText())
        assertNull(storage.currentCopyOf(resourceFile(revision = 2, time = 200L)))
    }

    @Test
    fun `a discarded writer can neither commit nor write`() = runBlocking {
        val storage = env.storage()
        val file = resourceFile()
        val partial = storage.open(file)!!
        val output = partial.openOutput(append = false)
        output.write(1)

        storage.discard(file.localName)

        assertThrows(java.io.IOException::class.java) { output.write(2) }
        assertThrows(RevokedDownloadException::class.java) { runBlocking { partial.openOutput(append = true) } }
        assertFalse(storage.commit(partial))
        assertTrue(env.names().isEmpty())
    }

    @Test
    fun `a newer writer takes the file from the earlier one`() = runBlocking {
        val storage = env.storage()
        val file = resourceFile()
        val first = storage.open(file)!!
        first.openOutput(append = false).use { it.write("stale".toByteArray()) }

        val second = storage.open(file)!!

        assertFalse(storage.commit(first))
        assertThrows(RevokedDownloadException::class.java) { runBlocking { first.discard() } }
        second.openOutput(append = false).use { it.write("fresh".toByteArray()) }
        assertTrue(storage.commit(second))
        assertEquals("fresh", storage.copyOf(file.key)!!.readText())
    }

    @Test
    fun `nothing written before a wipe can appear after it`() = runBlocking {
        val storage = env.storage()
        storage.save(resourceFile(id = 2), "previous user")
        val partial = storage.open(resourceFile())!!
        partial.openOutput(append = false).use { it.write("previous user".toByteArray()) }
        partial.storeEtag("\"a\"")

        storage.clear()

        assertFalse(storage.commit(partial))
        assertThrows(RevokedDownloadException::class.java) { runBlocking { partial.openOutput(append = false) } }
        assertTrue(env.names().isEmpty())
        assertTrue(env.dao.getAll().isEmpty())
    }

    @Test
    fun `saving a file never deletes others, however much they take`() = runBlocking {
        val storage = env.storage()
        env.directory.mkdirs()
        // Sparse: larger than the budget older versions enforced, without writing it.
        RandomAccessFile(File(env.directory, "big.bin"), "rw").use { it.setLength(600L * 1024L * 1024L) }
        storage.save(resourceFile(id = 1), "1111")

        storage.save(resourceFile(id = 2), "2222")

        assertEquals(3, env.names().size)
        assertEquals(3, env.dao.getAll().size)
    }

    @Test
    fun `deleting removes only the files and records asked for`() = runBlocking {
        val storage = env.storage()
        val gone = resourceFile(id = 1)
        val kept = resourceFile(id = 2)
        storage.save(gone)
        storage.save(kept)

        storage.delete(listOf(gone.localName))

        assertEquals(listOf(kept.localName), env.names())
        assertEquals(listOf(kept.localName), env.dao.getAll().map { it.localName })
    }

    @Test
    fun `deleting a hostile name stays inside the directory`() = runBlocking {
        val storage = env.storage()
        storage.save(resourceFile())
        val outside = File(env.context.filesDir, "outside").apply { writeText("keep") }

        storage.delete(listOf("../outside", "..", ".", ""))

        assertTrue(outside.exists())
        assertEquals(1, env.names().size)
        assertEquals(1, env.dao.getAll().size)
    }

    @Test
    fun `a running download survives a deletion`() = runBlocking {
        val storage = env.storage()
        val old = resourceFile(time = 100L)
        storage.save(old, "old")
        val partial = storage.open(resourceFile(revision = 2, time = 200L))!!
        partial.openOutput(append = false).use { it.write(1) }

        storage.delete(listOf(old.localName, partial.part.name))

        assertEquals(listOf(partial.part.name), env.names())
        assertTrue(storage.commit(partial))
    }

    @Test
    fun `more records than one statement can take are deleted`() = runBlocking {
        val storage = env.storage()
        env.directory.mkdirs()
        val names = (1..1_200).map { "file$it" }
        names.forEach { File(env.directory, it).writeText("x") }
        storage.reconcile()

        storage.delete(names)

        assertTrue(env.names().isEmpty())
        assertTrue(env.dao.getAll().isEmpty())
    }

    @Test
    fun `available space keeps a margin and is never negative`() = runBlocking {
        val storage = env.storage()

        env.freeSpace = FREE_SPACE_MARGIN_BYTES + 5L
        assertEquals(5L, storage.availableSpace())
        env.freeSpace = 1L
        assertEquals(0L, storage.availableSpace())
    }

    @Test
    fun `reconcile records a file that matches a cached one`() = runBlocking {
        val file = resourceFile(time = 300L)
        cacheContent(file, time = 300L)
        place(file.localName, "old download")

        env.storage().reconcile()

        val row = env.dao.getAll().single()
        assertEquals(file.key, row.fileKey)
        assertEquals(7, row.courseId)
        assertEquals("notes.pdf", row.displayName)
        assertEquals(300L, row.timeModified)
    }

    @Test
    fun `reconcile records an unmatched file without a key`() = runBlocking {
        place("Lecture-0123456789ab.pdf", "x")

        val storage = env.storage()
        storage.reconcile()

        val row = env.dao.getAll().single()
        assertNull(row.fileKey)
        assertNull(row.courseId)
        assertEquals("Lecture.pdf", row.displayName)
        assertTrue(storage.observeCopies().first().isEmpty())
    }

    @Test
    fun `reconcile matches an unmatched record once the course is cached`() = runBlocking {
        val file = resourceFile()
        place(file.localName, "x")
        env.storage().reconcile()
        assertNull(env.dao.getAll().single().fileKey)

        cacheContent(file, time = 100L)
        env.storage().reconcile()

        assertEquals(file.key, env.dao.getAll().single().fileKey)
    }

    @Test
    fun `reconcile lists the directory once however many files there are`() = runBlocking {
        val files = (1..5).map { resourceFile(id = it, name = "notes$it.pdf") }
        env.storage().let { storage -> files.forEach { storage.save(it) } }
        File(env.directory, "old.part").apply { writeText("half") }.setLastModified(env.now - TimeUnit.DAYS.toMillis(8))
        env.listings = 0

        val storage = env.storage()
        storage.reconcile()
        files.forEach { assertNotNull(storage.copyOf(it.key)) }

        assertEquals(1, env.listings)
        assertEquals(files.map { it.localName }.sorted(), env.names())
        assertEquals(5, env.dao.getAll().size)
    }

    @Test
    fun `reconcile drops a record without a file`() = runBlocking {
        env.dao.upsert(DownloadEntity("gone.pdf", "key", 1, "gone.pdf", 3, null, 1))

        env.storage().reconcile()

        assertTrue(env.dao.getAll().isEmpty())
    }

    @Test
    fun `reconcile deletes only old partial files`() = runBlocking {
        val old = env.now - TimeUnit.DAYS.toMillis(8)
        place("stale.pdf.part", "x", modified = old)
        place("stale.pdf.part.etag", "\"a\"", modified = old)
        place("recent.pdf.part", "x", modified = env.now)
        place("recent.pdf.part.etag", "\"b\"", modified = old)

        env.storage().reconcile()

        assertEquals(listOf("recent.pdf.part", "recent.pdf.part.etag"), env.names())
        assertTrue(env.dao.getAll().isEmpty())
    }

    @Test
    fun `a partial file is never offered as a copy`() = runBlocking {
        val storage = env.storage()
        val file = resourceFile()
        storage.open(file)!!.openOutput(append = false).use { it.write(1) }

        assertNull(storage.copyOf(file.key))
        assertNotNull(storage.open(file))
    }

    private fun place(name: String, content: String, modified: Long? = null) {
        env.directory.mkdirs()
        File(env.directory, name).apply {
            writeText(content)
            if (modified != null) setLastModified(modified)
        }
    }

    private suspend fun cacheContent(file: DownloadableFile, time: Long) {
        env.database.courseDao().insertCourse(
            CourseEntity(7, "C", "Course", null, null, 0L, 0L, null, null, null, false, 0L)
        )
        val dao = env.database.courseContentDao()
        dao.insertSections(listOf(CourseSectionEntity(1, 7, "S", null, 0, true)))
        dao.insertModules(listOf(CourseModuleEntity(2, 1, "M", "resource", null, null)))
        dao.insertContents(
            listOf(
                ModuleContentEntity(
                    moduleId = 2,
                    filename = file.name,
                    filepath = null,
                    fileUrl = file.url,
                    fileSize = 1L,
                    mimeType = null,
                    timeModified = time
                )
            )
        )
    }
}
