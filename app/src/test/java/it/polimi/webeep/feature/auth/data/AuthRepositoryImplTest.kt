package it.polimi.webeep.feature.auth.data

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.core.network.MoodleApiService
import it.polimi.webeep.core.network.dto.SiteInfoDto
import it.polimi.webeep.feature.auth.domain.UserSession
import it.polimi.webeep.util.fakes.FakeSessionDataCleaner
import it.polimi.webeep.util.fakes.FakeSyncNotifications
import it.polimi.webeep.util.fakes.FakeSyncScheduling
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthRepositoryImplTest {

    private val apiService: MoodleApiService = mockk()
    private val tokenProvider: TokenProvider = mockk(relaxed = true)
    private val syncScheduler = FakeSyncScheduling()
    private val cleaner = FakeSessionDataCleaner()
    private val notifications = FakeSyncNotifications()
    private val sessionState = MutableStateFlow(SessionState.LOGGED_OUT)
    private lateinit var repository: AuthRepositoryImpl

    private val siteInfo = SiteInfoDto(
        username = "mariorossi",
        fullname = "Mario Rossi",
        userid = 12345,
        siteurl = "https://webeep.polimi.it",
        userpictureurl = "https://webeep.polimi.it/pluginfile.php/1/user/icon/f1?token=secret"
    )

    @Before
    fun setup() {
        every { tokenProvider.sessionState } returns sessionState
        repository = AuthRepositoryImpl(apiService, tokenProvider, syncScheduler, cleaner, notifications)
    }

    @Test
    fun `validateToken maps site info to a session without auth query params`() = runTest {
        coEvery { apiService.getSiteInfo(wsToken = "tok") } returns siteInfo

        val result = repository.validateToken("tok")

        val session = (result as Resource.Success).data
        assertEquals(12345, session.userId)
        assertEquals("mariorossi", session.userName)
        assertTrue(!session.avatarUrl.contains("token="))
    }

    @Test
    fun `validateToken maps failures to a typed error`() = runTest {
        coEvery { apiService.getSiteInfo(wsToken = "tok") } throws IOException("offline")

        val result = repository.validateToken("tok")

        assertEquals(DataError.Network, (result as Resource.Error).error)
    }

    @Test
    fun `saveAuthData persists only token and user id`() = runTest {
        repository.saveAuthData("tok", session(12345))

        coVerify(exactly = 1) { tokenProvider.saveAuthData("tok", 12345) }
    }

    @Test
    fun `signing in again as the same user keeps the local data`() = runTest {
        coEvery { tokenProvider.getUserId() } returns 12345

        repository.saveAuthData("tok", session(12345))

        assertEquals(0, cleaner.wipeCount)
        assertEquals(0, syncScheduler.cancelCount)
        coVerify(exactly = 1) { tokenProvider.saveAuthData("tok", 12345) }
    }

    @Test
    fun `a different user wipes the local data before the new session is saved`() = runTest {
        val events = mutableListOf<String>()
        coEvery { tokenProvider.getUserId() } returns 1
        coEvery { tokenProvider.saveAuthData(any(), any()) } coAnswers { events += "save" }
        cleaner.onWipe = { events += "wipe" }

        repository.saveAuthData("tok", session(2))

        assertEquals(listOf("wipe", "save"), events)
        assertEquals(1, syncScheduler.cancelCount)
        coVerify(exactly = 0) { tokenProvider.clearAll() }
    }

    @Test
    fun `an unknown previous user counts as a different one`() = runTest {
        coEvery { tokenProvider.getUserId() } returns null

        repository.saveAuthData("tok", session(12345))

        assertEquals(1, cleaner.wipeCount)
    }

    @Test
    fun `a session without a user id never counts as the same user`() = runTest {
        coEvery { tokenProvider.getUserId() } returns 0

        repository.saveAuthData("tok", session(0))

        assertEquals(1, cleaner.wipeCount)
    }

    @Test
    fun `signing in removes the session expired notification`() = runTest {
        repository.saveAuthData("tok", session(12345))

        assertEquals(1, notifications.expiredCancelCount)
    }

    @Test
    fun `cancelling a login during the wipe still saves the new session`() = runTest {
        val gate = CompletableDeferred<Unit>()
        cleaner.gate = gate

        val login = launch { repository.saveAuthData("tok", session(12345)) }
        advanceUntilIdle()
        login.cancel()
        gate.complete(Unit)
        login.join()

        coVerify(exactly = 1) { tokenProvider.saveAuthData("tok", 12345) }
    }

    @Test
    fun `logout stops sync and clears credentials before wiping local data`() = runTest {
        repository.logout()

        assertEquals(1, syncScheduler.cancelCount)
        assertEquals(1, cleaner.wipeCount)
        coVerify(exactly = 1) { tokenProvider.clearAll() }
    }

    @Test
    fun `clearOrphanedData wipes without touching credentials when logged out`() = runTest {
        repository.clearOrphanedData()

        assertEquals(1, cleaner.wipeCount)
        coVerify(exactly = 1) { tokenProvider.ensureLoaded() }
        coVerify(exactly = 0) { tokenProvider.clearAll() }
    }

    @Test
    fun `clearOrphanedData leaves data that still has an owner`() = runTest {
        listOf(SessionState.ACTIVE, SessionState.EXPIRED).forEach { state ->
            sessionState.value = state

            repository.clearOrphanedData()
        }

        assertEquals(0, cleaner.wipeCount)
        assertEquals(0, syncScheduler.cancelCount)
    }

    @Test
    fun `a login that completes while clearOrphanedData waits for the lock is not erased`() = runTest {
        val gate = CompletableDeferred<Unit>()
        cleaner.gate = gate
        coEvery { tokenProvider.saveAuthData(any(), any()) } coAnswers { sessionState.value = SessionState.ACTIVE }
        val login = launch { repository.saveAuthData("tok", session(12345)) }
        advanceUntilIdle()
        val orphanCheck = launch { repository.clearOrphanedData() }
        advanceUntilIdle()

        gate.complete(Unit)
        login.join()
        orphanCheck.join()

        assertEquals("Only the wipe that preceded the login", 1, cleaner.wipeCount)
    }

    @Test
    fun `concurrent logouts never run the wipe at the same time`() = runTest {
        val gate = CompletableDeferred<Unit>()
        cleaner.gate = gate

        val first = launch { repository.logout() }
        val second = launch { repository.logout() }
        advanceUntilIdle()
        assertEquals("Second logout waits for the mutex", 1, cleaner.wipeCount)

        gate.complete(Unit)
        advanceUntilIdle()

        first.join()
        second.join()
        assertEquals(2, cleaner.wipeCount)
        assertEquals(1, cleaner.maxConcurrent)
    }

    @Test
    fun `cancellation from the wipe propagates and releases the mutex`() = runTest {
        cleaner.failure = CancellationException("cancelled")

        try {
            repository.logout()
            fail("Expected cancellation")
        } catch (_: CancellationException) {
            // expected
        }

        cleaner.failure = null
        repository.logout()
        assertEquals(2, cleaner.wipeCount)
    }

    @Test
    fun `isLoggedIn loads the store first`() = runTest {
        sessionState.value = SessionState.ACTIVE

        assertTrue(repository.isLoggedIn())

        coVerify(exactly = 1) { tokenProvider.ensureLoaded() }
    }

    @Test
    fun `an expired session is not logged in`() = runTest {
        sessionState.value = SessionState.EXPIRED

        assertFalse(repository.isLoggedIn())
    }

    private fun session(userId: Int) = UserSession(userId, "Mario Rossi", "mariorossi", "https://webeep.polimi.it", "")
}
