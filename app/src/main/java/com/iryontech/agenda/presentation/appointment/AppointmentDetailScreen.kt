package com.iryontech.agenda.presentation.appointment

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.util.CurrencyUtils
import com.iryontech.agenda.domain.util.DateTimeUtils
import com.iryontech.agenda.presentation.components.CategoryBadge
import com.iryontech.agenda.presentation.components.StatusBadge
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppointmentDetailScreen(
    initialAction: String? = null,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenAppointment: (Long) -> Unit,
    viewModel: AppointmentDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showCompletionDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showRescheduleDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialAction, state.appointment?.id) {
        if (state.appointment != null) {
            when (initialAction) {
                "complete" -> showCompletionDialog = true
                "reschedule" -> showRescheduleDialog = true
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalhes do Compromisso", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    state.appointment?.let { appt ->
                        if (appt.status.isActiveInAgenda) {
                            IconButton(onClick = { onEdit(appt.id) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Editar")
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        val appt = state.appointment
        if (appt == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Compromisso não encontrado.")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.actionError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(category = appt.category)
                StatusBadge(status = appt.status, isOverdue = appt.isOverdue())
            }

            Text(
                text = appt.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DetailRow("Cliente", appt.clientName)
                    if (appt.clientPhone.isNotBlank()) {
                        DetailRow("Telefone", appt.clientPhone)
                    }
                    DetailRow("Data", DateTimeUtils.formatDate(appt.startTimeMillis))
                    DetailRow(
                        "Horário",
                        "${DateTimeUtils.formatTime(appt.startTimeMillis)} - ${DateTimeUtils.formatTime(appt.endTimeMillis)} (${appt.durationMinutes} min)"
                    )
                    DetailRow(
                        "Valor final",
                        appt.finalValueCents?.let { CurrencyUtils.formatCents(it) } ?: "Não informado"
                    )
                    if (appt.details.isNotBlank()) {
                        DetailRow("Detalhamento", appt.details)
                    }
                    if (appt.addressSnapshot.isNotBlank()) {
                        DetailRow("Endereço", appt.addressSnapshot)
                        OutlinedButton(
                            onClick = {
                                val uri = Uri.parse("geo:0,0?q=${Uri.encode(appt.addressSnapshot)}")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            }
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null)
                            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                            Text("Abrir no Mapa")
                        }
                    }
                }
            }

            appt.originalAppointmentId?.let { origId ->
                OutlinedButton(
                    onClick = { onOpenAppointment(origId) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ver compromisso original (#$origId)")
                }
            }

            if (appt.status == AppointmentStatus.COMPLETED) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Dados da Conclusão", fontWeight = FontWeight.Bold)
                        appt.completedAtMillis?.let {
                            DetailRow("Concluído em", DateTimeUtils.formatDateTime(it))
                        }
                        DetailRow(
                            "Valor final",
                            appt.finalValueCents?.let { CurrencyUtils.formatCents(it) } ?: "Não informado"
                        )
                        if (!appt.completionNotes.isNullOrBlank()) {
                            DetailRow("Observações", appt.completionNotes)
                        }
                        TextButton(onClick = { showCompletionDialog = true }) {
                            Text("Editar informações da conclusão")
                        }
                    }
                }
            }

            if ((appt.status == AppointmentStatus.CANCELLED || appt.status == AppointmentStatus.NOT_DONE) &&
                !appt.cancellationReason.isNullOrBlank()
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        DetailRow("Motivo", appt.cancellationReason)
                    }
                }
            }

            if (appt.status.isActiveInAgenda) {
                Text("Ações", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (appt.status == AppointmentStatus.SCHEDULED) {
                        Button(onClick = viewModel::confirm) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.padding(horizontal = 3.dp))
                            Text("Confirmar")
                        }
                    }
                    Button(onClick = { showCompletionDialog = true }) {
                        Icon(Icons.Default.DoneAll, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text("Concluir")
                    }
                    OutlinedButton(onClick = { showRescheduleDialog = true }) {
                        Icon(Icons.Default.EventRepeat, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text("Reagendar")
                    }
                    OutlinedButton(onClick = { viewModel.markNotDone(onDone = {}) }) {
                        Text("Não realizado")
                    }
                    OutlinedButton(
                        onClick = { showCancelDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null)
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text("Cancelar")
                    }
                }
            }

            HorizontalDivider()
            Text(
                text = "Histórico de Alterações",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            state.history.forEach { entry ->
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(
                        text = entry.description,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = DateTimeUtils.formatDateTime(entry.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (showCompletionDialog) {
            CompletionDialog(
                initialValueText = CurrencyUtils.centsToEditableString(appt.finalValueCents),
                initialNotes = appt.completionNotes ?: "",
                onDismiss = { showCompletionDialog = false },
                onConfirm = { value, notes ->
                    viewModel.complete(value, notes) {
                        showCompletionDialog = false
                    }
                }
            )
        }

        if (showCancelDialog) {
            CancelAppointmentDialog(
                onDismiss = { showCancelDialog = false },
                onConfirm = { reason ->
                    viewModel.cancel(reason) {
                        showCancelDialog = false
                    }
                }
            )
        }

        if (showRescheduleDialog) {
            RescheduleDialog(
                initialDate = DateTimeUtils.toLocalDate(appt.startTimeMillis),
                initialStart = DateTimeUtils.toLocalTime(appt.startTimeMillis),
                initialEnd = DateTimeUtils.toLocalTime(appt.endTimeMillis),
                onDismiss = {
                    viewModel.clearError()
                    showRescheduleDialog = false
                },
                onConfirm = { newDate, newStart, newEnd ->
                    viewModel.reschedule(newDate, newStart, newEnd) { newId ->
                        showRescheduleDialog = false
                        onOpenAppointment(newId)
                    }
                }
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun CompletionDialog(
    initialValueText: String,
    initialNotes: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var valueText by remember { mutableStateOf(initialValueText) }
    var notes by remember { mutableStateOf(initialNotes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Concluir Atendimento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Deixe o valor em branco caso não queira informar (diferente de R$ 0,00).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text("Valor final (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações da conclusão") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(valueText, notes) }) {
                Text("Salvar Conclusão")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Voltar") }
        }
    )
}

@Composable
private fun CancelAppointmentDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cancelar Compromisso") },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text("Motivo do cancelamento (opcional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(reason) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Confirmar Cancelamento")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Voltar") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RescheduleDialog(
    initialDate: LocalDate,
    initialStart: LocalTime,
    initialEnd: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalTime, LocalTime) -> Unit
) {
    var date by remember { mutableStateOf(initialDate) }
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialEnd) }
    var pickDate by remember { mutableStateOf(false) }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reagendar Compromisso") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "O compromisso atual será marcado como Reagendado e um novo será criado vinculado a ele.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Nova data: ${DateTimeUtils.formatDate(date)}")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.weight(1f)) {
                        Text("Início: ${DateTimeUtils.formatTime(start)}")
                    }
                    OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.weight(1f)) {
                        Text("Fim: ${DateTimeUtils.formatTime(end)}")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(date, start, end) }) {
                Text("Reagendar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                Button(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancelar") } }
        ) { DatePicker(state = state) }
    }

    if (pickStart) {
        val tp = rememberTimePickerState(start.hour, start.minute, true)
        AlertDialog(
            onDismissRequest = { pickStart = false },
            text = { TimePicker(state = tp) },
            confirmButton = {
                Button(onClick = {
                    val newStart = LocalTime.of(tp.hour, tp.minute)
                    val dur = java.time.Duration.between(start, end).toMinutes().coerceAtLeast(30)
                    start = newStart
                    end = newStart.plusMinutes(dur)
                    pickStart = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickStart = false }) { Text("Cancelar") } }
        )
    }

    if (pickEnd) {
        val tp = rememberTimePickerState(end.hour, end.minute, true)
        AlertDialog(
            onDismissRequest = { pickEnd = false },
            text = { TimePicker(state = tp) },
            confirmButton = {
                Button(onClick = {
                    end = LocalTime.of(tp.hour, tp.minute)
                    pickEnd = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickEnd = false }) { Text("Cancelar") } }
        )
    }
}
