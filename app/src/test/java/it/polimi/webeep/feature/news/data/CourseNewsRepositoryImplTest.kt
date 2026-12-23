package it.polimi.webeep.feature.news.data

import android.app.Application
import it.polimi.webeep.core.database.dao.DaoTestBase
import it.polimi.webeep.feature.news.domain.model.UnseenFile
import it.polimi.webeep.feature.sync.domain.model.ChangeType
import it.polimi.webeep.feature.sync.domain.model.CourseChanges
import it.polimi.webeep.feature.sync.domain.model.FileChange
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val DAY = 1_000_000_000_000L

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CourseNewsRepositoryImplTest : DaoTestBase() {

    private val repository by lazy { CourseNewsRepositoryImpl(db.courseChangeDao(), Dispatchers.Unconfined) }

    private fun change(name: String, type: ChangeType = ChangeType.ADDED) = FileChange(10, "/", name, type)

    private fun changes(vararg changes: FileChange) = listOf(CourseChanges(1, "Analisi", changes.toList()))

    @Before
    fun insertCourse() = runTest {
        db.courseDao().insertCourse(course(1, "Analisi"))
        db.courseContentDao().replaceCourseContent(
            1,
            listOf(section(1, 1, 0)),
            listOf(module(10, 1)),
            listOf(content(10, "a.pdf").copy(fileUrl = "https://example.org/a.pdf?token=secret&forcedownload=1")),
            syncedAt = 0L
        )
    }

    @Test
    fun `a recorded change comes back with its course and its file`() = runTest {
        repository.record(changes(change("a.pdf"), change("gone.pdf", ChangeType.UPDATED)), DAY)

        val news = repository.observeNews().first().associateBy { it.filename }

        val item = news.getValue("a.pdf")
        assertEquals("Analisi", item.courseName)
        assertEquals(ChangeType.ADDED, item.type)
        assertEquals(DAY, item.detectedAt)
        assertFalse(item.isSeen)
        assertEquals("a.pdf", item.file?.filename)
        assertFalse("secret" in item.file!!.fileUrl)
        assertEquals(ChangeType.UPDATED, news.getValue("gone.pdf").type)
        assertNull(news.getValue("gone.pdf").file)
    }

    @Test
    fun `seen changes stay in the list and leave the counts`() = runTest {
        repository.record(changes(change("a.pdf"), change("b.pdf", ChangeType.UPDATED)), DAY)
        val ids = repository.observeNews().first().associate { it.filename to it.id }
        assertEquals(mapOf(1 to 2), repository.observeUnseenCounts().first())

        repository.markSeen(listOf(ids.getValue("a.pdf")))

        assertEquals(mapOf(1 to 1), repository.observeUnseenCounts().first())
        assertEquals(
            listOf(UnseenFile(ids.getValue("b.pdf"), change("b.pdf", ChangeType.UPDATED))),
            repository.observeUnseen(1).first()
        )
        assertEquals(mapOf("a.pdf" to true, "b.pdf" to false), repository.observeNews().first().associate { it.filename to it.isSeen })
    }

    @Test
    fun `more files than one query takes can be marked at once`() = runTest {
        repository.record(changes(*Array(1_200) { change("f$it") }), DAY)

        repository.markSeen(repository.observeNews().first().map { it.id })

        assertTrue(repository.observeUnseenCounts().first().isEmpty())
    }

    @Test
    fun `changes are forgotten after two months, whether or not a sync finds new ones`() = runTest {
        repository.record(changes(change("a.pdf")), DAY)

        repository.record(changes(), DAY + TimeUnit.DAYS.toMillis(59))
        assertEquals(listOf("a.pdf"), repository.observeNews().first().map { it.filename })

        repository.record(changes(), DAY + TimeUnit.DAYS.toMillis(61))
        assertTrue(repository.observeNews().first().isEmpty())
    }
}
