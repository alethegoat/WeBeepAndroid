package it.polimi.webeep.feature.deadlines.data

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import it.polimi.webeep.feature.deadlines.DeadlineReminderWorker
import it.polimi.webeep.feature.deadlines.domain.DeadlineNotifications
import it.polimi.webeep.feature.deadlines.domain.DeadlineReminders
import it.polimi.webeep.feature.deadlines.domain.DeadlinesRepository
import it.polimi.webeep.feature.deadlines.domain.ReminderPlanner
import it.polimi.webeep.feature.settings.domain.SettingsRepository
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [DeadlineReminders] on WorkManager, with one work waiting at a time, for the next reminder: the work plans the one after
 * it. A work per deadline would fill the few places that WorkManager has with Android and hold back the sync and the
 * downloads. No exact alarm is used: that needs a permission, and a reminder can be some minutes late.
 *
 * The time a work is planned for is part of its unique name, so that a running work can plan the next one without
 * cancelling itself, and is in a tag, where it can be read back.
 */
@Singleton
class DeadlineReminderScheduler internal constructor(
    private val repository: DeadlinesRepository,
    private val settingsRepository: SettingsRepository,
    private val notifications: DeadlineNotifications,
    private val workManagerProvider: () -> WorkManager
) : DeadlineReminders {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        repository: DeadlinesRepository,
        settingsRepository: SettingsRepository,
        notifications: DeadlineNotifications
    ) : this(repository, settingsRepository, notifications, { WorkManager.getInstance(context) })

    private val workManager: WorkManager
        get() = workManagerProvider()

    // The sync, the screen, the settings and the reminders themselves can plan at the same moment.
    private val lock = Mutex()

    override suspend fun plan(after: Long) {
        lock.withLock {
            val setting = settingsRepository.deadlineReminder.first()
            val waiting = workManager.getWorkInfosByTagFlow(TAG).first().filter { it.state == WorkInfo.State.ENQUEUED }
            if (setting == DeadlineReminder.OFF) {
                waiting.forEach { workManager.cancelWorkById(it.id) }
                return
            }

            // Android has not run it yet: it still has to, and will plan the next one.
            val isOneLate = waiting.any { it.plannedAt() <= after }
            val next = if (isOneLate) null else ReminderPlanner.nextTime(repository.observeDeadlines().first(), setting, after)
            waiting.filter { it.plannedAt() > after && it.plannedAt() != next }.forEach { workManager.cancelWorkById(it.id) }
            if (next != null) enqueue(next)
        }
    }

    private fun enqueue(plannedAt: Long) {
        val delay = (plannedAt - System.currentTimeMillis()).coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<DeadlineReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(DeadlineReminderWorker.INPUT_PLANNED_AT to plannedAt))
            .addTag(TAG)
            .addTag("$PLANNED_AT_TAG$plannedAt")
            .build()
        workManager.enqueueUniqueWork("$TAG:$plannedAt", ExistingWorkPolicy.KEEP, request)
    }

    override suspend fun cancelAll() {
        lock.withLock {
            workManager.cancelAllWorkByTag(TAG)
            notifications.cancelAll()
        }
    }

    private fun WorkInfo.plannedAt(): Long =
        tags.firstOrNull { it.startsWith(PLANNED_AT_TAG) }?.removePrefix(PLANNED_AT_TAG)?.toLongOrNull() ?: 0L

    /** Names stored by WorkManager. */
    companion object {
        /** Tag of every reminder and start of its unique name; it is stored by WorkManager, so it must not change. */
        const val TAG = "deadline_reminder"
        private const val PLANNED_AT_TAG = "planned_at:"
    }
}
