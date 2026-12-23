package it.polimi.webeep.core.database.dao

import android.app.Application
import it.polimi.webeep.core.database.entity.DownloadEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadDaoTest : DaoTestBase() {

    private fun row(name: String, key: String?, at: Long = 1L) = DownloadEntity(name, key, 1, name, 10L, null, at)

    @Test
    fun `records are found by key, newest first`() = runTest {
        val dao = db.downloadDao()
        dao.upsert(row("old", "k", at = 1L))
        dao.upsert(row("new", "k", at = 2L))
        dao.upsert(row("other", null))

        assertEquals(listOf("new", "old"), dao.findByKey("k").map { it.localName })
        assertEquals(3, dao.observeAll().first().size)
    }

    @Test
    fun `upsert replaces and deletes remove`() = runTest {
        val dao = db.downloadDao()
        dao.upsert(row("a", "k"))
        dao.upsert(row("a", "k2"))
        dao.upsert(row("b", "k"))

        assertEquals("k2", dao.getAll().first { it.localName == "a" }.fileKey)
        dao.deleteByNames(listOf("a"))
        assertEquals(listOf("b"), dao.getAll().map { it.localName })
        dao.deleteAll()
        assertTrue(dao.getAll().isEmpty())
    }

    @Test
    fun `records stay when the course content is replaced`() = runTest {
        db.courseDao().insertCourse(course(1))
        db.downloadDao().upsert(row("a", "k"))

        db.courseContentDao().replaceCourseContent(1, emptyList(), emptyList(), emptyList(), syncedAt = 0L)

        assertEquals(1, db.downloadDao().getAll().size)
    }

    @Test
    fun `every cached file is listed with its course`() = runTest {
        db.courseDao().insertCourse(course(3))
        db.courseContentDao().replaceCourseContent(
            3,
            listOf(section(1, 3, 0)),
            listOf(module(2, 1)),
            listOf(content(2, "x.pdf")),
            syncedAt = 0L
        )

        val file = db.courseContentDao().getAllFiles().single()

        assertEquals(3, file.courseId)
        assertEquals("x.pdf", file.filename)
    }

    @Test
    fun `records come with the name of their course, or none when it is not cached`() = runTest {
        db.courseDao().insertCourse(course(1, "Analisi"))
        val dao = db.downloadDao()
        dao.upsert(row("a", "k"))
        dao.upsert(row("left", "l").copy(courseId = 2))
        dao.upsert(row("unknown", null).copy(courseId = null))

        val rows = dao.observeWithCourse().first().associateBy { it.localName }

        assertEquals(DownloadWithCourse("a", 10L, 1, "Analisi"), rows["a"])
        assertEquals(DownloadWithCourse("left", 10L, 2, null), rows["left"])
        assertEquals(DownloadWithCourse("unknown", 10L, null, null), rows["unknown"])
    }
}
