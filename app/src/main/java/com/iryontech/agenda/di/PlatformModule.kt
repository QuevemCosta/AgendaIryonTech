package com.iryontech.agenda.di

import com.iryontech.agenda.domain.service.ReminderSync
import com.iryontech.agenda.platform.notification.AlarmScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PlatformModule {

    @Binds
    @Singleton
    abstract fun bindReminderSync(impl: AlarmScheduler): ReminderSync
}
