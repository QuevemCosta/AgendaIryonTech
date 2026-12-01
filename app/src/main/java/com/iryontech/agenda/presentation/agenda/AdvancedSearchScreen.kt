package com.iryontech.agenda.presentation.agenda

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material3.Button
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iryontech.agenda.domain.model.AppointmentCategory
import com.iryontech.agenda.domain.model.AppointmentStatus
import com.iryontech.agenda.domain.util.DateTimeUtils
import com.iryontech.agenda.presentation.components.AppointmentCard
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedSearchScreen(
    onBack: () -> Unit,
    onOpenAppointment: (Long) -> Unit,
    viewModel: AgendaViewModel = hiltViewModel()
) {
    val filter by viewModel.currentAdvancedFilter.collectAsStateWithLifecycle()
    val results by viewModel.advancedResults.collectAsStateWithLifecycle()
    val clients by viewModel.clients.collectAsStateWithLifecycle()

    var clientDropdownExpanded by remember { mutableStateOf(false) }
    var pickStartDate by remember { mutableStateOf(false) }
    var pickEndDate by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pesquisa Avançada", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::clearAdvancedFilter) {
                        Icon(Icons.Default.ClearAll, contentDescription = "Limpar filtros")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ExposedDropdownMenuBox(
                    expanded = clientDropdownExpanded,
                    onExpandedChange = { clientDropdownExpanded = it }
                ) {
                    val selectedClientName = clients.firstOrNull { it.id == filter.clientId }?.name ?: "Todos os clientes"
                    OutlinedTextField(
                        value = selectedClientName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Cliente") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = clientDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = clientDropdownExpanded,
                        onDismissRequest = { clientDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Todos os clientes") },
                            onClick = {
                                viewModel.updateAdvancedFilter { it.copy(clientId = null) }
                                clientDropdownExpanded = false
                            }
                        )
                        clients.forEach { client ->
                            DropdownMenuItem(
                                text = { Text(client.name) },
                                onClick = {
                                    viewModel.updateAdvancedFilter { it.copy(clientId = client.id) }
                                    clientDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = filter.titleQuery,
                    onValueChange = { q -> viewModel.updateAdvancedFilter { it.copy(titleQuery = q) } },
                    label = { Text("Título") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item {
                OutlinedTextField(
                    value = filter.detailsQuery,
                    onValueChange = { q -> viewModel.updateAdvancedFilter { it.copy(detailsQuery = q) } },
                    label = { Text("Detalhamento") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickStartDate = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(filter.startDate?.let { "De: ${DateTimeUtils.formatDate(it)}" } ?: "Data inicial")
                    }
                    OutlinedButton(
                        onClick = { pickEndDate = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(filter.endDate?.let { "Até: ${DateTimeUtils.formatDate(it)}" } ?: "Data final")
                    }
                }
            }

            item {
                Text("Categoria", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filter.category == null,
                        onClick = { viewModel.updateAdvancedFilter { it.copy(category = null) } },
                        label = { Text("Todas") }
                    )
                    AppointmentCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = filter.category == cat,
                            onClick = { viewModel.updateAdvancedFilter { it.copy(category = cat) } },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            item {
                Text("Status", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filter.status == null,
                        onClick = { viewModel.updateAdvancedFilter { it.copy(status = null) } },
                        label = { Text("Todos") }
                    )
                    AppointmentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = filter.status == st,
                            onClick = { viewModel.updateAdvancedFilter { it.copy(status = st) } },
                            label = { Text(st.label) }
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Resultados (${results.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(results, key = { it.id }) { appointment ->
                AppointmentCard(
                    appointment = appointment,
                    showDate = true,
                    onClick = { onOpenAppointment(appointment.id) }
                )
            }
        }
    }

    if (pickStartDate) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickStartDate = false },
            confirmButton = {
                Button(onClick = {
                    val d = state.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    viewModel.updateAdvancedFilter { it.copy(startDate = d) }
                    pickStartDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickStartDate = false }) { Text("Cancelar") } }
        ) { DatePicker(state = state) }
    }

    if (pickEndDate) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickEndDate = false },
            confirmButton = {
                Button(onClick = {
                    val d = state.selectedDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    viewModel.updateAdvancedFilter { it.copy(endDate = d) }
                    pickEndDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickEndDate = false }) { Text("Cancelar") } }
        ) { DatePicker(state = state) }
    }
}
