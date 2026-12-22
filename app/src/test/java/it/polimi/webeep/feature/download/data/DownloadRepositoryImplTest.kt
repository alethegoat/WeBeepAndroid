package it.polimi.webeep.feature.download.data

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import it.polimi.webeep.feature.download.DownloadWorker
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The network constraint is never met here, so enqueued downloads stay in the queue. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadRepositoryImplTest {

    private val env = DownloadTestEnvironment()
    private val storage = env.storage()
    private lateinit var workManager: WorkManager
    private lateinit var repository: DownloadRepositoryImpl
    private val file = resourceFile()

    @Before
    fun setup() {
        val configuration = Configuration.Builder().setMinimumLoggingLevel(Log.ERROR).setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(env.context, configuration)
        workManager = WorkManager.getInstance(env.context)
        repository = newRepository()
    }

    @After
    fun tearDown() {
        WorkManagerTestInitHelper.closeWorkDatabase()
        env.close()
    }

    private fun newRepository() = DownloadRepositoryImpl(storage) { workManager }

    private fun works(): List<WorkInfo> = workManager.getWorkInfosByTag("download").get()

    private suspend fun DownloadRepositoryImpl.stateOf(file: DownloadableFile, expected: DownloadState) =
        withTimeout(TIMEOUT_MS) { snapshot.first { it.stateOf(file) == expected } }

    @Test
    fun `the same file is enqueued once`() = runBlocking {
        repository.enqueue(file)
        repository.enqueue(resourceFile(revision = 2))

        assertEquals(1, works().size)
        repository.stateOf(file, DownloadState.Queued)
        Unit
    }

    @Test
    fun `cancel stops the work and discards the partial file`() = runBlocking {
        repository.enqueue(file)
        storage.open(file)!!.openOutput(append = false).use { it.write(1) }

        repository.cancel(file)

        assertEquals(WorkInfo.State.CANCELLED, works().single().state)
        assertTrue(env.names().isEmpty())
        repository.stateOf(file, DownloadState.NotStarted)
        Unit
    }

    @Test
    fun `cancel leaves a finished copy`() = runBlocking {
        storage.save(file)

        repository.cancel(file)

        assertEquals(file.localName, repository.downloadedCopy(file)!!.name)
    }

    @Test
    fun `a new instance still sees the queued work`() = runBlocking {
        repository.enqueue(file)

        newRepository().stateOf(file, DownloadState.Queued)
        Unit
    }

    @Test
    fun `a copy on the device is reported`() = runBlocking {
        storage.save(file)

        repository.stateOf(file, DownloadState.Completed)
        repository.stateOf(resourceFile(revision = 2, time = 200L), DownloadState.UpdateAvailable)
        Unit
    }

    @Test
    fun `no token reaches the work`() = runBlocking {
        val withToken = DownloadableFile.of("${file.url}?token=secret", file.name)

        repository.enqueue(withToken)

        val info = works().single()
        assertTrue(info.tags.none { "secret" in it })
        assertFalse("secret" in withToken.toWorkData().keyValueMap.toString())
        assertTrue(info.tags.contains(DownloadWorker::class.java.name))
    }

    @Test
    fun `clearAll leaves no work, record or file`() = runBlocking {
        storage.save(resourceFile(id = 2))
        repository.enqueue(file)
        env.directory.resolve("other.part").writeText("x")

        repository.clearAll()

        assertTrue(works().isEmpty())
        assertTrue(env.dao.getAll().isEmpty())
        assertTrue(env.names().isEmpty())
        assertFalse(File(env.directory, resourceFile(id = 2).localName).exists())
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
