package it.polimi.webeep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import it.polimi.webeep.core.database.entity.DownloadEntity
import kotlinx.coroutines.flow.Flow

/** A record with the name of its course; [courseName] is null when the course is unknown or no longer enrolled. */
data class DownloadWithCourse(val localName: String, val sizeBytes: Long, val courseId: Int?, val courseName: String?)

/** The record of the files on the device. */
@Dao
interface DownloadDao {

    /** Every record; re-emits on change. */
    @Query("SELECT * FROM downloads")
    fun observeAll(): Flow<List<DownloadEntity>>

    /** Every record with its course; re-emits when either table changes. */
    @Query(
        "SELECT downloads.localName, downloads.sizeBytes, downloads.courseId, courses.fullname AS courseName " +
            "FROM downloads LEFT JOIN courses ON courses.id = downloads.courseId"
    )
    fun observeWithCourse(): Flow<List<DownloadWithCourse>>

    /** Every record, once. */
    @Query("SELECT * FROM downloads")
    suspend fun getAll(): List<DownloadEntity>

    /** The records of one Moodle file, newest first; more than one only while an old version waits to be removed. */
    @Query("SELECT * FROM downloads WHERE fileKey = :fileKey ORDER BY downloadedAt DESC")
    suspend fun findByKey(fileKey: String): List<DownloadEntity>

    /** Inserts or replaces the record with the same name on disk. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(download: DownloadEntity)

    /** Deletes the records of these names on disk. */
    @Query("DELETE FROM downloads WHERE localName IN (:localNames)")
    suspend fun deleteByNames(localNames: List<String>)

    /** Deletes every record. */
    @Query("DELETE FROM downloads")
    suspend fun deleteAll()
}
