package it.polimi.webeep.core.di

import io.ktor.client.engine.okhttp.OkHttpConfig
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkModuleTest {

    @Test
    fun `only the REST client has an overall call timeout`() {
        val base = OkHttpClient()

        NetworkModule.provideKtorHttpClient(base).use { client ->
            val preconfigured = (client.engine.config as OkHttpConfig).preconfigured

            assertEquals(60_000, preconfigured?.callTimeoutMillis)
            assertEquals(0, base.callTimeoutMillis)
        }
    }
}
