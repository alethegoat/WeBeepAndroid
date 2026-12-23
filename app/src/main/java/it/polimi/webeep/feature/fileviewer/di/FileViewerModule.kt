package it.polimi.webeep.feature.fileviewer.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import it.polimi.webeep.feature.fileviewer.data.FileContentRepositoryImpl
import it.polimi.webeep.feature.fileviewer.data.ReadingPositionRepositoryImpl
import it.polimi.webeep.feature.fileviewer.domain.FileContentRepository
import it.polimi.webeep.feature.fileviewer.domain.ReadingPositionRepository
import javax.inject.Qualifier
import javax.inject.Singleton

/** The DataStore of the PDF reading positions, apart from the settings one. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ReadingPositions

/** Binds the file viewer's repositories. */
@Module
@InstallIn(SingletonComponent::class)
abstract class FileViewerModule {

    @Binds
    abstract fun bindFileContentRepository(impl: FileContentRepositoryImpl): FileContentRepository

    @Binds
    abstract fun bindReadingPositionRepository(impl: ReadingPositionRepositoryImpl): ReadingPositionRepository

    /** The providers, which need concrete functions. */
    companion object {
        /** A file of its own, so that a damaged or wiped list of positions never touches the settings. */
        @Provides
        @Singleton
        @ReadingPositions
        fun provideReadingPositionsStore(@ApplicationContext context: Context): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }) {
                context.preferencesDataStoreFile("reading_positions")
            }
    }
}
