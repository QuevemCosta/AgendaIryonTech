package com.iryontech.agenda.presentation.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iryontech.agenda.domain.model.ThemeMode
import com.iryontech.agenda.domain.util.DateTimeUtils
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val backupHistory by viewModel.backupHistory.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingManualExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showAutoBackupPasswordDialog by remember { mutableStateOf(false) }
    var showAutoBackupTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingManualExportUri = uri
        }
    }

    val openRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    val openFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            viewModel.setAutoBackupFolder(uri)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Configurações", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Aparência
            Text("Aparência", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            HorizontalDivider()

            // Notificações
            Text("Notificações padrão", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SettingSwitchRow("24 horas antes", settings.defaultReminder24h) {
                viewModel.updateReminderDefaults(it, settings.defaultReminder2h, settings.defaultReminder30m, settings.defaultReminder10m, settings.notificationSoundEnabled)
            }
            SettingSwitchRow("2 horas antes", settings.defaultReminder2h) {
                viewModel.updateReminderDefaults(settings.defaultReminder24h, it, settings.defaultReminder30m, settings.defaultReminder10m, settings.notificationSoundEnabled)
            }
            SettingSwitchRow("30 minutos antes", settings.defaultReminder30m) {
                viewModel.updateReminderDefaults(settings.defaultReminder24h, settings.defaultReminder2h, it, settings.defaultReminder10m, settings.notificationSoundEnabled)
            }
            SettingSwitchRow("10 minutos antes", settings.defaultReminder10m) {
                viewModel.updateReminderDefaults(settings.defaultReminder24h, settings.defaultReminder2h, settings.defaultReminder30m, it, settings.notificationSoundEnabled)
            }
            SettingSwitchRow("Som nas notificações", settings.notificationSoundEnabled) {
                viewModel.updateReminderDefaults(settings.defaultReminder24h, settings.defaultReminder2h, settings.defaultReminder30m, settings.defaultReminder10m, it)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !viewModel.canScheduleExactAlarms()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Alarmes exatos desativados",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Ative a permissão de alarmes exatos para garantir notificações no horário exato.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(onClick = {
                            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(intent) }
                        }) {
                            Text("Abrir configurações de alarme")
                        }
                    }
                }
            }

            HorizontalDivider()

            // Backup e restauração
            Text("Backup e Restauração", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(LocalDateTime.now())
                        createBackupLauncher.launch("iryontech_backup_$stamp.iryonbak")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Exportar Manual")
                }
                OutlinedButton(
                    onClick = { openRestoreLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Restaurar")
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Backup automático diário", fontWeight = FontWeight.SemiBold)
                    SettingSwitchRow("Ativar backup automático (mantém 3 cópias)", settings.autoBackupEnabled) {
                        viewModel.setAutoBackupEnabled(it)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAutoBackupTimePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            val hh = settings.autoBackupHour.toString().padStart(2, '0')
                            val mm = settings.autoBackupMinute.toString().padStart(2, '0')
                            Text("Horário: $hh:$mm")
                        }
                        OutlinedButton(
                            onClick = { showAutoBackupPasswordDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (settings.hasBackupPasswordConfigured) "Alterar senha" else "Definir senha")
                        }
                    }
                    OutlinedButton(
                        onClick = { openFolderLauncher.launch(null) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (settings.autoBackupTreeUri != null) "Pasta configurada (alterar)"
                            else "Escolher pasta de destino"
                        )
                    }
                    if (settings.hasBackupPasswordConfigured && settings.autoBackupTreeUri != null) {
                        TextButton(onClick = viewModel::runAutoBackupNow) {
                            Text("Executar backup automático agora")
                        }
                    }
                    settings.lastAutoBackupEpochMillis?.let { last ->
                        Text(
                            text = "Último backup automático: ${DateTimeUtils.formatDateTime(last)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (backupHistory.isNotEmpty()) {
                Text("Registro recente de backups", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                backupHistory.take(5).forEach { entry ->
                    Column {
                        Text(
                            text = "${if (entry.isAutomatic) "[Auto]" else "[Manual]"} ${entry.fileName} • ${if (entry.success) "OK" else "Erro"}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${DateTimeUtils.formatDateTime(entry.createdAt)} — ${entry.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    pendingManualExportUri?.let { uri ->
        PasswordPromptDialog(
            title = "Senha para Criptografar Backup",
            subtitle = "Guarde esta senha: ela será exigida para restaurar o backup.",
            confirmLabel = "Exportar",
            onDismiss = { pendingManualExportUri = null },
            onConfirm = { pwd ->
                viewModel.runManualBackup(uri, pwd)
                pendingManualExportUri = null
            }
        )
    }

    pendingRestoreUri?.let { uri ->
        PasswordPromptDialog(
            title = "Restaurar Backup",
            subtitle = "Os dados atuais serão substituídos após validação e cópia de segurança interna.",
            confirmLabel = "Restaurar",
            onDismiss = { pendingRestoreUri = null },
            onConfirm = { pwd ->
                viewModel.validateAndRestore(uri, pwd)
                pendingRestoreUri = null
            }
        )
    }

    if (showAutoBackupPasswordDialog) {
        PasswordPromptDialog(
            title = "Senha do Backup Automático",
            subtitle = "Protegida localmente via Android Keystore para uso no agendamento diário.",
            confirmLabel = "Salvar Senha",
            onDismiss = { showAutoBackupPasswordDialog = false },
            onConfirm = { pwd ->
                viewModel.saveAutoBackupPassword(pwd)
                showAutoBackupPasswordDialog = false
            }
        )
    }

    if (showAutoBackupTimePicker) {
        val tp = rememberTimePickerState(
            initialHour = settings.autoBackupHour,
            initialMinute = settings.autoBackupMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showAutoBackupTimePicker = false },
            title = { Text("Horário do Backup Automático") },
            text = { TimePicker(state = tp) },
            confirmButton = {
                Button(onClick = {
                    viewModel.setAutoBackupTime(tp.hour, tp.minute)
                    showAutoBackupTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showAutoBackupTimePicker = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PasswordPromptDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        error = null
                    },
                    label = { Text("Senha") },
                    visualTransformation = PasswordVisualTransformation(),
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                if (password.length < 4) {
                    error = "Informe uma senha com pelo menos 4 caracteres."
                } else {
                    onConfirm(password)
                }
            }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
