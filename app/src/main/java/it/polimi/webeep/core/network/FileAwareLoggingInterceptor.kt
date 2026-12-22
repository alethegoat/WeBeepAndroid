package it.polimi.webeep.core.network

import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor

/** Logs REST calls with their bodies and Moodle files with their headers only; logs nothing unless [enabled]. */
class FileAwareLoggingInterceptor(logger: HttpLoggingInterceptor.Logger, enabled: Boolean) : Interceptor {

    private val bodies = HttpLoggingInterceptor(logger).apply { level = levelFor(enabled, HttpLoggingInterceptor.Level.BODY) }
    private val headers = HttpLoggingInterceptor(logger).apply { level = levelFor(enabled, HttpLoggingInterceptor.Level.HEADERS) }

    override fun intercept(chain: Interceptor.Chain): Response {
        val isFile = MoodleFileUrlBuilder.isPluginFilePath(chain.request().url.encodedPath)
        return (if (isFile) headers else bodies).intercept(chain)
    }

    private fun levelFor(enabled: Boolean, level: HttpLoggingInterceptor.Level): HttpLoggingInterceptor.Level =
        if (enabled) level else HttpLoggingInterceptor.Level.NONE
}
