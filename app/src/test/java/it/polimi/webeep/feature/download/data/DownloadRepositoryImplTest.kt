package it.polimi.webeep.feature.download.data

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.mockk
import it.polimi.webeep.feature.download.DownloadWorker
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.StoredFile
import it.polimi.webeep.util.fakes.FakeTokenProvider
import java.io.File
import kotlin.concurrent.thread
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
    fun setup() = initWorkManager(null)

    private fun initWorkManager(factory: WorkerFactory?) {
        val configuration = Configuration.Builder().setMinimumLoggingLevel(Log.ERROR).setExecutor(SynchronousExecutor())
            .apply { if (factory != null) setWorkerFactory(factory) }
            .build()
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

    @Test
    fun `enqueueing many starts each file once`() = runBlocking {
        repository.enqueueAll(listOf(file, resourceFile(revision = 2), resourceFile(id = 2)))

        assertEquals(2, works().size)
    }

    @Test
    fun `cancelling many stops the downloads and keeps finished copies`() = runBlocking {
        val saved = resourceFile(id = 3)
        storage.save(saved)
        val other = resourceFile(id = 2)
        repository.enqueueAll(listOf(file, other))

        repository.cancelAll(listOf(file, other, saved))

        assertTrue(works().all { it.state == WorkInfo.State.CANCELLED })
        assertEquals(listOf(saved.localName), env.names())
    }

    @Test
    fun `stopping many also stops those still being enqueued`() = runBlocking {
        val files = (1..20).map { resourceFile(id = it) }
        val starting = launch(start = CoroutineStart.UNDISPATCHED) { repository.enqueueAll(files) }

        repository.cancelAll(files)
        starting.join()

        assertEquals(20, works().size)
        assertTrue(works().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun `a wipe while many are being enqueued leaves nothing in the queue`() {
        var calls = 0
        var wipe: Thread? = null
        lateinit var repository: DownloadRepositoryImpl
        repository = DownloadRepositoryImpl(storage) {
            if (++calls == 3) {
                // The third file is on its way. The wipe either ends now, too early, or waits for the others.
                wipe = thread { runBlocking { repository.clearAll() } }.apply { join(RACE_MS) }
            }
            workManager
        }

        runBlocking { repository.enqueueAll((1..6).map { resourceFile(id = it) }) }
        wipe!!.join()

        assertTrue(works().isEmpty())
    }

    @Test
    fun `stored files follow saves and deletions`() = runBlocking {
        repository.storedFiles.test {
            assertEquals(emptyList<StoredFile>(), awaitItem())
            storage.save(file, "hello")
            val stored = awaitItem()
            assertEquals(listOf(StoredFile(file.localName, 5L, 7, null)), stored)

            repository.deleteCopies(listOf(file.localName))

            assertEquals(emptyList<StoredFile>(), awaitItem())
        }
    }

    @Test
    fun `free space leaves the margin out`() = runBlocking {
        env.freeSpace = FREE_SPACE_MARGIN_BYTES + 100L

        assertEquals(100L, repository.freeSpace())
    }

    @Test
    fun `a file that does not fit is shown as such`() = runBlocking {
        val downloader = mockk<FileDownloader>()
        coEvery { downloader.download(any(), any()) } returns TransferResult.Rejected(outOfSpace = true)
        val tokens = FakeTokenProvider().apply { token = "token" }
        initWorkManager(
            object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                    DownloadWorker(appContext, workerParameters, tokens, storage, downloader)
            }
        )
        repository.enqueue(file)

        WorkManagerTestInitHelper.getTestDriver(env.context)!!.setAllConstraintsMet(works().single().id)

        repository.stateOf(file, DownloadState.Failed(outOfSpace = true))
        Unit
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val RACE_MS = 500L
    }
}
