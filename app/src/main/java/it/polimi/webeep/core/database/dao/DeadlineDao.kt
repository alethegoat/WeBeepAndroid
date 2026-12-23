package it.polimi.webeep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import it.polimi.webeep.core.database.entity.DeadlineEntity
import kotlinx.coroutines.flow.Flow

/** The user's deadlines, always replaced as a whole. */
@Dao
abstract class DeadlineDao {

    /** Every deadline, soonest first. */
    @Query("SELECT * FROM deadlines ORDER BY dueAt, eventId")
    abstract fun observeAll(): Flow<List<DeadlineEntity>>

    /** When the list was fetched; null when it is empty. */
    @Query("SELECT MAX(syncedAt) FROM deadlines")
    abstract fun observeLastSync(): Flow<Long?>

    @Query("DELETE FROM deadlines")
    protected abstract suspend fun deleteAll()

    @Insert
    protected abstract suspend fun insert(deadlines: List<DeadlineEntity>)

    /**
     * Replaces the list if [isStillWanted], asked inside the transaction: a logout forgets the session first and empties the
     * tables next, so an answer that arrives in between is either refused here or wiped with the rest.
     *
     * @return whether the list was replaced.
     */
    @Transaction
    open suspend fun replaceAll(deadlines: List<DeadlineEntity>, isStillWanted: suspend () -> Boolean): Boolean {
        if (!isStillWanted()) return false
        deleteAll()
        insert(deadlines)
        return true
    }
}
