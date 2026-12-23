package it.polimi.webeep.feature.deadlines.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import it.polimi.webeep.feature.deadlines.data.DeadlineNotifier
import it.polimi.webeep.feature.deadlines.data.DeadlineReminderScheduler
import it.polimi.webeep.feature.deadlines.data.DeadlinesRepositoryImpl
import it.polimi.webeep.feature.deadlines.domain.DeadlineNotifications
import it.polimi.webeep.feature.deadlines.domain.DeadlineReminders
import it.polimi.webeep.feature.deadlines.domain.DeadlinesRepository
import javax.inject.Singleton

/** Binds the deadlines feature's domain interfaces to their singleton implementations. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DeadlinesModule {

    @Binds
    @Singleton
    abstract fun bindDeadlinesRepository(impl: DeadlinesRepositoryImpl): DeadlinesRepository

    @Binds
    @Singleton
    abstract fun bindDeadlineReminders(impl: DeadlineReminderScheduler): DeadlineReminders

    @Binds
    @Singleton
    abstract fun bindDeadlineNotifications(impl: DeadlineNotifier): DeadlineNotifications
}
