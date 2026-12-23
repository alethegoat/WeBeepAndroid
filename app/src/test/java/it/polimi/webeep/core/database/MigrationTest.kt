package it.polimi.webeep.core.database

import android.app.Instrumentation
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.io.FileNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val testDb = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(schemaInstrumentation(), WeBeepDatabase::class.java)

    @Test
    fun migrate1To2() {
        helper.createDatabase(testDb, 1).close()
        helper.runMigrationsAndValidate(testDb, 2, true, DatabaseMigrations.MIGRATION_1_2).close()
    }

    @Test
    fun migrate2To3() {
        helper.createDatabase(testDb, 2).close()
        helper.runMigrationsAndValidate(testDb, 3, true, DatabaseMigrations.MIGRATION_2_3).close()
    }

    @Test
    fun migrate3To4() {
        helper.createDatabase(testDb, 3).close()
        helper.runMigrationsAndValidate(testDb, 4, true, DatabaseMigrations.MIGRATION_3_4).close()
    }

    @Test
    fun migrate4To5() {
        helper.createDatabase(testDb, 4).apply {
            execSQL(
                "INSERT INTO courses (id, shortname, fullname, startdate, enddate, isFavourite, lastSyncTimestamp) " +
                    "VALUES (10, 'ACA', 'Advanced Computer Architectures', 0, 0, 0, 0)"
            )
            execSQL("INSERT INTO course_sections (id, courseId, name, section, visible) VALUES (20, 10, 'Intro', 0, 1)")
            execSQL("INSERT INTO course_modules (id, sectionId, name, modName) VALUES (30, 20, 'Slides', 'resource')")
            close()
        }

        val db = helper.runMigrationsAndValidate(testDb, 5, true, DatabaseMigrations.MIGRATION_4_5)

        db.query("SELECT name, position FROM course_modules WHERE id = 30").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Slides", cursor.getString(0))
            assertEquals(0, cursor.getInt(1))
        }
        db.close()
    }

    @Test
    fun migrate5To6() {
        helper.createDatabase(testDb, 5).apply {
            execSQL(
                "INSERT INTO courses (id, shortname, fullname, startdate, enddate, isFavourite, lastSyncTimestamp) " +
                    "VALUES (10, 'ACA', 'Advanced Computer Architectures', 0, 0, 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(testDb, 6, true, DatabaseMigrations.MIGRATION_5_6)

        db.execSQL("INSERT INTO downloads (localName, displayName, sizeBytes, downloadedAt) VALUES ('a.pdf', 'a.pdf', 1, 2)")
        db.query("SELECT fileKey, courseId, timeModified FROM downloads").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertTrue(cursor.isNull(0) && cursor.isNull(1) && cursor.isNull(2))
        }
        db.query("SELECT COUNT(*) FROM courses").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        db.close()
    }

    @Test
    fun migrate6To7_addsAnEmptyTableAndKeepsEveryRow() {
        helper.createDatabase(testDb, 6).apply {
            execSQL(
                "INSERT INTO courses (id, shortname, fullname, startdate, enddate, isFavourite, lastSyncTimestamp) " +
                    "VALUES (10, 'ACA', 'Advanced Computer Architectures', 0, 0, 0, 5)"
            )
            execSQL("INSERT INTO course_sections (id, courseId, name, section, visible) VALUES (20, 10, 'Intro', 0, 1)")
            execSQL("INSERT INTO downloads (localName, displayName, sizeBytes, downloadedAt) VALUES ('a.pdf', 'a.pdf', 1, 2)")
            close()
        }

        val db = helper.runMigrationsAndValidate(testDb, 7, true, DatabaseMigrations.MIGRATION_6_7)

        listOf("courses", "course_sections", "downloads").forEach { table -> assertEquals(table, 1, db.count(table)) }
        assertEquals(0, db.count("course_sync_meta"))
        db.execSQL("INSERT INTO course_sync_meta (courseId, lastSyncedAt) VALUES (10, 99)")
        assertEquals(1, db.count("course_sync_meta"))
        db.close()
    }

    @Test
    fun migrate7To8_addsTheFullFetchTimeAsNeverDone() {
        helper.createDatabase(testDb, 7).apply {
            execSQL(
                "INSERT INTO courses (id, shortname, fullname, startdate, enddate, isFavourite, lastSyncTimestamp) " +
                    "VALUES (10, 'ACA', 'Advanced Computer Architectures', 0, 0, 0, 5)"
            )
            execSQL("INSERT INTO course_sync_meta (courseId, lastSyncedAt) VALUES (10, 99)")
            close()
        }

        val db = helper.runMigrationsAndValidate(testDb, 8, true, DatabaseMigrations.MIGRATION_7_8)

        db.query("SELECT lastSyncedAt, lastFullSyncAt FROM course_sync_meta WHERE courseId = 10").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(99L, cursor.getLong(0))
            assertEquals(0L, cursor.getLong(1))
        }
        db.close()
    }

    @Test
    fun migrateFromEveryEarlierVersion_keepsTheCourses() {
        (1..7).forEach { version ->
            val name = "$testDb-$version"
            helper.createDatabase(name, version).apply {
                execSQL(
                    "INSERT INTO courses (id, shortname, fullname, startdate, enddate, isFavourite, lastSyncTimestamp) " +
                        "VALUES (10, 'ACA', 'Advanced Computer Architectures', 0, 0, 0, 5)"
                )
                close()
            }

            val db = helper.runMigrationsAndValidate(name, 8, true, *DatabaseMigrations.ALL)

            assertEquals("from $version", 1, db.count("courses"))
            assertEquals("from $version", 0, db.count("course_sync_meta"))
            db.close()
        }
    }

    @Test
    fun migrateAll_preservesCachedRows() {
        helper.createDatabase(testDb, 1).apply {
            execSQL(
                "INSERT INTO courses (id, shortname, fullname, startdate, enddate, isFavourite, lastSyncTimestamp) " +
                    "VALUES (10, 'ACA', 'Advanced Computer Architectures', 0, 0, 1, 0)"
            )
            execSQL("INSERT INTO course_sections (id, courseId, name, section, visible) VALUES (20, 10, 'Intro', 0, 1)")
            execSQL("INSERT INTO course_modules (id, sectionId, name, modName) VALUES (30, 20, 'Slides', 'resource')")
            execSQL(
                "INSERT INTO module_contents (moduleId, filename, fileUrl) " +
                    "VALUES (30, 'lesson1.pdf', 'https://webeep.polimi.it/webservice/pluginfile.php/1/lesson1.pdf')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(testDb, 8, true, *DatabaseMigrations.ALL)

        db.query("SELECT fullname, isFavourite FROM courses WHERE id = 10").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Advanced Computer Architectures", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
        }
        db.query("SELECT url, position FROM course_modules WHERE id = 30").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertTrue(cursor.isNull(0))
            assertEquals(0, cursor.getInt(1))
        }
        db.query("SELECT filename, filepath FROM module_contents WHERE moduleId = 30").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("lesson1.pdf", cursor.getString(0))
            assertTrue(cursor.isNull(1))
        }
        db.close()
    }

    @Test
    fun migrate8To9_addsAnEmptyTableOfChangesTiedToTheCourses() {
        helper.createDatabase(testDb, 8).apply {
            execSQL(
                "INSERT INTO courses (id, shortname, fullname, startdate, enddate, isFavourite, lastSyncTimestamp) " +
                    "VALUES (1, 'C1', 'Course 1', 0, 0, 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(testDb, 9, true, DatabaseMigrations.MIGRATION_8_9)

        assertEquals(1, db.count("courses"))
        assertEquals(0, db.count("course_changes"))
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL(
            "INSERT INTO course_changes (courseId, moduleId, filepath, filename, type, detectedAt) VALUES (1, 10, '/', 'a.pdf', 'ADDED', 5)"
        )
        db.execSQL("DELETE FROM courses")
        assertEquals(0, db.count("course_changes"))
        db.close()
    }

    @Test
    fun migrate9To10_addsAnEmptyTableOfDeadlinesThatNeedsNoCourse() {
        helper.createDatabase(testDb, 9).apply {
            execSQL(
                "INSERT INTO courses (id, shortname, fullname, startdate, enddate, isFavourite, lastSyncTimestamp) " +
                    "VALUES (1, 'C1', 'Course 1', 0, 0, 0, 0)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(testDb, 10, true, DatabaseMigrations.MIGRATION_9_10)

        assertEquals(1, db.count("courses"))
        assertEquals(0, db.count("deadlines"))
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL(
            "INSERT INTO deadlines (eventId, courseId, courseName, name, modName, dueAt, syncedAt) " +
                "VALUES (7, 99, 'Another course', 'Homework', 'assign', 5, 6)"
        )
        assertEquals(1, db.count("deadlines"))
        db.close()
    }

    @Test
    fun migrateAll_opensWithCurrentEntities() {
        helper.createDatabase(testDb, 1).close()

        val database = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            WeBeepDatabase::class.java,
            testDb
        )
            .addMigrations(*DatabaseMigrations.ALL)
            .build()
        // Opening validates the migrated schema against the Room entities.
        assertEquals(10, database.openHelper.writableDatabase.version)
        database.close()
    }
}

private fun SupportSQLiteDatabase.count(table: String): Int = query("SELECT COUNT(*) FROM $table").use {
    it.moveToFirst()
    it.getInt(0)
}

/**
 * AGP does not package a unit-test source set's assets, so the exported schemas under
 * `app/schemas` are not reachable through the real asset manager. This instrumentation serves
 * them from the module directory (the Gradle test working directory) through a mocked
 * [AssetManager], which is the only seam [MigrationTestHelper] reads them from.
 */
private fun schemaInstrumentation(): Instrumentation {
    val app = ApplicationProvider.getApplicationContext<Context>()
    val assets = mockk<AssetManager>()
    every { assets.open(any()) } answers {
        val path = firstArg<String>()
        val file = File("schemas", path)
        if (!file.isFile) throw FileNotFoundException(path)
        file.inputStream()
    }
    val schemaContext = object : ContextWrapper(app) {
        override fun getAssets(): AssetManager = assets
    }
    return object : Instrumentation() {
        override fun getContext(): Context = schemaContext

        override fun getTargetContext(): Context = app
    }
}
