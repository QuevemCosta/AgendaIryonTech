package com.iryontech.agenda.presentation.appointment

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.model.ReminderOffset
import com.iryontech.agenda.domain.util.DateTimeUtils
import com.iryontech.agenda.presentation.clients.ClientFormDialog
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentFormScreen(
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    viewModel: AppointmentFormViewModel = hiltViewModel()
) {
    val state by viewModel.formState.collectAsStateWithLifecycle()
    val activeClients by viewModel.activeClients.collectAsStateWithLifecycle()
    val duplicates by viewModel.duplicateClients.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var clientDropdownExpanded by remember { mutableStateOf(false) }
    var showQuickClientDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val durationMinutes = remember(state.startTime, state.endTime) {
        val raw = java.time.Duration.between(state.startTime, state.endTime).toMinutes()
        if (raw >= 0) raw else raw + 24 * 60
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state.appointmentId > 0L) "Editar Compromisso" else "Novo Compromisso",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.errorMessage?.let { error ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Client selector + quick add
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExposedDropdownMenuBox(
                    expanded = clientDropdownExpanded,
                    onExpandedChange = { clientDropdownExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    val selectedName = activeClients.firstOrNull { it.id == state.selectedClientId }?.name
                        ?: "Selecione um cliente *"
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Cliente *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clientDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = clientDropdownExpanded,
                        onDismissRequest = { clientDropdownExpanded = false }
                    ) {
                        if (activeClients.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Nenhum cliente ativo. Use + ao lado.") },
                                onClick = { clientDropdownExpanded = false }
                            )
                        } else {
                            activeClients.forEach { client ->
                                DropdownMenuItem(
                                    text = { Text(client.name) },
                                    onClick = {
                                        viewModel.selectClient(client)
                                        clientDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = { showQuickClientDialog = true }) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "Cadastro rápido de cliente")
                }
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::updateTitle,
                label = { Text("Título *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.details,
                onValueChange = viewModel::updateDetails,
                label = { Text("Detalhamento") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Categoria *", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppointmentCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = state.category == cat,
                        onClick = { viewModel.updateCategory(cat) },
                        label = { Text(cat.label) }
                    )
                }
            }

            // Date and time
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Data: ${DateTimeUtils.formatDate(state.date)}")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showStartTimePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Início: ${DateTimeUtils.formatTime(state.startTime)}")
                }
                OutlinedButton(
                    onClick = { showEndTimePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Fim: ${DateTimeUtils.formatTime(state.endTime)}")
                }
            }
            Text(
                text = "Duração calculada: ${durationMinutes} min",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (state.appointmentId == 0L || state.status.isActiveInAgenda) {
                Text("Status inicial *", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(AppointmentStatus.SCHEDULED, AppointmentStatus.CONFIRMED).forEach { st ->
                        FilterChip(
                            selected = state.status == st,
                            onClick = { viewModel.updateStatus(st) },
                            label = { Text(st.label) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.finalValueText,
                onValueChange = viewModel::updateFinalValueText,
                label = { Text("Valor final (opcional, ex.: 150,00)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.address,
                    onValueChange = viewModel::updateAddress,
                    label = { Text("Endereço do compromisso") },
                    modifier = Modifier.weight(1f)
                )
                if (state.address.isNotBlank()) {
                    IconButton(onClick = {
                        val uri = Uri.parse("geo:0,0?q=${Uri.encode(state.address)}")
                        val mapIntent = Intent(Intent.ACTION_VIEW, uri)
                        runCatching { context.startActivity(mapIntent) }
                    }) {
                        Icon(Icons.Default.Map, contentDescription = "Abrir no mapa")
                    }
                }
            }

            Text("Lembretes", style = MaterialTheme.typography.labelLarge)
            Column {
                ReminderOffset.entries.forEach { offset ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = offset in state.selectedReminders,
                            onCheckedChange = { viewModel.toggleReminder(offset) }
                        )
                        Text(offset.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { viewModel.save(onSaved) },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isSaving) "Salvando..." else "Salvar Compromisso")
            }
        }
    }

    if (showQuickClientDialog) {
        ClientFormDialog(
            initialClient = null,
            duplicateClients = duplicates,
            onNameOrPhoneChanged = viewModel::checkClientDuplicates,
            onDismiss = { showQuickClientDialog = false },
            onSave = { client ->
                viewModel.quickSaveClient(client)
                showQuickClientDialog = false
            }
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        viewModel.updateDate(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") } }
        ) { DatePicker(state = pickerState) }
    }

    if (showStartTimePicker) {
        val tpState = rememberTimePickerState(
            initialHour = state.startTime.hour,
            initialMinute = state.startTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showStartTimePicker = false },
            title = { Text("Horário inicial") },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateStartTime(LocalTime.of(tpState.hour, tpState.minute))
                    showStartTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showStartTimePicker = false }) { Text("Cancelar") } }
        )
    }

    if (showEndTimePicker) {
        val tpState = rememberTimePickerState(
            initialHour = state.endTime.hour,
            initialMinute = state.endTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            title = { Text("Horário final") },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateEndTime(LocalTime.of(tpState.hour, tpState.minute))
                    showEndTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showEndTimePicker = false }) { Text("Cancelar") } }
        )
    }
}
