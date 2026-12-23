package it.polimi.webeep.feature.news.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import it.polimi.webeep.feature.news.data.CourseNewsRepositoryImpl
import it.polimi.webeep.feature.news.domain.CourseNewsRepository
import javax.inject.Singleton

/** Binds the news feature's repository. */
@Module
@InstallIn(SingletonComponent::class)
abstract class NewsModule {

    @Binds
    @Singleton
    abstract fun bindCourseNewsRepository(impl: CourseNewsRepositoryImpl): CourseNewsRepository
}
