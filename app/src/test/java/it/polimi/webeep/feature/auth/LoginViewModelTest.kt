package it.polimi.webeep.feature.auth

import app.cash.turbine.test
import it.polimi.webeep.R
import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.auth.domain.LoginUseCase
import it.polimi.webeep.feature.auth.domain.SsoCallbackRelay
import it.polimi.webeep.feature.auth.domain.UserSession
import it.polimi.webeep.feature.auth.presentation.LoginAction
import it.polimi.webeep.feature.auth.presentation.LoginEffect
import it.polimi.webeep.feature.auth.presentation.LoginUiState
import it.polimi.webeep.feature.auth.presentation.LoginViewModel
import it.polimi.webeep.util.MainDispatcherRule
import it.polimi.webeep.util.fakes.FakeAuthRepository
import it.polimi.webeep.util.fakes.FakeSyncScheduling
import it.polimi.webeep.util.fakes.FakeTokenProvider
import java.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val passport = "test-passport-value"
    private val session = UserSession(1, "Mario Rossi", "mariorossi", "https://webeep.polimi.it", "avatar.png")

    private val auth = FakeAuthRepository()
    private val tokens = FakeTokenProvider().also { it.passports.add(passport) }
    private val scheduling = FakeSyncScheduling()
    private val relay = SsoCallbackRelay()

    private fun viewModel() = LoginViewModel(
        loginUseCase = LoginUseCase(auth, tokens),
        authRepository = auth,
        syncScheduler = scheduling,
        ssoCallbackRelay = relay
    )

    private fun validToken(): String {
        val raw = "${LoginUseCase.md5Hex(passport)}:::wstoken_123:::private"
        return Base64.getEncoder().encodeToString(raw.toByteArray())
    }

    @Test
    fun `starts idle`() = runTest {
        assertEquals(LoginUiState.Idle(), viewModel().uiState.value)
    }

    @Test
    fun `an existing session emits LoggedIn`() = runTest {
        auth.isLoggedInValue = true

        viewModel().effects.test {
            assertEquals(LoginEffect.LoggedIn, awaitItem())
        }
    }

    @Test
    fun `starting the SSO stores a passport and asks the UI to open its launch url`() = runTest {
        tokens.passports.clear()
        val vm = viewModel()

        vm.effects.test {
            vm.onAction(LoginAction.StartSso)

            val effect = awaitItem() as LoginEffect.OpenSso
            val stored = tokens.passports.single()
            assertTrue(effect.url.startsWith("${LoginUseCase.SITE_WWWROOT}/admin/tool/mobile/launch.php"))
            assertTrue(effect.url.contains("passport=$stored"))
        }
    }

    @Test
    fun `a valid SSO callback shows loading then emits LoggedIn and schedules sync`() = runTest {
        auth.validateResult = Resource.Success(session)
        val vm = viewModel()

        vm.effects.test {
            relay.offer(validToken())

            assertEquals(LoginEffect.LoggedIn, awaitItem())
            assertEquals(LoginUiState.Idle(), vm.uiState.value)
            assertEquals("wstoken_123", auth.savedToken)
            assertEquals(1, scheduling.applyCount)
            assertEquals(listOf(false), scheduling.immediateRequests)
        }
    }

    @Test
    fun `the callback shows loading while it is being validated`() = runTest {
        auth.validateResult = Resource.Success(session)
        val vm = viewModel()

        vm.uiState.test {
            assertEquals(LoginUiState.Idle(), awaitItem())
            relay.offer(validToken())
            assertEquals(LoginUiState.Loading, awaitItem())
            assertEquals(LoginUiState.Idle(), awaitItem())
        }
    }

    @Test
    fun `blank and placeholder callbacks are ignored`() = runTest {
        val vm = viewModel()

        vm.effects.test {
            relay.offer("   ")
            relay.offer("{token}")
            expectNoEvents()
        }
        assertEquals(LoginUiState.Idle(), vm.uiState.value)
    }

    @Test
    fun `a malformed token emits ShowError with the invalid token text`() = runTest {
        val vm = viewModel()

        vm.effects.test {
            relay.offer("!!!NotBase64!!!")

            assertEquals(LoginEffect.ShowError(R.string.error_login_invalid_token), awaitItem())
            assertEquals(LoginUiState.Idle(), vm.uiState.value)
        }
    }

    @Test
    fun `a token without separators emits the invalid format error`() = runTest {
        viewModel().effects.test {
            relay.offer(Base64.getEncoder().encodeToString("nope".toByteArray()))

            assertEquals(LoginEffect.ShowError(R.string.error_login_invalid_format), awaitItem())
        }
    }

    @Test
    fun `an expired passport emits the session expired error`() = runTest {
        tokens.passports.clear()

        viewModel().effects.test {
            relay.offer(validToken())

            assertEquals(LoginEffect.ShowError(R.string.error_login_session_expired), awaitItem())
        }
    }

    @Test
    fun `a wrong passport hash emits the invalid passport error`() = runTest {
        val raw = "${LoginUseCase.md5Hex("other")}:::wstoken_123:::private"

        viewModel().effects.test {
            relay.offer(Base64.getEncoder().encodeToString(raw.toByteArray()))

            assertEquals(LoginEffect.ShowError(R.string.error_login_invalid_passport), awaitItem())
        }
    }

    @Test
    fun `a rejected token emits the validation error`() = runTest {
        auth.validateResult = Resource.Error(DataError.Unauthorized)

        viewModel().effects.test {
            relay.offer(validToken())

            val effect = awaitItem()
            assertTrue(effect is LoginEffect.ShowError)
            assertEquals(R.string.error_login_validation_failed, (effect as LoginEffect.ShowError).messageRes)
        }
    }

    private fun redirect() = "moodlemobile://token=${validToken()}"

    @Test
    fun `the answer of the sign-in tab logs in`() = runTest {
        auth.validateResult = Resource.Success(session)
        val vm = viewModel()

        vm.effects.test {
            vm.onAction(LoginAction.SignInTabClosed(redirect()))

            assertEquals(LoginEffect.LoggedIn, awaitItem())
            assertEquals("wstoken_123", auth.savedToken)
        }
    }

    @Test
    fun `a tab closed without a usable answer only offers the browser and keeps the passport`() = runTest {
        val unusable = listOf(null, "https://token=${validToken()}", "evil://token=${validToken()}", "moodlemobile://nothing", "")

        unusable.forEach { answer ->
            val vm = viewModel()
            vm.effects.test {
                vm.onAction(LoginAction.SignInTabClosed(answer))

                expectNoEvents()
            }
            assertEquals(LoginUiState.Idle(offerBrowser = true), vm.uiState.value)
        }
        assertEquals(0, auth.validateCalls)
        assertEquals(listOf(passport), tokens.passports.toList())
    }

    @Test
    fun `asking for the browser starts an attempt that allows no Auth Tab`() = runTest {
        tokens.passports.clear()
        val vm = viewModel()

        vm.effects.test {
            vm.onAction(LoginAction.StartSsoInBrowser)

            val effect = awaitItem() as LoginEffect.OpenSso
            assertFalse(effect.allowAuthTab)
            assertTrue(effect.url.contains("passport=${tokens.passports.single()}"))

            vm.onAction(LoginAction.StartSso)
            assertTrue((awaitItem() as LoginEffect.OpenSso).allowAuthTab)
        }
    }

    @Test
    fun `the offer of the browser is gone while an answer is validated`() = runTest {
        auth.validateGate = CompletableDeferred()
        val vm = viewModel()
        vm.onAction(LoginAction.SignInTabClosed(null))

        relay.offer(validToken())
        assertEquals(LoginUiState.Loading, vm.uiState.value)

        // The deep link came first and closed the tab, which now reports that it was cancelled.
        vm.onAction(LoginAction.SignInTabClosed(null))
        assertEquals(LoginUiState.Loading, vm.uiState.value)
    }

    @Test
    fun `a tab answer and a deep link for one attempt validate once while the first is running`() = runTest {
        auth.validateResult = Resource.Success(session)
        val gate = CompletableDeferred<Unit>()
        auth.validateGate = gate
        val vm = viewModel()

        vm.effects.test {
            vm.onAction(LoginAction.SignInTabClosed(redirect()))
            relay.offer(validToken())
            gate.complete(Unit)

            assertEquals(LoginEffect.LoggedIn, awaitItem())
            expectNoEvents()
        }
        assertEquals(1, auth.validateCalls)
    }

    @Test
    fun `an answer that failed for lack of network logs in when it is sent again`() = runTest {
        auth.validateResult = Resource.Error(DataError.Network)
        val vm = viewModel()

        vm.effects.test {
            relay.offer(validToken())
            assertTrue(awaitItem() is LoginEffect.ShowError)

            auth.validateResult = Resource.Success(session)
            relay.offer(validToken())

            assertEquals(LoginEffect.LoggedIn, awaitItem())
        }
    }

    @Test
    fun `a tab answer arriving after the deep link logged in is ignored`() = runTest {
        auth.validateResult = Resource.Success(session)
        val vm = viewModel()

        vm.effects.test {
            relay.offer(validToken())
            assertEquals(LoginEffect.LoggedIn, awaitItem())

            vm.onAction(LoginAction.SignInTabClosed(redirect()))

            expectNoEvents()
        }
        assertEquals(1, auth.validateCalls)
        assertFalse(relay.hasPending)
    }
}
