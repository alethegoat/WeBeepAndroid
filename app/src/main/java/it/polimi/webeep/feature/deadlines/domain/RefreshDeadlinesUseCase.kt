package it.polimi.webeep.feature.deadlines.domain

import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import javax.inject.Inject

/** Refreshes the deadlines and plans the reminders again, because dates move and what is done leaves the list. */
class RefreshDeadlinesUseCase @Inject constructor(private val repository: DeadlinesRepository, private val reminders: DeadlineReminders) {

    /** The list as the server has it now; the reminders are left as they are when it cannot be read. */
    suspend operator fun invoke(): Resource<List<Deadline>> {
        val result = repository.refresh()
        if (result is Resource.Success) reminders.plan()
        return result
    }

    /** For the work in the background: null, without asking for the list, when the server does not have it. */
    suspend fun ifSupported(): Resource<List<Deadline>>? = if (repository.isSupported()) invoke() else null
}
