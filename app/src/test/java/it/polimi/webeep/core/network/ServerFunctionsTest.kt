package it.polimi.webeep.core.network

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import it.polimi.webeep.core.network.dto.FunctionDto
import it.polimi.webeep.core.network.dto.SiteInfoDto
import it.polimi.webeep.util.fakes.FakeTokenProvider
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerFunctionsTest {

    private val api: MoodleApiService = mockk()
    private val tokens = FakeTokenProvider().apply { userId = 1 }
    private val functions = ServerFunctionsCache({ api }, tokens)

    private fun siteInfo(userId: Int = 1, vararg names: String) =
        SiteInfoDto(userid = userId, functions = names.map { FunctionDto(name = it) })

    @Test
    fun `asks once and remembers`() = runTest {
        coEvery { api.getSiteInfo() } returns siteInfo(names = arrayOf("a"))

        assertTrue(functions.supports("a"))
        assertFalse(functions.supports("b"))

        coVerify(exactly = 1) { api.getSiteInfo() }
    }

    @Test
    fun `an answer the app already received is enough`() = runTest {
        functions.remember(siteInfo(names = arrayOf("a")))

        assertTrue(functions.supports("a"))
        coVerify(exactly = 0) { api.getSiteInfo() }
    }

    @Test
    fun `an answer without functions means none are supported`() = runTest {
        functions.remember(SiteInfoDto(userid = 1, functions = null))

        assertFalse(functions.supports("a"))
        coVerify(exactly = 0) { api.getSiteInfo() }
    }

    @Test
    fun `a failure is not remembered`() = runTest {
        coEvery { api.getSiteInfo() } throws IOException("offline") andThen siteInfo(names = arrayOf("a"))

        assertFalse(functions.supports("a"))
        assertTrue(functions.supports("a"))
    }

    @Test
    fun `forgets on logout`() = runTest {
        functions.remember(siteInfo(names = arrayOf("a")))
        coEvery { api.getSiteInfo() } returns siteInfo()

        functions.forget()

        assertFalse(functions.supports("a"))
    }

    @Test
    fun `what one user could call says nothing about another`() = runTest {
        functions.remember(siteInfo(names = arrayOf("a")))
        coEvery { api.getSiteInfo() } returns siteInfo(userId = 2)
        tokens.userId = 2

        assertFalse(functions.supports("a"))
        coVerify(exactly = 1) { api.getSiteInfo() }
    }
}
