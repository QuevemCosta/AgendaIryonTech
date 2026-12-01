package com.iryontech.agenda

import com.iryontech.agenda.backup.BackupCryptoManager
import com.iryontech.agenda.domain.model.Appointment
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.model.PeriodFilter
import com.iryontech.agenda.domain.rules.BusinessRules
import com.iryontech.agenda.domain.util.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class BusinessRulesTest {

    private fun sampleAppointment(
        id: Long = 1L,
        status: AppointmentStatus = AppointmentStatus.SCHEDULED,
        category: AppointmentCategory = AppointmentCategory.TECHNICAL_VISIT,
        date: LocalDate = LocalDate.of(2026, 12, 1),
        startHour: Int = 14,
        startMinute: Int = 0,
        endHour: Int = 15,
        endMinute: Int = 0,
        finalValueCents: Long? = null
    ): Appointment {
        val start = DateTimeUtils.toEpochMillis(date, LocalTime.of(startHour, startMinute))
        val end = DateTimeUtils.toEpochMillis(date, LocalTime.of(endHour, endMinute))
        return Appointment(
            id = id,
            clientId = 10L,
            clientName = "Cliente Teste",
            title = "Manutenção",
            category = category,
            startTimeMillis = start,
            endTimeMillis = end,
            status = status,
            finalValueCents = finalValueCents
        )
    }

    @Test
    fun `overlapping appointment 14h-15h vs 14h30-15h30 detects conflict`() {
        val existing = listOf(sampleAppointment(id = 1L, startHour = 14, endHour = 15))
        val date = LocalDate.of(2026, 12, 1)
        val newStart = DateTimeUtils.toEpochMillis(date, LocalTime.of(14, 30))
        val newEnd = DateTimeUtils.toEpochMillis(date, LocalTime.of(15, 30))

        assertTrue(BusinessRules.hasScheduleConflict(existing, newStart, newEnd))
    }

    @Test
    fun `adjacent appointments 14h-15h and 15h-16h do not conflict`() {
        val existing = listOf(sampleAppointment(id = 1L, startHour = 14, endHour = 15))
        val date = LocalDate.of(2026, 12, 1)
        val newStart = DateTimeUtils.toEpochMillis(date, LocalTime.of(15, 0))
        val newEnd = DateTimeUtils.toEpochMillis(date, LocalTime.of(16, 0))

        assertFalse(BusinessRules.hasScheduleConflict(existing, newStart, newEnd))
    }

    @Test
    fun `cancelled not-done and rescheduled appointments do not block time slots`() {
        val existing = listOf(
            sampleAppointment(id = 1L, status = AppointmentStatus.CANCELLED, startHour = 10, endHour = 11),
            sampleAppointment(id = 2L, status = AppointmentStatus.NOT_DONE, startHour = 11, endHour = 12),
            sampleAppointment(id = 3L, status = AppointmentStatus.RESCHEDULED, startHour = 12, endHour = 13)
        )
        val date = LocalDate.of(2026, 12, 1)

        assertFalse(
            BusinessRules.hasScheduleConflict(
                existing,
                DateTimeUtils.toEpochMillis(date, LocalTime.of(10, 0)),
                DateTimeUtils.toEpochMillis(date, LocalTime.of(13, 0))
            )
        )
    }

    @Test
    fun `editing same appointment excludes itself from conflict check`() {
        val existing = listOf(sampleAppointment(id = 5L, startHour = 14, endHour = 15))
        val date = LocalDate.of(2026, 12, 1)
        val start = DateTimeUtils.toEpochMillis(date, LocalTime.of(14, 0))
        val end = DateTimeUtils.toEpochMillis(date, LocalTime.of(15, 0))

        assertFalse(BusinessRules.hasScheduleConflict(existing, start, end, excludeId = 5L))
    }

    @Test
    fun `appointment input validation checks required fields and time order`() {
        assertNotNull(BusinessRules.validateAppointmentInput(0L, "Visita", 1000L, 2000L))
        assertNotNull(BusinessRules.validateAppointmentInput(1L, "   ", 1000L, 2000L))
        assertNotNull(BusinessRules.validateAppointmentInput(1L, "Visita", 2000L, 2000L))
        assertNotNull(BusinessRules.validateAppointmentInput(1L, "Visita", 3000L, 2000L))
        assertNull(BusinessRules.validateAppointmentInput(1L, "Visita", 1000L, 2000L))
    }

    @Test
    fun `overdue status applies only to active past appointments`() {
        val now = DateTimeUtils.toEpochMillis(LocalDate.of(2026, 12, 1), LocalTime.of(16, 0))
        val pastScheduled = sampleAppointment(status = AppointmentStatus.SCHEDULED, endHour = 15)
        val pastConfirmed = sampleAppointment(status = AppointmentStatus.CONFIRMED, endHour = 15)
        val pastCompleted = sampleAppointment(status = AppointmentStatus.COMPLETED, endHour = 15)
        val futureScheduled = sampleAppointment(status = AppointmentStatus.SCHEDULED, endHour = 18)

        assertTrue(pastScheduled.isOverdue(now))
        assertTrue(pastConfirmed.isOverdue(now))
        assertFalse(pastCompleted.isOverdue(now))
        assertFalse(futureScheduled.isOverdue(now))
    }

    @Test
    fun `dashboard indicators sum only completed appointments and ignore null values`() {
        val list = listOf(
            sampleAppointment(id = 1L, status = AppointmentStatus.COMPLETED, category = AppointmentCategory.TECHNICAL_VISIT, finalValueCents = 15000L),
            sampleAppointment(id = 2L, status = AppointmentStatus.COMPLETED, category = AppointmentCategory.REMOTE_SUPPORT, finalValueCents = 0L),
            sampleAppointment(id = 3L, status = AppointmentStatus.COMPLETED, category = AppointmentCategory.REMOTE_SUPPORT, finalValueCents = null),
            sampleAppointment(id = 4L, status = AppointmentStatus.CANCELLED, category = AppointmentCategory.TECHNICAL_VISIT, finalValueCents = 99900L),
            sampleAppointment(id = 5L, status = AppointmentStatus.NOT_DONE, category = AppointmentCategory.EQUIPMENT_DELIVERY)
        )

        val ind = BusinessRules.calculateIndicators(list)
        assertEquals(5, ind.totalAppointments)
        assertEquals(3, ind.completedCount)
        assertEquals(1, ind.cancelledCount)
        assertEquals(1, ind.notDoneCount)
        assertEquals(2, ind.technicalVisitCount)
        assertEquals(2, ind.remoteSupportCount)
        assertEquals(15000L, ind.totalCompletedValueCents)
    }

    @Test
    fun `period filters compute expected boundaries`() {
        val today = LocalDate.of(2026, 12, 15)
        val (todayStart, todayEnd) = DateTimeUtils.periodRangeMillis(PeriodFilter.TODAY, today = today)
        assertEquals(DateTimeUtils.startOfDayMillis(today), todayStart)
        assertEquals(DateTimeUtils.endOfDayExclusiveMillis(today), todayEnd)

        val (prevStart, prevEnd) = DateTimeUtils.periodRangeMillis(PeriodFilter.PREVIOUS_MONTH, today = today)
        assertEquals(LocalDate.of(2026, 11, 1), DateTimeUtils.toLocalDate(prevStart))
        assertEquals(LocalDate.of(2026, 12, 1), DateTimeUtils.toLocalDate(prevEnd))
    }

    @Test(expected = Exception::class)
    fun `backup decryption fails with wrong password`() {
        val crypto = BackupCryptoManager()
        val encrypted = crypto.encrypt("dados".toByteArray(), "senhaCorreta")
        crypto.decrypt(encrypted, "senhaErrada")
    }
}
