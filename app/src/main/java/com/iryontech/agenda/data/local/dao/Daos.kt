package com.iryontech.agenda.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.iryontech.agenda.data.local.entity.AppointmentEntity
import com.iryontech.agenda.data.local.entity.AppointmentHistoryEntity
import com.iryontech.agenda.data.local.entity.AppointmentReminderEntity
import com.iryontech.agenda.data.local.entity.BackupHistoryEntity
import com.iryontech.agenda.data.local.entity.ClientEntity
import com.iryontech.agenda.domain.model.AppointmentStatus
import kotlinx.coroutines.flow.Flow

data class AppointmentWithClientAndReminders(
    @Embedded val appointment: AppointmentEntity,
    @Relation(
        parentColumn = "client_id",
        entityColumn = "id"
    )
    val client: ClientEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "appointment_id"
    )
    val reminders: List<AppointmentReminderEntity>
)

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY is_archived ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients WHERE is_archived = 0 ORDER BY name COLLATE NOCASE ASC")
    fun observeActive(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun getById(id: Long): ClientEntity?

    @Query("SELECT * FROM clients")
    suspend fun getAllSnapshot(): List<ClientEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(client: ClientEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(clients: List<ClientEntity>)

    @Update
    suspend fun update(client: ClientEntity)

    @Query("UPDATE clients SET is_archived = :archived, updated_at = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, updatedAt: Long)

    @Query("SELECT * FROM clients WHERE (LOWER(name) = LOWER(:name) OR (phone != '' AND phone = :phone)) AND id != :excludeId")
    suspend fun findPotentialDuplicates(name: String, phone: String, excludeId: Long = 0): List<ClientEntity>

    @Query("DELETE FROM clients")
    suspend fun deleteAll()
}

@Dao
interface AppointmentDao {
    @Transaction
    @Query("SELECT * FROM appointments ORDER BY start_time_millis ASC")
    fun observeAllWithDetails(): Flow<List<AppointmentWithClientAndReminders>>

    @Transaction
    @Query("SELECT * FROM appointments WHERE start_time_millis >= :fromMillis AND start_time_millis < :toMillis ORDER BY start_time_millis ASC")
    fun observeInRange(fromMillis: Long, toMillis: Long): Flow<List<AppointmentWithClientAndReminders>>

    @Transaction
    @Query("SELECT * FROM appointments WHERE id = :id")
    fun observeById(id: Long): Flow<AppointmentWithClientAndReminders?>

    @Transaction
    @Query("SELECT * FROM appointments WHERE id = :id")
    suspend fun getByIdWithDetails(id: Long): AppointmentWithClientAndReminders?

    @Query("SELECT * FROM appointments WHERE id = :id")
    suspend fun getById(id: Long): AppointmentEntity?

    @Query("SELECT * FROM appointments ORDER BY start_time_millis ASC")
    suspend fun getAllSnapshot(): List<AppointmentEntity>

    @Query("""
        SELECT COUNT(*) FROM appointments 
        WHERE id != :excludeId
          AND status IN (:blockingStatuses)
          AND start_time_millis < :endMillis
          AND end_time_millis > :startMillis
    """)
    suspend fun countOverlapping(
        startMillis: Long,
        endMillis: Long,
        excludeId: Long = 0,
        blockingStatuses: List<AppointmentStatus> = listOf(
            AppointmentStatus.SCHEDULED,
            AppointmentStatus.CONFIRMED,
            AppointmentStatus.COMPLETED
        )
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(appointment: AppointmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(appointments: List<AppointmentEntity>)

    @Update
    suspend fun update(appointment: AppointmentEntity)

    @Query("DELETE FROM appointments")
    suspend fun deleteAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM appointment_reminders WHERE appointment_id = :appointmentId ORDER BY offset_minutes DESC")
    suspend fun getByAppointmentId(appointmentId: Long): List<AppointmentReminderEntity>

    @Query("SELECT * FROM appointment_reminders")
    suspend fun getAllSnapshot(): List<AppointmentReminderEntity>

    @Query("""
        SELECT r.* FROM appointment_reminders r
        INNER JOIN appointments a ON r.appointment_id = a.id
        WHERE r.enabled = 1 AND r.fired = 0 AND r.trigger_at_millis > :nowMillis
          AND a.status IN ('SCHEDULED', 'CONFIRMED')
    """)
    suspend fun getPendingFutureReminders(nowMillis: Long): List<AppointmentReminderEntity>

    @Query("SELECT * FROM appointment_reminders WHERE id = :id")
    suspend fun getById(id: Long): AppointmentReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<AppointmentReminderEntity>): List<Long>

    @Query("UPDATE appointment_reminders SET fired = 1 WHERE id = :id")
    suspend fun markFired(id: Long)

    @Query("DELETE FROM appointment_reminders WHERE appointment_id = :appointmentId")
    suspend fun deleteByAppointmentId(appointmentId: Long)

    @Query("DELETE FROM appointment_reminders")
    suspend fun deleteAll()
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM appointment_history WHERE appointment_id = :appointmentId ORDER BY created_at DESC")
    fun observeByAppointmentId(appointmentId: Long): Flow<List<AppointmentHistoryEntity>>

    @Query("SELECT * FROM appointment_history")
    suspend fun getAllSnapshot(): List<AppointmentHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: AppointmentHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<AppointmentHistoryEntity>)

    @Query("DELETE FROM appointment_history")
    suspend fun deleteAll()
}

@Dao
interface BackupHistoryDao {
    @Query("SELECT * FROM backup_history ORDER BY created_at DESC LIMIT 30")
    fun observeRecent(): Flow<List<BackupHistoryEntity>>

    @Insert
    suspend fun insert(entry: BackupHistoryEntity): Long
}
