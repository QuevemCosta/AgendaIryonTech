package com.iryontech.agenda.presentation.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iryontech.agenda.backup.AutoBackupScheduler
import com.iryontech.agenda.backup.BackupManager
import com.iryontech.agenda.backup.BackupOperationResult
import com.iryontech.agenda.data.repository.SettingsRepository
import com.iryontech.agenda.domain.model.AppSettings
import com.iryontech.agenda.domain.model.BackupHistoryEntry
import com.iryontech.agenda.domain.model.ThemeMode
import com.iryontech.agenda.platform.notification.AlarmScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val backupManager: BackupManager,
    private val autoBackupScheduler: AutoBackupScheduler,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val backupHistory: StateFlow<List<BackupHistoryEntry>> = backupManager.observeBackupHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun canScheduleExactAlarms(): Boolean = alarmScheduler.canScheduleExactAlarms()

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun updateReminderDefaults(
        r24h: Boolean,
        r2h: Boolean,
        r30m: Boolean,
        r10m: Boolean,
        soundEnabled: Boolean
    ) {
        viewModelScope.launch {
            settingsRepository.updateReminderDefaults(r24h, r2h, r30m, r10m, soundEnabled)
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            if (enabled && (!current.hasBackupPasswordConfigured || current.autoBackupTreeUri == null)) {
                _statusMessage.value = "Configure a pasta e a senha do backup antes de ativar o backup automático."
                return@launch
            }
            settingsRepository.updateAutoBackupConfig(enabled, current.autoBackupHour, current.autoBackupMinute)
            if (enabled) {
                autoBackupScheduler.scheduleDaily(current.autoBackupHour, current.autoBackupMinute)
            } else {
                autoBackupScheduler.cancel()
            }
        }
    }

    fun setAutoBackupTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val current = settings.value
            settingsRepository.updateAutoBackupConfig(current.autoBackupEnabled, hour, minute)
            if (current.autoBackupEnabled) {
                autoBackupScheduler.scheduleDaily(hour, minute)
            }
        }
    }

    fun setAutoBackupFolder(uri: Uri) {
        viewModelScope.launch {
            settingsRepository.setAutoBackupTreeUri(uri.toString())
            _statusMessage.value = "Pasta de backup automático selecionada."
        }
    }

    fun saveAutoBackupPassword(password: String) {
        viewModelScope.launch {
            if (password.length < 4) {
                _statusMessage.value = "Use uma senha com pelo menos 4 caracteres."
                return@launch
            }
            backupManager.saveAutoBackupPassword(password)
            _statusMessage.value = "Senha de backup configurada com segurança."
        }
    }

    fun runManualBackup(uri: Uri, password: String) {
        viewModelScope.launch {
            when (val res = backupManager.exportManual(uri, password)) {
                is BackupOperationResult.Success -> _statusMessage.value = res.message
                is BackupOperationResult.Error -> _statusMessage.value = res.message
            }
        }
    }

    fun runAutoBackupNow() {
        viewModelScope.launch {
            when (val res = backupManager.exportAutomatic()) {
                is BackupOperationResult.Success -> _statusMessage.value = res.message
                is BackupOperationResult.Error -> _statusMessage.value = res.message
            }
        }
    }

    fun validateAndRestore(uri: Uri, password: String) {
        viewModelScope.launch {
            if (!backupManager.validateBackupFile(uri)) {
                _statusMessage.value = "Arquivo inválido: não é um backup da Agenda IryonTech."
                return@launch
            }
            when (val res = backupManager.restoreFromUri(uri, password)) {
                is BackupOperationResult.Success -> _statusMessage.value = res.message
                is BackupOperationResult.Error -> _statusMessage.value = res.message
            }
        }
    }
}
