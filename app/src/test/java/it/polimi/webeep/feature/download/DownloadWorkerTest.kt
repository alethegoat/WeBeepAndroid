package it.polimi.webeep.feature.download

import android.app.Application
import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import it.polimi.webeep.feature.download.data.DownloadTestEnvironment
import it.polimi.webeep.feature.download.data.FileDownloader
import it.polimi.webeep.feature.download.data.PartialFile
import it.polimi.webeep.feature.download.data.TransferResult
import it.polimi.webeep.feature.download.data.resourceFile
import it.polimi.webeep.feature.download.data.toWorkData
import it.polimi.webeep.util.fakes.FakeTokenProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DownloadWorkerTest {

    private val env = DownloadTestEnvironment()
    private val storage = env.storage()
    private val downloader = mockk<FileDownloader>()
    private val tokens = FakeTokenProvider().apply { token = "token" }
    private val file = resourceFile()

    @After
    fun tearDown() = env.close()

    /** The transfer writes a few bytes and ends as [result]. */
    private fun transferEnds(result: TransferResult) {
        coEvery { downloader.download(any(), any()) } coAnswers {
            val partial = firstArg<PartialFile>()
            partial.openOutput(append = false).use { it.write("data".toByteArray()) }
            secondArg<(Int?) -> Unit>().invoke(50)
            result
        }
    }

    private fun run(attempt: Int = 0): ListenableWorker.Result = runBlocking {
        TestListenableWorkerBuilder<DownloadWorker>(env.context)
            .setInputData(file.toWorkData())
            .setRunAttemptCount(attempt)
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                    DownloadWorker(appContext, workerParameters, tokens, storage, downloader)
            })
            .build()
            .doWork()
    }

    @Test
    fun `without a session nothing is downloaded`() {
        tokens.token = null

        assertEquals(ListenableWorker.Result.failure(), run())

        coVerify(exactly = 0) { downloader.download(any(), any()) }
    }

    @Test
    fun `a complete transfer is committed`() = runBlocking {
        transferEnds(TransferResult.Complete)

        assertEquals(ListenableWorker.Result.success(), run())

        assertEquals("data", storage.copyOf(file.key)!!.readText())
    }

    @Test
    fun `a transfer that lost its file fails`() {
        coEvery { downloader.download(any(), any()) } coAnswers {
            storage.discard(file.localName)
            TransferResult.Complete
        }

        assertEquals(ListenableWorker.Result.failure(), run())
        assertTrue(env.names().isEmpty())
    }

    @Test
    fun `an interrupted transfer is retried and keeps its partial file`() {
        transferEnds(TransferResult.Interrupted(madeProgress = false))

        assertEquals(ListenableWorker.Result.retry(), run(attempt = 4))
        assertEquals(listOf("${file.localName}.part"), env.names())
    }

    @Test
    fun `attempts without progress are limited`() {
        transferEnds(TransferResult.Interrupted(madeProgress = false))

        assertEquals(ListenableWorker.Result.failure(), run(attempt = 5))
        assertTrue(env.names().isEmpty())
    }

    @Test
    fun `attempts with progress go on up to the hard limit`() {
        transferEnds(TransferResult.Interrupted(madeProgress = true))

        assertEquals(ListenableWorker.Result.retry(), run(attempt = 18))
        assertEquals(ListenableWorker.Result.failure(), run(attempt = 19))
    }

    @Test
    fun `a rejected transfer fails`() {
        transferEnds(TransferResult.Rejected)

        assertEquals(ListenableWorker.Result.failure(), run())
    }
}
