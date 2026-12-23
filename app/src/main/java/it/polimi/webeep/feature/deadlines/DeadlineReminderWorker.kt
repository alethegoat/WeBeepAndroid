package it.polimi.webeep.feature.deadlines

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import it.polimi.webeep.core.datastore.SessionState
import it.polimi.webeep.core.datastore.TokenProvider
import it.polimi.webeep.feature.deadlines.domain.DeadlineNotifications
import it.polimi.webeep.feature.deadlines.domain.DeadlineReminders
import it.polimi.webeep.feature.deadlines.domain.DeadlinesRepository
import it.polimi.webeep.feature.deadlines.domain.RefreshDeadlinesUseCase
import it.polimi.webeep.feature.deadlines.domain.ReminderPlanner
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.sync.domain.SyncNotifications
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

// The FQN is persisted in WorkManager's queue: moving or renaming this class breaks jobs already enqueued on installed apps.
/**
 * Reminds the user of the deadlines whose time has come since [INPUT_PLANNED_AT], then plans the next reminder. The list is
 * refreshed first, if it takes a moment, because what was handed in since the last sync must not be recalled; without a
 * network the cached one is good enough.
 */
@HiltWorker
class DeadlineReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val tokenProvider: TokenProvider,
    private val refreshDeadlines: RefreshDeadlinesUseCase,
    private val repository: DeadlinesRepository,
    private val settingsRepository: SettingsRepository,
    private val notifications: DeadlineNotifications,
    private val syncNotifications: SyncNotifications,
    private val reminders: DeadlineReminders
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        refreshQuickly()

        val now = System.currentTimeMillis()
        val plannedAt = inputData.getLong(INPUT_PLANNED_AT, now)
        val deadlines = repository.observeDeadlines().first()
        notifications.remind(ReminderPlanner.due(deadlines, settingsRepository.deadlineReminder.first(), plannedAt, now))
        reminders.plan(after = now)
        return Result.success()
    }

    private suspend fun refreshQuickly() {
        // Also loads the session: WorkManager may have started the process just for this.
        tokenProvider.getToken() ?: return
        withTimeoutOrNull(REFRESH_TIMEOUT_MILLIS) { refreshDeadlines.ifSupported() }
        // The sync says it only when it finds out by itself: from now on it stops for lack of a token.
        if (tokenProvider.sessionState.value == SessionState.EXPIRED) syncNotifications.notifySessionExpired()
    }

    /** Keys of the input data; work already queued stores them, so their values must not change. */
    companion object {
        /** The time this work was planned for, in epoch milliseconds. */
        const val INPUT_PLANNED_AT = "planned_at"
        private const val REFRESH_TIMEOUT_MILLIS = 20_000L
    }
}
