package it.polimi.webeep.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Versioned Room migrations; they replace the destructive fallback in production.
 * Each one must stay as shipped: installed databases still run it, and `app/schemas` holds the matching schema.
 */
object DatabaseMigrations {

    /** Version bump only. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Unchanged schema between v1 and v2 (same identity hash); version bump only.
        }
    }

    /** Adds the module page `url`. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE course_modules ADD COLUMN url TEXT")
        }
    }

    /** Adds the file `filepath` (directory inside a folder module). */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE module_contents ADD COLUMN filepath TEXT")
        }
    }

    /** Adds the module `position`; rows cached before the migration keep position 0 until the course is next refreshed. */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE course_modules ADD COLUMN position INTEGER NOT NULL DEFAULT 0")
        }
    }

    /** Adds the `downloads` table. */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `downloads` (`localName` TEXT NOT NULL, `fileKey` TEXT, `courseId` INTEGER, " +
                    "`displayName` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `timeModified` INTEGER, " +
                    "`downloadedAt` INTEGER NOT NULL, PRIMARY KEY(`localName`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_downloads_fileKey` ON `downloads` (`fileKey`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_downloads_courseId` ON `downloads` (`courseId`)")
        }
    }

    /** Adds the `course_sync_meta` table; courses cached before it have no row until they are next refreshed. */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `course_sync_meta` (`courseId` INTEGER NOT NULL, `lastSyncedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`courseId`), FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
        }
    }

    /** Adds the time of the last full fetch; 0 for existing rows, so that their next check is a full one. */
    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE course_sync_meta ADD COLUMN lastFullSyncAt INTEGER NOT NULL DEFAULT 0")
        }
    }

    /** Adds the `course_changes` table, empty: what changed before is not known. */
    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `course_changes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`courseId` INTEGER NOT NULL, `moduleId` INTEGER NOT NULL, `filepath` TEXT NOT NULL, `filename` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, `detectedAt` INTEGER NOT NULL, `seenAt` INTEGER, " +
                    "FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_course_changes_courseId_moduleId_filepath_filename` " +
                    "ON `course_changes` (`courseId`, `moduleId`, `filepath`, `filename`)"
            )
        }
    }

    /** Adds the `deadlines` table, filled by the next refresh. */
    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `deadlines` (`eventId` INTEGER NOT NULL, `courseId` INTEGER NOT NULL, " +
                    "`courseName` TEXT NOT NULL, `name` TEXT NOT NULL, `modName` TEXT NOT NULL, `dueAt` INTEGER NOT NULL, " +
                    "`url` TEXT, `syncedAt` INTEGER NOT NULL, PRIMARY KEY(`eventId`))"
            )
        }
    }

    /** All migrations in order, as passed to the database builder. */
    val ALL: Array<Migration> =
        arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10
        )
}
