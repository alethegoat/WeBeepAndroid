package it.polimi.webeep.feature.settings.domain

import it.polimi.webeep.feature.deadlines.domain.DeadlineReminders
import it.polimi.webeep.feature.deadlines.domain.DeadlinesRepository
import it.polimi.webeep.feature.settings.domain.model.DeadlineReminder
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow

/** When the user is reminded of a deadline, as the settings offer it. */
class DeadlineReminderChoice @Inject constructor(
    private val settings: SettingsRepository,
    private val deadlines: DeadlinesRepository,
    private val reminders: DeadlineReminders
) {
    // Starts from "no", so that asking the server never delays the other settings.
    private val hasDeadlines: Flow<Boolean> = combine(
        deadlines.observeDeadlines(),
        flow {
            emit(false)
            emit(deadlines.isSupported())
        }
    ) { cached, supported -> supported || cached.isNotEmpty() }

    /** The saved choice, or null while there is nothing to be reminded of: the server has no deadlines and none is cached. */
    fun observe(): Flow<DeadlineReminder?> =
        combine(settings.deadlineReminder, hasDeadlines) { reminder, offered -> reminder.takeIf { offered } }

    /** Saves [reminder] first, because the reminders are planned from it, then plans them again. */
    suspend fun update(reminder: DeadlineReminder) {
        settings.setDeadlineReminder(reminder)
        reminders.plan()
    }
}
