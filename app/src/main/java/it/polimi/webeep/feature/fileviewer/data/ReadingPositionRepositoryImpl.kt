package it.polimi.webeep.feature.fileviewer.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.core.common.runCatchingCancellable
import it.polimi.webeep.feature.download.domain.downloadKeyOf
import it.polimi.webeep.feature.fileviewer.di.ReadingPositions
import it.polimi.webeep.feature.fileviewer.domain.ReadingPositionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * [ReadingPositionRepository] over its own DataStore file, holding one JSON list, most recent first and capped at
 * [MAX_ENTRIES]. Files are identified by a hash of their download key, so no address is written to disk and a new
 * revision of a file keeps its position. Failures only lose a position, so none is propagated.
 */
@Singleton
class ReadingPositionRepositoryImpl @Inject constructor(@ReadingPositions private val dataStore: DataStore<Preferences>) :
    ReadingPositionRepository {

    private val positionsKey = stringPreferencesKey("positions")

    override suspend fun lastPage(url: String): Int? {
        val key = keyOf(url)
        return runCatchingCancellable { decode(dataStore.data.first()).firstOrNull { it.key == key }?.page }.getOrNull()
    }

    override suspend fun save(url: String, page: Int) {
        val key = keyOf(url)
        runCatchingCancellable {
            dataStore.edit { preferences ->
                val others = decode(preferences).filterNot { it.key == key }
                val entries = if (page > 0) listOf(Position(key, page)) + others else others
                preferences[positionsKey] = Json.encodeToString(entries.take(MAX_ENTRIES))
            }
        }
    }

    override suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private fun keyOf(url: String): String = FileUtils.stableUrlHash(downloadKeyOf(url))

    private fun decode(preferences: Preferences): List<Position> {
        val stored = preferences[positionsKey] ?: return emptyList()
        return runCatchingCancellable { Json.decodeFromString<List<Position>>(stored) }.getOrDefault(emptyList())
    }

    @Serializable
    private data class Position(val key: String, val page: Int)

    private companion object {
        const val MAX_ENTRIES = 100
    }
}
