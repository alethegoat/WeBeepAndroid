package it.polimi.webeep.core.session.data

import android.app.Application
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import it.polimi.webeep.core.common.AppDirectories
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.database.WeBeepDatabase
import it.polimi.webeep.core.di.IoDispatcher
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.core.session.SessionDataCleaner
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.fileviewer.domain.ReadingPositionRepository
import it.polimi.webeep.feature.sync.domain.SyncNotifications
import it.polimi.webeep.feature.sync.domain.SyncStateRepository
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/**
 * [SessionDataCleaner] that wipes the database, downloads, sync state, reading positions, notifications, what is known about the
 * server's functions and the HTTP, viewer and image caches. The HTTP and image caches are emptied through their owners:
 * deleting a directory under a live cache breaks its journal, and Coil also holds images in memory. The app has no WebView, so
 * there is no web session of its own to clear: the SSO runs in the browser, whose cookies the app cannot reach.
 *
 * Each storage step is isolated: one failing must not leave the remaining user data behind.
 * Callers serialize concurrent wipes.
 */
@Singleton
class SessionDataCleanerImpl @Inject constructor(
    private val application: Application,
    private val weBeepDatabase: WeBeepDatabase,
    private val downloadRepository: DownloadRepository,
    private val readingPositions: ReadingPositionRepository,
    private val syncStateRepository: SyncStateRepository,
    private val syncNotifications: SyncNotifications,
    private val okHttpClient: dagger.Lazy<OkHttpClient>,
    private val serverFunctions: ServerFunctions,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : SessionDataCleaner {

    @OptIn(ExperimentalCoilApi::class)
    override suspend fun wipe() {
        withContext(ioDispatcher) {
            runCatchingCancellable { weBeepDatabase.clearAllTables() }
            runCatchingCancellable { downloadRepository.clearAll() }
            runCatchingCancellable { syncStateRepository.clear() }
            runCatchingCancellable { readingPositions.clear() }
        }
        syncNotifications.cancelAll()
        serverFunctions.forget()
        withContext(ioDispatcher) {
            runCatchingCancellable { okHttpClient.get().cache?.evictAll() }
            deleteQuietly(File(application.cacheDir, AppDirectories.VIEWER_CACHE))
            runCatchingCancellable { Coil.imageLoader(application).memoryCache?.clear() }
            runCatchingCancellable { Coil.imageLoader(application).diskCache?.clear() }
        }
    }

    private fun deleteQuietly(file: File) {
        runCatchingCancellable { file.deleteRecursively() }
    }
}
