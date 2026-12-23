package it.polimi.webeep.feature.search.data

import android.app.Application
import app.cash.turbine.test
import it.polimi.webeep.core.database.dao.DaoTestBase
import it.polimi.webeep.core.database.entity.CourseModuleEntity
import it.polimi.webeep.core.database.entity.ModuleContentEntity
import it.polimi.webeep.feature.search.domain.model.SearchEntry
import it.polimi.webeep.feature.search.domain.model.SearchTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val PAGE = "https://webeep.polimi.it/mod/x/view.php?id=1"

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SearchRepositoryImplTest : DaoTestBase() {

    private val repository by lazy { SearchRepositoryImpl(db.searchDao(), Dispatchers.Unconfined) }

    private suspend fun insert(modules: List<CourseModuleEntity>, files: List<ModuleContentEntity> = emptyList(), courseId: Int = 1) {
        db.courseDao().insertCourse(course(courseId))
        db.courseContentDao().replaceCourseContent(courseId, listOf(section(courseId, courseId, 0)), modules, files, syncedAt = 0L)
    }

    private suspend fun entries(): List<SearchEntry> = repository.observeEntries().first()

    @Test
    fun `a module with one file is found by both names`() = runTest {
        insert(listOf(module(10, 1).copy(name = "Dispensa")), listOf(content(10, "cap1.pdf")))

        val entry = entries().single()

        assertEquals("Dispensa", entry.title)
        assertEquals("cap1.pdf", entry.alias)
        assertEquals("Section 1", entry.place)
        assertEquals(1, entry.courseId)
        assertEquals("cap1.pdf", (entry.target as SearchTarget.File).file.filename)
    }

    @Test
    fun `a module with more files gives each of them, found by its name too`() = runTest {
        insert(listOf(module(10, 1).copy(name = "Temi")), listOf(content(10, "a.pdf"), content(10, "b.pdf")))

        assertEquals(listOf("a.pdf" to "Temi", "b.pdf" to "Temi"), entries().map { it.title to it.alias })
    }

    @Test
    fun `a folder is found with its files, which say where they are`() = runTest {
        insert(listOf(module(10, 1).copy(name = "Esami", modName = "folder")), listOf(content(10, "a.pdf")))

        val (folder, file) = entries()

        assertEquals(SearchTarget.Folder, folder.target)
        assertEquals("a.pdf", file.title)
        assertEquals("Esami", file.place)
        assertNull(file.alias)
    }

    @Test
    fun `an empty folder does not appear as a file as well`() = runTest {
        insert(
            listOf(module(10, 1).copy(name = "Esami", modName = "folder", url = PAGE)),
            listOf(content(10, "Esami").copy(fileUrl = PAGE))
        )

        assertEquals(listOf<SearchTarget>(SearchTarget.Folder), entries().map { it.target })
    }

    @Test
    fun `links and activities open their page, and what has none is left out`() = runTest {
        insert(
            listOf(
                module(10, 1).copy(modName = "url", url = "https://example.org/a?token=secret&b=1"),
                module(11, 1).copy(modName = "quiz", url = PAGE, position = 1),
                module(12, 1).copy(modName = "quiz", position = 2),
                module(13, 1).copy(modName = "label", position = 3)
            )
        )

        val targets = entries().map { it.target }

        assertEquals(2, targets.size)
        assertFalse("secret" in (targets[0] as SearchTarget.Link).url)
        assertEquals(SearchTarget.Activity("quiz", PAGE), targets[1])
    }

    @Test
    fun `the token of a file never leaves the repository`() = runTest {
        insert(listOf(module(10, 1)), listOf(content(10).copy(fileUrl = "https://webeep.polimi.it/pluginfile.php/a.pdf?token=secret")))

        assertFalse("secret" in entries().toString())
    }

    @Test
    fun `only the courses never downloaded are missing`() = runTest {
        repository.observeMissingCourses().test {
            assertEquals(0, awaitItem())
            db.courseDao().insertCourse(course(2))
            assertEquals(1, awaitItem())
            // An empty course has nothing to find, but it was looked at.
            insert(emptyList())
            db.courseContentDao().replaceCourseContent(2, emptyList(), emptyList(), emptyList(), syncedAt = 5L)
            var count = awaitItem()
            while (count != 0) count = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
