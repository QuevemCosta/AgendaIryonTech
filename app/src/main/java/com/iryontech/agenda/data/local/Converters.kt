package com.iryontech.agenda.data.local

import androidx.room.TypeConverter
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentStatus

class Converters {
    @TypeConverter
    fun fromCategory(value: AppointmentCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): AppointmentCategory = AppointmentCategory.valueOf(value)

    @TypeConverter
    fun fromStatus(value: AppointmentStatus): String = value.name

    @TypeConverter
    fun toStatus(value: String): AppointmentStatus = AppointmentStatus.valueOf(value)
}
