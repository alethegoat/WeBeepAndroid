package it.polimi.webeep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import it.polimi.webeep.core.database.entity.DownloadEntity
import kotlinx.coroutines.flow.Flow

/** The record of the files on the device. */
@Dao
interface DownloadDao {

    /** Every record; re-emits on change. */
    @Query("SELECT * FROM downloads")
    fun observeAll(): Flow<List<DownloadEntity>>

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
