package it.polimi.webeep.feature.download.data

import android.app.Application
import androidx.room.Room
import it.polimi.webeep.core.database.WeBeepDatabase
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import org.robolectric.RuntimeEnvironment

/** An empty downloads directory and database, and storages over them. */
class DownloadTestEnvironment {
    val context: Application = RuntimeEnvironment.getApplication()
    val directory = File(context.filesDir, "downloads")
    val database = Room.inMemoryDatabaseBuilder(context, WeBeepDatabase::class.java).allowMainThreadQueries().build()
    val dao = database.downloadDao()

    var now = System.currentTimeMillis()
    var freeSpace = Long.MAX_VALUE

    init {
        directory.deleteRecursively()
        File(context.filesDir, "downloads_internal_migrated").delete()
    }

    /** A new instance behaves like a new process: it reconciles again. */
    fun storage(maxBytes: Long = 1_000_000L) = DownloadStorage(
        context = context,
        downloadDao = dao,
        contentDao = database.courseContentDao(),
        ioDispatcher = Dispatchers.IO,
        maxBytes = maxBytes,
        usableSpace = { freeSpace },
        clock = { now }
    )

    fun close() = database.close()

    fun names(): List<String> = directory.list().orEmpty().sorted()
}

/** A version of a Moodle resource; [revision] changes the URL, [time] the modification time. */
fun resourceFile(id: Int = 1, revision: Int = 1, time: Long? = 100L, name: String = "notes.pdf") = DownloadableFile.of(
    url = "https://webeep.polimi.it/webservice/pluginfile.php/$id/mod_resource/content/$revision/$name",
    name = name,
    timeModified = time,
    courseId = 7
)

/** Opens, writes [content] and commits, as a successful worker does. */
suspend fun DownloadStorage.save(file: DownloadableFile, content: String = "data"): Boolean {
    val partial = checkNotNull(open(file))
    partial.openOutput(append = false).use { it.write(content.toByteArray()) }
    return commit(partial)
}
