package it.polimi.webeep.feature.download

import android.app.Application
import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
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
    private fun transferEnds(result: TransferResult, etag: String? = null) {
        coEvery { downloader.download(any(), any()) } coAnswers {
            val partial = firstArg<PartialFile>()
            partial.write(etag)
            secondArg<(Int?) -> Unit>().invoke(50)
            result
        }
    }

    private suspend fun PartialFile.write(etag: String?) {
        openOutput(append = false).use { it.write("data".toByteArray()) }
        storeEtag(etag)
    }

    /** What a run stopped half way leaves behind. */
    private fun leavePartial(etag: String?) = runBlocking { storage.open(file)!!.write(etag) }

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
        transferEnds(TransferResult.Interrupted(resumable = false))

        assertEquals(ListenableWorker.Result.retry(), run(attempt = 4))
        assertEquals(listOf("${file.localName}.part"), env.names())
    }

    @Test
    fun `attempts that start from zero are limited`() {
        transferEnds(TransferResult.Interrupted(resumable = false))

        assertEquals(ListenableWorker.Result.failure(), run(attempt = 5))
        assertTrue(env.names().isEmpty())
    }

    @Test
    fun `a resumable transfer goes on up to the hard limit and stays on disk`() {
        transferEnds(TransferResult.Interrupted(resumable = true), etag = "\"v1\"")

        assertEquals(ListenableWorker.Result.retry(), run(attempt = 18))
        assertEquals(ListenableWorker.Result.failure(), run(attempt = 19))
        assertEquals(setOf("${file.localName}.part", "${file.localName}.part.etag"), env.names().toSet())
    }

    @Test
    fun `a file that cannot be resumed is not downloaded from zero for ever`() {
        leavePartial(etag = null)

        assertEquals(ListenableWorker.Result.failure(), run(attempt = 5))

        coVerify(exactly = 0) { downloader.download(any(), any()) }
        assertTrue(env.names().isEmpty())
    }

    @Test
    fun `runs stopped by the system do not end a transfer that can be resumed`() {
        leavePartial(etag = "\"v1\"")
        transferEnds(TransferResult.Complete)

        assertEquals(ListenableWorker.Result.success(), run(attempt = 30))
    }

    @Test
    fun `runs stopped before the first byte do not end the download`() {
        transferEnds(TransferResult.Complete)

        assertEquals(ListenableWorker.Result.success(), run(attempt = 30))
    }

    @Test
    fun `a rejected transfer fails`() {
        transferEnds(TransferResult.Rejected())

        assertEquals(ListenableWorker.Result.failure(), run())
    }

    @Test
    fun `a file that does not fit fails and says why`() {
        transferEnds(TransferResult.Rejected(outOfSpace = true))

        assertEquals(ListenableWorker.Result.failure(workDataOf(DownloadWorker.KEY_OUT_OF_SPACE to true)), run())
    }
}
