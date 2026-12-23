package it.polimi.webeep.core.database.dao

import android.app.Application
import it.polimi.webeep.core.database.entity.CourseChangeEntity
import it.polimi.webeep.core.database.entity.CourseChangeEntity.Companion.ADDED
import it.polimi.webeep.core.database.entity.CourseChangeEntity.Companion.UPDATED
import it.polimi.webeep.core.database.entity.ModuleContentEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CourseChangeDaoTest : DaoTestBase() {

    private val dao get() = db.courseChangeDao()

    private fun change(name: String, type: String = ADDED, at: Long = 100L, courseId: Int = 1, path: String = "/") =
        CourseChangeEntity(courseId = courseId, moduleId = 10, filepath = path, filename = name, type = type, detectedAt = at)

    private suspend fun record(vararg changes: CourseChangeEntity, forgetBefore: Long = 0L) = dao.record(changes.toList(), forgetBefore)

    private suspend fun rows() = dao.observeAll().first().map { it.change }

    private suspend fun store(vararg files: ModuleContentEntity) =
        db.courseContentDao().replaceCourseContent(1, listOf(section(1, 1, 0)), listOf(module(10, 1)), files.toList(), syncedAt = 0L)

    @Before
    fun insertCourses() = runTest {
        db.courseDao().insertCourse(course(1, "Analisi"))
        db.courseDao().insertCourse(course(2, "Basi di dati"))
    }

    @Test
    fun `changes are listed newest first, then by course`() = runTest {
        record(change("old", at = 1L), change("b", at = 2L, courseId = 2), change("a", at = 2L))

        assertEquals(listOf("a", "b", "old"), rows().map { it.filename })
    }

    @Test
    fun `a new change of a seen file replaces it and is unseen, under another id`() = runTest {
        record(change("a", at = 1L))
        val seen = rows().single()
        dao.markSeen(listOf(seen.id), seenAt = 2L)

        record(change("a", UPDATED, at = 3L))
        dao.markSeen(listOf(seen.id), seenAt = 4L)

        val row = rows().single()
        assertNotEquals(seen.id, row.id)
        assertEquals(UPDATED, row.type)
        assertEquals(3L, row.detectedAt)
        assertNull(row.seenAt)
    }

    @Test
    fun `a file updated before it was seen as new is still new`() = runTest {
        record(change("a", at = 1L))

        record(change("a", UPDATED, at = 3L))

        assertEquals(listOf(ADDED to 3L), rows().map { it.type to it.detectedAt })
    }

    @Test
    fun `files with the same name in different folders are different files`() = runTest {
        record(change("a", path = "/"), change("a", path = "/Extra/"))

        assertEquals(2, rows().size)
    }

    @Test
    fun `old rows are deleted when new ones are written`() = runTest {
        record(change("old", at = 1L), change("recent", at = 5L))

        record(change("new", at = 9L), forgetBefore = 5L)

        assertEquals(listOf("new", "recent"), rows().map { it.filename })
    }

    @Test
    fun `changes of a course that is gone are left out`() = runTest {
        record(change("a"), change("b", courseId = 99))

        assertEquals(listOf("a"), rows().map { it.filename })
    }

    @Test
    fun `leaving a course deletes its changes and a refresh of the list keeps the others`() = runTest {
        record(change("a"), change("b", courseId = 2))

        db.courseDao().replaceAllCourses(listOf(course(1, "Analisi 1", sync = 5L)))

        assertEquals(listOf("a"), rows().map { it.filename })
    }

    @Test
    fun `changes outlive a refresh of the course and find the current file`() = runTest {
        store(content(10, "a"))
        record(change("a"), change("gone"))

        store(content(10, "a").copy(fileUrl = "https://example.org/v2/a", timeModified = 7L))

        val rows = dao.observeAll().first().associateBy { it.change.filename }
        assertEquals("https://example.org/v2/a", rows.getValue("a").fileUrl)
        assertEquals(7L, rows.getValue("a").timeModified)
        assertEquals("Analisi", rows.getValue("a").courseName)
        assertNull(rows.getValue("gone").fileUrl)
    }

    @Test
    fun `a file listed twice by Moodle gives one row`() = runTest {
        store(content(10, "a"), content(10, "a"))

        record(change("a"))

        assertEquals(1, rows().size)
    }

    @Test
    fun `only unseen changes are counted`() = runTest {
        record(change("a"), change("b"), change("c", courseId = 2))
        val seen = rows().filter { it.filename != "b" }.map { it.id }

        dao.markSeen(seen, seenAt = 1L)

        assertEquals(listOf(UnseenChanges(1, 1)), dao.observeUnseenCounts().first())
        assertEquals(listOf("b"), dao.observeUnseen(1).first().map { it.filename })
        assertTrue(dao.observeUnseen(2).first().isEmpty())
    }

    @Test
    fun `wiping the database at logout leaves no change`() = runTest {
        record(change("a"))

        db.clearAllTables()

        assertTrue(rows().isEmpty())
    }
}
