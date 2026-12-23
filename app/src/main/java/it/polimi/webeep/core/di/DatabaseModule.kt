package it.polimi.webeep.core.di

import android.app.Application
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import it.polimi.webeep.BuildConfig
import it.polimi.webeep.core.database.DatabaseMigrations
import it.polimi.webeep.core.database.WeBeepDatabase
import it.polimi.webeep.core.database.dao.CourseChangeDao
import it.polimi.webeep.core.database.dao.CourseContentDao
import it.polimi.webeep.core.database.dao.CourseDao
import it.polimi.webeep.core.database.dao.DeadlineDao
import it.polimi.webeep.core.database.dao.DownloadDao
import it.polimi.webeep.core.database.dao.SearchDao
import javax.inject.Singleton

/** Provides the Room database and its DAOs. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private const val DATABASE_NAME = "webeep_database"

    /**
     * Full destructive fallback is DEBUG-only; production relies on explicit migrations
     * and only drops the database on a version downgrade (downloaded files are recorded again from disk).
     */
    @Provides
    @Singleton
    @Suppress("SpreadOperator") // One-time copy at startup.
    fun provideDatabase(application: Application): WeBeepDatabase {
        val builder = Room.databaseBuilder(
            application,
            WeBeepDatabase::class.java,
            DATABASE_NAME
        )
            .addMigrations(*DatabaseMigrations.ALL)
        if (BuildConfig.DEBUG) {
            builder.fallbackToDestructiveMigration(dropAllTables = true)
        } else {
            builder.fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
        }
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideCourseDao(database: WeBeepDatabase): CourseDao = database.courseDao()

    @Provides
    @Singleton
    fun provideCourseContentDao(database: WeBeepDatabase): CourseContentDao = database.courseContentDao()

    @Provides
    @Singleton
    fun provideDownloadDao(database: WeBeepDatabase): DownloadDao = database.downloadDao()

    @Provides
    @Singleton
    fun provideCourseChangeDao(database: WeBeepDatabase): CourseChangeDao = database.courseChangeDao()

    @Provides
    @Singleton
    fun provideDeadlineDao(database: WeBeepDatabase): DeadlineDao = database.deadlineDao()

    @Provides
    @Singleton
    fun provideSearchDao(database: WeBeepDatabase): SearchDao = database.searchDao()
}
