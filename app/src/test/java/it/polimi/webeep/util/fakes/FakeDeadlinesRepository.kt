package it.polimi.webeep.util.fakes

import it.polimi.webeep.core.common.DataError
import it.polimi.webeep.core.common.Resource
import it.polimi.webeep.feature.deadlines.domain.DeadlinesRepository
import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeDeadlinesRepository : DeadlinesRepository {
    val cached = MutableStateFlow<List<Deadline>>(emptyList())
    val lastSync = MutableStateFlow<Long?>(null)
    var supported = true
    var refreshCount = 0

    /** What the server answers; a success is also cached. */
    var onRefresh: suspend () -> Resource<List<Deadline>> = { Resource.Error(DataError.Network) }

    override fun observeDeadlines(): Flow<List<Deadline>> = cached

    override fun observeLastSync(): Flow<Long?> = lastSync

    override suspend fun isSupported(): Boolean = supported

    override suspend fun refresh(): Resource<List<Deadline>> {
        refreshCount++
        val result = onRefresh()
        if (result is Resource.Success) cached.value = result.data
        return result
    }
}
