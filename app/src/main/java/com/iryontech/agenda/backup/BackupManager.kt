package com.iryontech.agenda.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.room.withTransaction
import com.iryontech.agenda.data.local.AppDatabase
import com.iryontech.agenda.data.local.dao.AppointmentDao
import com.iryontech.agenda.data.local.dao.BackupHistoryDao
import com.iryontech.agenda.data.local.dao.ClientDao
import com.iryontech.agenda.data.local.dao.HistoryDao
import com.iryontech.agenda.data.local.dao.ReminderDao
import com.iryontech.agenda.data.local.entity.BackupHistoryEntity
import com.iryontech.agenda.data.repository.SettingsRepository
import com.iryontech.agenda.domain.model.BackupHistoryEntry
import com.iryontech.agenda.data.local.toDomain
import com.iryontech.agenda.domain.service.ReminderSync
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

sealed class BackupOperationResult {
    data class Success(val message: String) : BackupOperationResult()
    data class Error(val message: String) : BackupOperationResult()
}

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val clientDao: ClientDao,
    private val appointmentDao: AppointmentDao,
    private val reminderDao: ReminderDao,
    private val historyDao: HistoryDao,
    private val backupHistoryDao: BackupHistoryDao,
    private val settingsRepository: SettingsRepository,
    private val cryptoManager: BackupCryptoManager,
    private val keystoreCryptoHelper: KeystoreCryptoHelper,
    private val reminderSync: ReminderSync
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun observeBackupHistory(): Flow<List<BackupHistoryEntry>> =
        backupHistoryDao.observeRecent().map { list -> list.map { it.toDomain() } }

    suspend fun saveAutoBackupPassword(password: String) {
        val encrypted = keystoreCryptoHelper.encryptSecret(password)
        settingsRepository.setEncryptedBackupSecret(encrypted)
    }

    suspend fun exportManual(targetUri: Uri, password: String): BackupOperationResult = withContext(Dispatchers.IO) {
        runCatching {
            val encrypted = buildEncryptedBackupBytes(password)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(encrypted)
                out.flush()
            } ?: error("Não foi possível abrir o arquivo selecionado para gravação.")

            val fileName = queryDisplayName(targetUri) ?: "backup_manual.iryonbak"
            backupHistoryDao.insert(
                BackupHistoryEntity(
                    fileName = fileName,
                    uriString = targetUri.toString(),
                    isAutomatic = false,
                    success = true,
                    message = "Backup manual concluído"
                )
            )
            BackupOperationResult.Success("Backup salvo com sucesso ($fileName).")
        }.getOrElse { e ->
            backupHistoryDao.insert(
                BackupHistoryEntity(
                    fileName = "backup_manual.iryonbak",
                    uriString = targetUri.toString(),
                    isAutomatic = false,
                    success = false,
                    message = e.message ?: "Erro desconhecido"
                )
            )
            BackupOperationResult.Error(e.message ?: "Falha ao exportar backup.")
        }
    }

    suspend fun exportAutomatic(): BackupOperationResult = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getSnapshot()
        val treeUriStr = settings.autoBackupTreeUri
            ?: return@withContext BackupOperationResult.Error("Pasta de backup automático não configurada.")
        val encryptedSecret = settingsRepository.getEncryptedBackupSecret()
            ?: return@withContext BackupOperationResult.Error("Senha do backup automático não configurada.")

        runCatching {
            val password = keystoreCryptoHelper.decryptSecret(encryptedSecret)
            val encryptedBytes = buildEncryptedBackupBytes(password)

            val treeUri = Uri.parse(treeUriStr)
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)

            val timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
                .format(LocalDateTime.now())
            val fileName = "iryontech_auto_$timestamp.iryonbak"

            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                "application/octet-stream",
                fileName
            ) ?: error("Não foi possível criar o arquivo de backup na pasta selecionada.")

            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                out.write(encryptedBytes)
                out.flush()
            } ?: error("Falha ao gravar o arquivo de backup automático.")

            pruneOldAutoBackups(treeUri, keepCount = 3)

            val now = System.currentTimeMillis()
            settingsRepository.setLastAutoBackupMillis(now)
            backupHistoryDao.insert(
                BackupHistoryEntity(
                    fileName = fileName,
                    uriString = createdUri.toString(),
                    isAutomatic = true,
                    success = true,
                    message = "Backup automático concluído",
                    createdAt = now
                )
            )
            BackupOperationResult.Success("Backup automático realizado ($fileName).")
        }.getOrElse { e ->
            backupHistoryDao.insert(
                BackupHistoryEntity(
                    fileName = "iryontech_auto.iryonbak",
                    uriString = treeUriStr,
                    isAutomatic = true,
                    success = false,
                    message = e.message ?: "Erro no backup automático"
                )
            )
            BackupOperationResult.Error(e.message ?: "Falha no backup automático.")
        }
    }

    suspend fun checkAndRunPendingAutoBackup() {
        val settings = settingsRepository.getSnapshot()
        if (!settings.autoBackupEnabled ||
            settings.autoBackupTreeUri == null ||
            !settings.hasBackupPasswordConfigured
        ) return

        val now = LocalDateTime.now()
        val todayScheduled = LocalDate.now()
            .atTime(settings.autoBackupHour, settings.autoBackupMinute)
        val lastMillis = settings.lastAutoBackupEpochMillis

        val shouldRun = if (lastMillis == null) {
            true
        } else {
            val lastDt = Instant.ofEpochMilli(lastMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime()
            val todayBackupDone = lastDt.toLocalDate() == LocalDate.now()
            !todayBackupDone && !now.isBefore(todayScheduled)
        }

        if (shouldRun) {
            exportAutomatic()
        }
    }

    suspend fun validateBackupFile(sourceUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext false
            cryptoManager.isValidBackupHeader(bytes)
        }.getOrDefault(false)
    }

    suspend fun restoreFromUri(sourceUri: Uri, password: String): BackupOperationResult = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: error("Não foi possível ler o arquivo selecionado.")

            if (!cryptoManager.isValidBackupHeader(rawBytes)) {
                error("Arquivo inválido: não corresponde a um backup da Agenda IryonTech.")
            }

            val decryptedBytes = runCatching {
                cryptoManager.decrypt(rawBytes, password)
            }.getOrElse {
                error("Senha incorreta ou arquivo corrompido.")
            }

            val payload = runCatching {
                json.decodeFromString<BackupPayload>(String(decryptedBytes, Charsets.UTF_8))
            }.getOrElse {
                error("Conteúdo do backup incompatível ou corrompido.")
            }

            if (payload.schemaVersion > 1) {
                error("Este backup foi criado por uma versão mais recente do aplicativo.")
            }

            // 4. Create internal safety copy of current data before replacing
            val safetyBytes = buildEncryptedBackupBytes(password)
            val safetyFile = File(context.filesDir, "safety_backup_pre_restore.iryonbak")
            safetyFile.writeBytes(safetyBytes)

            // 5. Replace database atomically
            db.withTransaction {
                historyDao.deleteAll()
                reminderDao.deleteAll()
                appointmentDao.deleteAll()
                clientDao.deleteAll()

                if (payload.clients.isNotEmpty()) clientDao.insertAll(payload.clients)
                if (payload.appointments.isNotEmpty()) appointmentDao.insertAll(payload.appointments)
                if (payload.reminders.isNotEmpty()) reminderDao.insertAll(payload.reminders)
                if (payload.history.isNotEmpty()) historyDao.insertAll(payload.history)
            }

            settingsRepository.restoreFromBackup(
                themeMode = payload.settings.themeMode,
                r24h = payload.settings.defaultReminder24h,
                r2h = payload.settings.defaultReminder2h,
                r30m = payload.settings.defaultReminder30m,
                r10m = payload.settings.defaultReminder10m,
                soundEnabled = payload.settings.notificationSoundEnabled,
                autoBackupHour = payload.settings.autoBackupHour,
                autoBackupMinute = payload.settings.autoBackupMinute
            )

            // 6. Rebuild pending notifications
            reminderSync.rescheduleAllPending()

            BackupOperationResult.Success(
                "Restauração concluída: ${payload.clients.size} clientes e ${payload.appointments.size} compromissos."
            )
        }.getOrElse { e ->
            BackupOperationResult.Error(e.message ?: "Falha ao restaurar backup.")
        }
    }

    private suspend fun buildEncryptedBackupBytes(password: String): ByteArray {
        val settings = settingsRepository.getSnapshot()
        val payload = BackupPayload(
            schemaVersion = 1,
            exportedAtMillis = System.currentTimeMillis(),
            settings = BackupSettingsPayload(
                themeMode = settings.themeMode,
                defaultReminder24h = settings.defaultReminder24h,
                defaultReminder2h = settings.defaultReminder2h,
                defaultReminder30m = settings.defaultReminder30m,
                defaultReminder10m = settings.defaultReminder10m,
                notificationSoundEnabled = settings.notificationSoundEnabled,
                autoBackupHour = settings.autoBackupHour,
                autoBackupMinute = settings.autoBackupMinute
            ),
            clients = clientDao.getAllSnapshot(),
            appointments = appointmentDao.getAllSnapshot(),
            reminders = reminderDao.getAllSnapshot(),
            history = historyDao.getAllSnapshot()
        )
        val jsonBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        return cryptoManager.encrypt(jsonBytes, password)
    }

    private fun pruneOldAutoBackups(treeUri: Uri, keepCount: Int) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val files = mutableListOf<Triple<String, String, Long>>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                val docId = cursor.getString(idIdx)
                val name = cursor.getString(nameIdx) ?: ""
                val mod = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                if (name.startsWith("iryontech_auto_") && name.endsWith(".iryonbak")) {
                    files.add(Triple(docId, name, mod))
                }
            }
        }
        val toDelete = files.sortedByDescending { it.third }.drop(keepCount)
        toDelete.forEach { (docId, _, _) ->
            runCatching {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                DocumentsContract.deleteDocument(context.contentResolver, docUri)
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }
}
