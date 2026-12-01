package com.iryontech.agenda.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentStatus
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "clients",
    indices = [
        Index(value = ["name"]),
        Index(value = ["phone"]),
        Index(value = ["is_archived"])
    ]
)
data class ClientEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "appointments",
    foreignKeys = [
        ForeignKey(
            entity = ClientEntity::class,
            parentColumns = ["id"],
            childColumns = ["client_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AppointmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["original_appointment_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["client_id"]),
        Index(value = ["start_time_millis"]),
        Index(value = ["end_time_millis"]),
        Index(value = ["status"]),
        Index(value = ["original_appointment_id"])
    ]
)
data class AppointmentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "client_id")
    val clientId: Long,
    val title: String,
    val details: String = "",
    val category: AppointmentCategory,
    @ColumnInfo(name = "start_time_millis")
    val startTimeMillis: Long,
    @ColumnInfo(name = "end_time_millis")
    val endTimeMillis: Long,
    @ColumnInfo(name = "final_value_cents")
    val finalValueCents: Long? = null,
    @ColumnInfo(name = "address_snapshot")
    val addressSnapshot: String = "",
    val status: AppointmentStatus = AppointmentStatus.SCHEDULED,
    @ColumnInfo(name = "original_appointment_id")
    val originalAppointmentId: Long? = null,
    @ColumnInfo(name = "completed_at_millis")
    val completedAtMillis: Long? = null,
    @ColumnInfo(name = "completion_notes")
    val completionNotes: String? = null,
    @ColumnInfo(name = "cancellation_reason")
    val cancellationReason: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "appointment_reminders",
    foreignKeys = [
        ForeignKey(
            entity = AppointmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["appointment_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["appointment_id"]),
        Index(value = ["trigger_at_millis"])
    ]
)
data class AppointmentReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "appointment_id")
    val appointmentId: Long,
    @ColumnInfo(name = "offset_minutes")
    val offsetMinutes: Int,
    @ColumnInfo(name = "trigger_at_millis")
    val triggerAtMillis: Long,
    val enabled: Boolean = true,
    val fired: Boolean = false
)

@Serializable
@Entity(
    tableName = "appointment_history",
    foreignKeys = [
        ForeignKey(
            entity = AppointmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["appointment_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["appointment_id"])]
)
data class AppointmentHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "appointment_id")
    val appointmentId: Long,
    val action: String,
    val description: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_history")
data class BackupHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    @ColumnInfo(name = "uri_string")
    val uriString: String,
    @ColumnInfo(name = "is_automatic")
    val isAutomatic: Boolean,
    val success: Boolean,
    val message: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
