package it.polimi.webeep.util.fakes

import it.polimi.webeep.feature.search.domain.SearchRepository
import it.polimi.webeep.feature.search.domain.model.SearchEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSearchRepository : SearchRepository {
    /** Silent until something is emitted, like a database that is still being read. */
    val entries = MutableSharedFlow<List<SearchEntry>>(replay = 1)
    val missingCourses = MutableStateFlow(0)

    override fun observeEntries(): Flow<List<SearchEntry>> = entries

    override fun observeMissingCourses(): Flow<Int> = missingCourses
}
