package it.polimi.webeep.core.session

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import io.mockk.mockk
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenManager
import it.polimi.webeep.feature.auth.data.AuthRepositoryImpl
import it.polimi.webeep.feature.auth.domain.UserSession
import it.polimi.webeep.util.fakes.FakeCredentialStore
import it.polimi.webeep.util.fakes.FakeSessionDataCleaner
import it.polimi.webeep.util.fakes.FakeSyncNotifications
import it.polimi.webeep.util.fakes.FakeSyncScheduling
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The real token store, repository and expiry handler together, as they interact while the app is running. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SessionSwitchTest {

    @Test
    fun `another user signing in after an expiry keeps the new login and wipes only before it`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val store = FakeCredentialStore()
        val tokens = TokenManager(ApplicationProvider.getApplicationContext<Application>(), { store }, dispatcher)
        val cleaner = FakeSessionDataCleaner()
        val repository = AuthRepositoryImpl(mockk(), tokens, FakeSyncScheduling(), cleaner, FakeSyncNotifications())
        val handler = SessionExpiryHandler(tokens, repository)
        val ownersAtWipe = mutableListOf<String?>()
        var lost = 0
        repository.saveAuthData("token-a", session(1))
        val collector = launch(dispatcher) { handler.sessionLost.collect { lost++ } }
        cleaner.onWipe = { ownersAtWipe += store.content["user_id"] }

        tokens.expireSessionSync("token-a")
        advanceUntilIdle()
        repository.saveAuthData("token-b", session(2))
        advanceUntilIdle()

        assertEquals(SessionState.ACTIVE, tokens.sessionState.value)
        assertEquals("token-b", tokens.getToken())
        assertEquals(2, tokens.getUserId())
        assertEquals("One wipe, while the data still belonged to user A", listOf<String?>("1"), ownersAtWipe)
        assertEquals(0, lost)
        collector.cancel()
    }

    private fun session(userId: Int) = UserSession(userId, "Name", "user$userId", "https://webeep.polimi.it", "")
}
