package it.polimi.webeep.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import it.polimi.webeep.core.database.dao.CourseChangeDao
import it.polimi.webeep.core.database.dao.CourseContentDao
import it.polimi.webeep.core.database.dao.CourseDao
import it.polimi.webeep.core.database.dao.DeadlineDao
import it.polimi.webeep.core.database.dao.DownloadDao
import it.polimi.webeep.core.database.dao.SearchDao
import it.polimi.webeep.core.database.entity.CourseChangeEntity
import it.polimi.webeep.core.database.entity.CourseEntity
import it.polimi.webeep.core.database.entity.CourseModuleEntity
import it.polimi.webeep.core.database.entity.CourseSectionEntity
import it.polimi.webeep.core.database.entity.CourseSyncMetaEntity
import it.polimi.webeep.core.database.entity.DeadlineEntity
import it.polimi.webeep.core.database.entity.DownloadEntity
import it.polimi.webeep.core.database.entity.ModuleContentEntity

/**
 * Local cache of the user's courses and their contents, so screens work offline.
 *
 * Apart from the record of the files on the device and of what changed in the courses, it only holds data that Moodle can
 * provide again, never credentials. Bumping the database version requires a migration in [DatabaseMigrations] and an exported schema.
 */
@Database(
    entities = [
        CourseEntity::class,
        CourseSectionEntity::class,
        CourseModuleEntity::class,
        ModuleContentEntity::class,
        DownloadEntity::class,
        CourseSyncMetaEntity::class,
        CourseChangeEntity::class,
        DeadlineEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class WeBeepDatabase : RoomDatabase() {

    abstract fun courseDao(): CourseDao

    abstract fun courseContentDao(): CourseContentDao

    abstract fun downloadDao(): DownloadDao

    abstract fun courseChangeDao(): CourseChangeDao

    abstract fun deadlineDao(): DeadlineDao

    abstract fun searchDao(): SearchDao
}
