package it.polimi.webeep.feature.download.data

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import okhttp3.Call
import okhttp3.Callback
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OkHttpCallsTest {

    private val callback = slot<Callback>()
    private val httpCall = mockk<Call> {
        every { enqueue(capture(callback)) } just runs
    }

    @Test
    fun `a socket closed by the cancellation is a cancellation and not a network error`() = runTest {
        // OkHttp may report the closed socket before the coroutine sees that it was cancelled.
        every { httpCall.cancel() } answers { callback.captured.onFailure(httpCall, IOException("Socket closed")) }
        val transfer = async(Dispatchers.Unconfined + Job()) { httpCall.executeCancellable { } }

        transfer.cancelAndJoin()

        assertTrue(transfer.getCompletionExceptionOrNull().toString(), transfer.getCompletionExceptionOrNull() is CancellationException)
    }

    @Test
    fun `a network error is still an error`() = runTest {
        every { httpCall.cancel() } just runs
        val outcome = CompletableDeferred<Throwable?>()
        val transfer = async(Dispatchers.Unconfined + Job()) { httpCall.executeCancellable { } }
        transfer.invokeOnCompletion { outcome.complete(it) }

        callback.captured.onFailure(httpCall, IOException("Connection reset"))

        assertTrue(outcome.await() is IOException)
    }
}
