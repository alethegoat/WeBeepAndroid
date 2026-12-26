package it.polimi.webeep.feature.sync.data

import android.content.Context
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import it.polimi.webeep.core.di.IoDispatcher
import it.polimi.webeep.feature.sync.domain.SyncStateRepository
import it.polimi.webeep.feature.sync.domain.model.SyncState
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Persists [SyncState] in noBackupFilesDir. Updates are serialized so the periodic and the
 * immediate sync never interleave a read-modify-write, and written through [AtomicFile] so the file is never left half written.
 */
@Singleton
class SyncStateStore internal constructor(private val fileProvider: () -> File, private val ioDispatcher: CoroutineDispatcher) :
    SyncStateRepository {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher
    ) : this({ File(context.noBackupFilesDir, FILE_NAME) }, ioDispatcher)

    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private val version = MutableStateFlow(0)

    @Volatile
    override var clearCount = 0
        private set

    override val lastCheckAt: Flow<Long?> = version
        .map { read().lastCheckAt }
        .distinctUntilChanged()

    override suspend fun read(): SyncState = update { it to it }

    override suspend fun <T> update(block: (SyncState) -> Pair<SyncState, T>): T {
        val (changed, result) = mutex.withLock {
            withContext(ioDispatcher) {
                val current = load()
                val (updated, result) = block(current)
                if (updated != current) write(updated)
                (updated != current) to result
            }
        }
        if (changed) version.update { it + 1 }
        return result
    }

    override suspend fun clear() {
        mutex.withLock {
            clearCount++
            withContext(ioDispatcher) {
                val file = fileProvider()
                AtomicFile(file).delete()
                // Left behind by versions that wrote through their own temporary file.
                File(file.parentFile, "${file.name}.tmp").delete()
            }
        }
        version.update { it + 1 }
    }

    // A missing or corrupt file only costs one silent baseline sync.
    private fun load(): SyncState = runCatching {
        val bytes = AtomicFile(fileProvider()).openRead().use { it.readBytes() }
        json.decodeFromString(SyncState.serializer(), bytes.decodeToString())
    }.getOrDefault(SyncState())

    private fun write(state: SyncState) {
        val bytes = json.encodeToString(SyncState.serializer(), state).encodeToByteArray()
        val file = AtomicFile(fileProvider())
        val stream = file.startWrite()
        var written = false
        try {
            stream.write(bytes)
            written = true
        } finally {
            if (written) file.finishWrite(stream) else file.failWrite(stream)
        }
    }

    /** Holder of [FILE_NAME]. */
    companion object {
        /** Name of the state file in `noBackupFilesDir`; it must not change: existing installs depend on it. */
        const val FILE_NAME = "sync_state.json"
    }
}
