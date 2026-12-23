package it.polimi.webeep.feature.search.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import it.polimi.webeep.feature.search.data.SearchRepositoryImpl
import it.polimi.webeep.feature.search.domain.SearchRepository
import javax.inject.Singleton

/** Binds the search feature's repository to its singleton implementation. */
@Module
@InstallIn(SingletonComponent::class)
abstract class SearchModule {

    @Binds
    @Singleton
    abstract fun bindSearchRepository(impl: SearchRepositoryImpl): SearchRepository
}
