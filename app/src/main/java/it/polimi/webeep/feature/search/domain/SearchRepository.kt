package it.polimi.webeep.feature.search.domain

import it.polimi.webeep.feature.search.domain.model.SearchEntry
import kotlinx.coroutines.flow.Flow

/** The contents of every course that are on the device, by name. */
interface SearchRepository {

    /** Files, folders, links and activities, in the order of their course. */
    fun observeEntries(): Flow<List<SearchEntry>>

    /** How many courses have never been downloaded: nothing in them can be found. */
    fun observeMissingCourses(): Flow<Int>
}
