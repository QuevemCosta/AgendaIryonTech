package com.iryontech.agenda.domain.model

import androidx.compose.ui.graphics.Color
import com.iryontech.agenda.presentation.theme.CategoryDeliveryGreen
import com.iryontech.agenda.presentation.theme.CategoryOtherGray
import com.iryontech.agenda.presentation.theme.CategoryPickupPurple
import com.iryontech.agenda.presentation.theme.CategoryRemoteBlue
import com.iryontech.agenda.presentation.theme.CategoryVisitOrange
import com.iryontech.agenda.presentation.theme.StatusCancelledColor
import com.iryontech.agenda.presentation.theme.StatusCompletedColor
import com.iryontech.agenda.presentation.theme.StatusConfirmedColor
import com.iryontech.agenda.presentation.theme.StatusNotDoneColor
import com.iryontech.agenda.presentation.theme.StatusRescheduledColor
import com.iryontech.agenda.presentation.theme.StatusScheduledColor
import kotlinx.serialization.Serializable

@Serializable
enum class AppointmentCategory(val label: String, val color: Color) {
    REMOTE_SUPPORT("Atendimento remoto", CategoryRemoteBlue),
    EQUIPMENT_DELIVERY("Entrega de equipamento", CategoryDeliveryGreen),
    EQUIPMENT_PICKUP("Retirada de equipamento", CategoryPickupPurple),
    TECHNICAL_VISIT("Visita técnica", CategoryVisitOrange),
    OTHER("Outros compromissos", CategoryOtherGray)
}

@Serializable
enum class AppointmentStatus(val label: String, val color: Color) {
    SCHEDULED("Agendado", StatusScheduledColor),
    CONFIRMED("Confirmado", StatusConfirmedColor),
    COMPLETED("Concluído", StatusCompletedColor),
    CANCELLED("Cancelado", StatusCancelledColor),
    NOT_DONE("Não realizado", StatusNotDoneColor),
    RESCHEDULED("Reagendado", StatusRescheduledColor);

    val blocksTimeSlot: Boolean
        get() = this == SCHEDULED || this == CONFIRMED || this == COMPLETED

    val isActiveInAgenda: Boolean
        get() = this == SCHEDULED || this == CONFIRMED

    val isHistorical: Boolean
        get() = this == COMPLETED || this == CANCELLED || this == NOT_DONE || this == RESCHEDULED
}

@Serializable
enum class ThemeMode(val label: String) {
    LIGHT("Claro"),
    DARK("Escuro"),
    SYSTEM("Automático (sistema)")
}

enum class PeriodFilter(val label: String) {
    TODAY("Hoje"),
    LAST_7_DAYS("Últimos 7 dias"),
    CURRENT_MONTH("Mês atual"),
    PREVIOUS_MONTH("Mês anterior"),
    CUSTOM("Personalizado")
}

enum class AgendaViewMode(val label: String) {
    DAY("Dia"),
    WEEK("Semana"),
    MONTH("Mês")
}

@Serializable
enum class ReminderOffset(val minutes: Int, val label: String) {
    H24(24 * 60, "24 horas antes"),
    H2(2 * 60, "2 horas antes"),
    M30(30, "30 minutos antes"),
    M10(10, "10 minutos antes")
}
