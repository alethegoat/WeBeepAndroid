package it.polimi.webeep.core.session.data

import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.core.database.WeBeepDatabase
import it.polimi.webeep.core.di.IoDispatcher
import it.polimi.webeep.core.network.ServerFunctions
import it.polimi.webeep.core.session.SessionDataCleaner
import it.polimi.webeep.feature.deadlines.domain.DeadlineReminders
import it.polimi.webeep.feature.download.domain.DownloadRepository
import it.polimi.webeep.feature.fileviewer.domain.ReadingPositionRepository
import it.polimi.webeep.feature.sync.domain.SyncNotifications
import it.polimi.webeep.feature.sync.domain.SyncStateRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * [SessionDataCleaner] that wipes the database, downloads, sync state, reading positions, notifications and reminders, what is
 * known about the server's functions and the [SessionCaches]. The app has no WebView, so there is no web session of its own to
 * clear: the SSO runs in the browser, whose cookies the app cannot reach.
 *
 * Each storage step is isolated: one failing must not leave the remaining user data behind.
 * Callers serialize concurrent wipes.
 */
@Singleton
class SessionDataCleanerImpl @Inject constructor(
    private val weBeepDatabase: WeBeepDatabase,
    private val downloadRepository: DownloadRepository,
    private val readingPositions: ReadingPositionRepository,
    private val syncStateRepository: SyncStateRepository,
    private val syncNotifications: SyncNotifications,
    private val deadlineReminders: DeadlineReminders,
    private val serverFunctions: ServerFunctions,
    private val caches: SessionCaches,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : SessionDataCleaner {

    override suspend fun wipe() {
        withContext(ioDispatcher) {
            runCatchingCancellable { weBeepDatabase.clearAllTables() }
            runCatchingCancellable { downloadRepository.clearAll() }
            runCatchingCancellable { syncStateRepository.clear() }
            runCatchingCancellable { readingPositions.clear() }
            // After the tables: a refresh that is ending finds nothing to plan.
            runCatchingCancellable { deadlineReminders.cancelAll() }
        }
        syncNotifications.cancelAll()
        serverFunctions.forget()
        caches.clear()
    }
}
