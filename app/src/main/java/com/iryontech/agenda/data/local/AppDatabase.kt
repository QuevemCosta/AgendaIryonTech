package com.iryontech.agenda.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.iryontech.agenda.data.local.dao.AppointmentDao
import com.iryontech.agenda.data.local.dao.BackupHistoryDao
import com.iryontech.agenda.data.local.dao.ClientDao
import com.iryontech.agenda.data.local.dao.HistoryDao
import com.iryontech.agenda.data.local.dao.ReminderDao
import com.iryontech.agenda.data.local.entity.AppointmentEntity
import com.iryontech.agenda.data.local.entity.AppointmentHistoryEntity
import com.iryontech.agenda.data.local.entity.AppointmentReminderEntity
import com.iryontech.agenda.data.local.entity.BackupHistoryEntity
import com.iryontech.agenda.data.local.entity.ClientEntity

@Database(
    entities = [
        ClientEntity::class,
        AppointmentEntity::class,
        AppointmentReminderEntity::class,
        AppointmentHistoryEntity::class,
        BackupHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clientDao(): ClientDao
    abstract fun appointmentDao(): AppointmentDao
    abstract fun reminderDao(): ReminderDao
    abstract fun historyDao(): HistoryDao
    abstract fun backupHistoryDao(): BackupHistoryDao
}
