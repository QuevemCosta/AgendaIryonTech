package com.iryontech.agenda.di

import android.content.Context
import androidx.room.Room
import com.iryontech.agenda.data.local.AppDatabase
import com.iryontech.agenda.data.local.dao.AppointmentDao
import com.iryontech.agenda.data.local.dao.BackupHistoryDao
import com.iryontech.agenda.data.local.dao.ClientDao
import com.iryontech.agenda.data.local.dao.HistoryDao
import com.iryontech.agenda.data.local.dao.ReminderDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "agenda_iryontech.db"
        ).build()

    @Provides
    fun provideClientDao(db: AppDatabase): ClientDao = db.clientDao()

    @Provides
    fun provideAppointmentDao(db: AppDatabase): AppointmentDao = db.appointmentDao()

    @Provides
    fun provideReminderDao(db: AppDatabase): ReminderDao = db.reminderDao()

    @Provides
    fun provideHistoryDao(db: AppDatabase): HistoryDao = db.historyDao()

    @Provides
    fun provideBackupHistoryDao(db: AppDatabase): BackupHistoryDao = db.backupHistoryDao()
}
