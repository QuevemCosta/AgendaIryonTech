package com.iryontech.agenda.domain.util

import com.iryontech.agenda.domain.model.PeriodFilter
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

object DateTimeUtils {
    private val ptBr = Locale("pt", "BR")
    val zoneId: ZoneId get() = ZoneId.systemDefault()

    private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBr)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM", ptBr)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", ptBr)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", ptBr)
    private val dayOfWeekShortFormatter = DateTimeFormatter.ofPattern("EEE", ptBr)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBr)

    fun toLocalDateTime(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDateTime()

    fun toLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()

    fun toLocalTime(millis: Long): LocalTime =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalTime()

    fun toEpochMillis(date: LocalDate, time: LocalTime): Long =
        LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()

    fun startOfDayMillis(date: LocalDate): Long =
        date.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun endOfDayExclusiveMillis(date: LocalDate): Long =
        date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun formatDate(millis: Long): String = toLocalDate(millis).format(dateFormatter)
    fun formatDate(date: LocalDate): String = date.format(dateFormatter)
    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)
    fun formatTime(millis: Long): String = toLocalTime(millis).format(timeFormatter)
    fun formatTime(time: LocalTime): String = time.format(timeFormatter)
    fun formatDateTime(millis: Long): String = toLocalDateTime(millis).format(dateTimeFormatter)
    fun formatDayOfWeekShort(date: LocalDate): String = date.format(dayOfWeekShortFormatter)
    fun formatMonthYear(month: YearMonth): String =
        month.atDay(1).format(monthYearFormatter).replaceFirstChar { it.uppercase(ptBr) }

    fun weekRange(anchor: LocalDate): Pair<LocalDate, LocalDate> {
        val start = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val end = start.plusDays(6)
        return start to end
    }

    fun periodRangeMillis(
        filter: PeriodFilter,
        customStart: LocalDate? = null,
        customEnd: LocalDate? = null,
        today: LocalDate = LocalDate.now()
    ): Pair<Long, Long> {
        return when (filter) {
            PeriodFilter.TODAY ->
                startOfDayMillis(today) to endOfDayExclusiveMillis(today)
            PeriodFilter.LAST_7_DAYS ->
                startOfDayMillis(today.minusDays(6)) to endOfDayExclusiveMillis(today)
            PeriodFilter.CURRENT_MONTH -> {
                val ym = YearMonth.from(today)
                startOfDayMillis(ym.atDay(1)) to endOfDayExclusiveMillis(ym.atEndOfMonth())
            }
            PeriodFilter.PREVIOUS_MONTH -> {
                val ym = YearMonth.from(today).minusMonths(1)
                startOfDayMillis(ym.atDay(1)) to endOfDayExclusiveMillis(ym.atEndOfMonth())
            }
            PeriodFilter.CUSTOM -> {
                val s = customStart ?: today
                val e = (customEnd ?: s).let { if (it.isBefore(s)) s else it }
                startOfDayMillis(s) to endOfDayExclusiveMillis(e)
            }
        }
    }
}

object CurrencyUtils {
    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))

    fun formatCents(cents: Long): String = currencyFormat.format(cents / 100.0)

    fun parseToCents(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val normalized = trimmed
            .replace("R$", "")
            .replace(" ", "")
            .let { str ->
                if (str.contains(",")) {
                    str.replace(".", "").replace(",", ".")
                } else {
                    str
                }
            }
        val value = normalized.toBigDecimalOrNull() ?: return null
        return value.movePointRight(2).toLong()
    }

    fun centsToEditableString(cents: Long?): String {
        if (cents == null) return ""
        val reais = cents / 100
        val centavos = kotlin.math.abs(cents % 100)
        return "$reais,${centavos.toString().padStart(2, '0')}"
    }
}
