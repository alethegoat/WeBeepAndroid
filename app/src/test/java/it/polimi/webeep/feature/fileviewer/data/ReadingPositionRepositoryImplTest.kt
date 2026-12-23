package it.polimi.webeep.feature.fileviewer.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReadingPositionRepositoryImplTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val base = "https://webeep.polimi.it/webservice/pluginfile.php/1/mod_resource/content"

    private fun TestScope.store(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = TestScope(UnconfinedTestDispatcher(testScheduler)).backgroundScope) {
            File(tmp.root, "reading_positions.preferences_pb")
        }

    private fun url(index: Int) = "$base/1/notes$index.pdf"

    @Test
    fun `a saved page is read back and unknown files have none`() = runTest {
        val repository = ReadingPositionRepositoryImpl(store())

        repository.save(url(1), 4)

        assertEquals(4, repository.lastPage(url(1)))
        assertNull(repository.lastPage(url(2)))
    }

    @Test
    fun `a new revision of the file keeps its position`() = runTest {
        val repository = ReadingPositionRepositoryImpl(store())

        repository.save("$base/1/notes.pdf", 4)

        assertEquals(4, repository.lastPage("$base/2/notes.pdf?token=secret"))
    }

    @Test
    fun `no address or token reaches the disk`() = runTest {
        val store = store()

        ReadingPositionRepositoryImpl(store).save("${url(1)}?token=secret", 4)

        val stored = store.data.first().asMap().values.joinToString()
        assertFalse(stored.contains("webeep") || stored.contains("secret") || stored.contains("notes"))
    }

    @Test
    fun `the first page forgets the file`() = runTest {
        val repository = ReadingPositionRepositoryImpl(store())
        repository.save(url(1), 4)

        repository.save(url(1), 0)

        assertNull(repository.lastPage(url(1)))
    }

    @Test
    fun `only the hundred most recent files are kept`() = runTest {
        val repository = ReadingPositionRepositoryImpl(store())
        (1..100).forEach { repository.save(url(it), it) }
        // Reading the oldest again moves it to the front, so the second one is dropped instead.
        repository.save(url(1), 9)

        repository.save(url(101), 3)

        assertEquals(9, repository.lastPage(url(1)))
        assertNull(repository.lastPage(url(2)))
        assertEquals(3, repository.lastPage(url(3)))
        assertEquals(3, repository.lastPage(url(101)))
    }

    @Test
    fun `unreadable content counts as empty and is replaced`() = runTest {
        val store = store()
        store.edit { it[stringPreferencesKey("positions")] = "not json" }
        val repository = ReadingPositionRepositoryImpl(store)

        assertNull(repository.lastPage(url(1)))
        repository.save(url(1), 2)

        assertEquals(2, repository.lastPage(url(1)))
    }

    @Test
    fun `clear forgets every position`() = runTest {
        val repository = ReadingPositionRepositoryImpl(store())
        repository.save(url(1), 4)

        repository.clear()

        assertNull(repository.lastPage(url(1)))
    }
}
