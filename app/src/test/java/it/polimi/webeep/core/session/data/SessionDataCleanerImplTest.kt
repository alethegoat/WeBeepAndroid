package it.polimi.webeep.core.session.data

import android.app.Application
import android.graphics.Bitmap
import coil.Coil
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.disk.DiskCache
import coil.memory.MemoryCache
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import it.polimi.webeep.core.common.AppDirectories
import it.polimi.webeep.core.database.WeBeepDatabase
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.sync.domain.SyncNotifications
import it.polimi.webeep.feature.sync.domain.SyncStateRepository
import it.polimi.webeep.util.fakes.FakeDeadlineReminders
import it.polimi.webeep.util.fakes.FakeReadingPositionRepository
import java.io.File
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoilApi::class)
@RunWith(RobolectricTestRunner::class)
// The real application would install its own image loader over the test one.
@Config(application = Application::class)
class SessionDataCleanerImplTest {

    private val database: WeBeepDatabase = mockk(relaxed = true)
    private val downloads: DownloadRepository = mockk(relaxed = true)
    private val syncState: SyncStateRepository = mockk(relaxed = true)
    private val positions = FakeReadingPositionRepository()
    private val notifications: SyncNotifications = mockk(relaxed = true)
    private val reminders = FakeDeadlineReminders()
    private val serverFunctions: ServerFunctions = mockk(relaxed = true)
    private val server = MockWebServer()
    private lateinit var application: Application
    private lateinit var httpCache: Cache
    private lateinit var okHttpClient: OkHttpClient
    private lateinit var imageLoader: ImageLoader

    @Before
    fun setup() {
        application = RuntimeEnvironment.getApplication()
        httpCache = Cache(File(application.cacheDir, AppDirectories.HTTP_CACHE), 1024L * 1024L)
        okHttpClient = OkHttpClient.Builder().cache(httpCache).build()
        imageLoader = ImageLoader.Builder(application)
            .memoryCache { MemoryCache.Builder(application).maxSizeBytes(1024 * 1024).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(application.cacheDir, AppDirectories.IMAGE_CACHE))
                    .maxSizeBytes(1024L * 1024L)
                    .build()
            }
            .build()
        Coil.setImageLoader(imageLoader)
        server.start()
    }

    @After
    fun tearDown() {
        Coil.reset()
        imageLoader.shutdown()
        server.close()
    }

    private fun TestScope.cleaner(): SessionDataCleanerImpl {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return SessionDataCleanerImpl(
            database,
            downloads,
            positions,
            syncState,
            notifications,
            reminders,
            serverFunctions,
            SessionCaches(application, { okHttpClient }, dispatcher),
            dispatcher
        )
    }

    @Test
    fun `wipe clears every store and deletes the viewer cache`() = runTest {
        val viewerCache = File(application.cacheDir, AppDirectories.VIEWER_CACHE)
        File(viewerCache, "nested").apply { mkdirs() }.resolve("f.bin").writeText("x")

        cleaner().wipe()

        verify(exactly = 1) { database.clearAllTables() }
        coVerify(exactly = 1) { downloads.clearAll() }
        coVerify(exactly = 1) { syncState.clear() }
        verify(exactly = 1) { notifications.cancelAll() }
        verify(exactly = 1) { serverFunctions.forget() }
        assertEquals(1, reminders.cancelCount)
        assertFalse(viewerCache.exists())
    }

    @Test
    fun `the HTTP cache is emptied and keeps working`() = runTest {
        // One more answer than expected, so a cache miss fails on the count instead of timing out.
        repeat(3) {
            server.enqueue(MockResponse.Builder().addHeader("Cache-Control", "max-age=600").body("page").build())
        }
        fetch()
        fetch()
        assertEquals("The second call was served from the cache", 1, server.requestCount)

        cleaner().wipe()

        assertFalse(httpCache.urls().hasNext())
        fetch()
        fetch()
        assertEquals("Cached again after the wipe", 2, server.requestCount)

        // The next process reads the journal from disk: a directory deleted under the live cache would lose it.
        httpCache.close()
        okHttpClient = OkHttpClient.Builder().cache(Cache(httpCache.directory, 1024L * 1024L)).build()
        fetch()
        assertEquals("Still cached after a restart", 2, server.requestCount)
    }

    @Test
    fun `cached images are removed from memory and disk`() = runTest {
        val key = MemoryCache.Key("avatar")
        val memory = checkNotNull(imageLoader.memoryCache)
        val disk = checkNotNull(imageLoader.diskCache)
        memory[key] = MemoryCache.Value(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888))
        checkNotNull(disk.openEditor("avatar")).apply {
            disk.fileSystem.write(data) { writeUtf8("image") }
            commit()
        }
        checkNotNull(disk.openSnapshot("avatar")).close()

        cleaner().wipe()

        assertNull(memory[key])
        assertNull(disk.openSnapshot("avatar"))
    }

    private fun fetch() {
        okHttpClient.newCall(Request.Builder().url(server.url("/page")).build()).execute().use { it.body.string() }
    }

    @Test
    fun `a failing step does not stop the remaining ones`() = runTest {
        every { database.clearAllTables() } throws IllegalStateException("db closed")
        coEvery { downloads.clearAll() } throws java.io.IOException("disk")
        coEvery { syncState.clear() } throws IllegalStateException("store")
        val cache = File(application.cacheDir, AppDirectories.VIEWER_CACHE).apply { mkdirs() }
        positions.pages["https://example.com/a.pdf"] = 3

        cleaner().wipe()

        assertTrue("positions wiped although other steps failed", positions.pages.isEmpty())

        coVerify(exactly = 1) { downloads.clearAll() }
        coVerify(exactly = 1) { syncState.clear() }
        verify(exactly = 1) { notifications.cancelAll() }
        assertFalse(cache.exists())
    }
}
