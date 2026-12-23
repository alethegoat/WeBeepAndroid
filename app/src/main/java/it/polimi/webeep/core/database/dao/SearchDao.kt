package it.polimi.webeep.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import it.polimi.webeep.core.database.entity.ModuleContentEntity
import kotlinx.coroutines.flow.Flow

/** A module and where it is. */
data class LocatedModule(val id: Int, val name: String, val modName: String, val url: String?, val sectionName: String, val courseId: Int)

/** Names of the contents of every course, for the search. */
@Dao
interface SearchDao {

    /** Every module of every course, in the order of the course. */
    @Query(
        "SELECT m.id, m.name, m.modName, m.url, s.name AS sectionName, s.courseId FROM course_modules m " +
            "INNER JOIN course_sections s ON m.sectionId = s.id ORDER BY s.courseId, s.section, m.position"
    )
    fun observeModules(): Flow<List<LocatedModule>>

    /** Every file of every course; the files of a module come in its order. */
    @Query("SELECT * FROM module_contents ORDER BY id")
    fun observeFiles(): Flow<List<ModuleContentEntity>>

    /** How many courses have never been fetched. Those fetched by a version without the times have their sections. */
    @Query(
        "SELECT COUNT(*) FROM courses WHERE id NOT IN (SELECT courseId FROM course_sync_meta) " +
            "AND id NOT IN (SELECT courseId FROM course_sections)"
    )
    fun observeNeverFetchedCount(): Flow<Int>
}
