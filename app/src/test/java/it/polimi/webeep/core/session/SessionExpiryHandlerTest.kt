package it.polimi.webeep.core.session

import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.auth.domain.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class SessionExpiryHandlerTest {

    private val state = MutableStateFlow(SessionState.LOGGED_OUT)
    private val tokenProvider: TokenProvider = mockk()
    private val authRepository: AuthRepository = mockk()
    private lateinit var handler: SessionExpiryHandler

    @Before
    fun setup() {
        every { tokenProvider.sessionState } returns state
        coEvery { authRepository.clearOrphanedData() } returns Unit
        handler = SessionExpiryHandler(tokenProvider, authRepository)
    }

    @Test
    fun `losing an active session wipes orphaned data and emits once`() = runTest {
        state.value = SessionState.ACTIVE

        handler.sessionLost.test {
            state.value = SessionState.LOGGED_OUT
            awaitItem()
            expectNoEvents()
        }

        coVerify(exactly = 1) { authRepository.clearOrphanedData() }
        coVerify(exactly = 0) { authRepository.logout() }
    }

    @Test
    fun `an expired session neither emits nor wipes`() = runTest {
        state.value = SessionState.ACTIVE

        handler.sessionLost.test {
            state.value = SessionState.EXPIRED
            expectNoEvents()
        }

        coVerify(exactly = 0) { authRepository.clearOrphanedData() }
        coVerify(exactly = 0) { authRepository.logout() }
    }

    @Test
    fun `logging out of an expired session emits once`() = runTest {
        state.value = SessionState.EXPIRED

        handler.sessionLost.test {
            state.value = SessionState.LOGGED_OUT
            awaitItem()
            expectNoEvents()
        }

        coVerify(exactly = 1) { authRepository.clearOrphanedData() }
    }

    @Test
    fun `starting logged out or logging in emits nothing`() = runTest {
        handler.sessionLost.test {
            expectNoEvents()
            state.value = SessionState.ACTIVE
            expectNoEvents()
        }

        coVerify(exactly = 0) { authRepository.clearOrphanedData() }
    }

    @Test
    fun `startup asks to wipe orphaned data`() = runTest {
        handler.wipeStaleDataIfLoggedOut()

        coVerify(exactly = 1) { authRepository.clearOrphanedData() }
    }
}
