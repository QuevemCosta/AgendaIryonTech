package com.iryontech.agenda.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.iryontech.agenda.domain.model.AppSettings
import com.iryontech.agenda.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "iryon_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REMINDER_24H = booleanPreferencesKey("reminder_24h")
        val REMINDER_2H = booleanPreferencesKey("reminder_2h")
        val REMINDER_30M = booleanPreferencesKey("reminder_30m")
        val REMINDER_10M = booleanPreferencesKey("reminder_10m")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_HOUR = intPreferencesKey("auto_backup_hour")
        val AUTO_BACKUP_MINUTE = intPreferencesKey("auto_backup_minute")
        val AUTO_BACKUP_TREE_URI = stringPreferencesKey("auto_backup_tree_uri")
        val HAS_BACKUP_PASSWORD = booleanPreferencesKey("has_backup_password")
        val LAST_AUTO_BACKUP_MILLIS = longPreferencesKey("last_auto_backup_millis")
        val ENCRYPTED_BACKUP_SECRET = stringPreferencesKey("encrypted_backup_secret")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            defaultReminder24h = prefs[Keys.REMINDER_24H] ?: false,
            defaultReminder2h = prefs[Keys.REMINDER_2H] ?: true,
            defaultReminder30m = prefs[Keys.REMINDER_30M] ?: true,
            defaultReminder10m = prefs[Keys.REMINDER_10M] ?: true,
            notificationSoundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            autoBackupHour = prefs[Keys.AUTO_BACKUP_HOUR] ?: 22,
            autoBackupMinute = prefs[Keys.AUTO_BACKUP_MINUTE] ?: 0,
            autoBackupTreeUri = prefs[Keys.AUTO_BACKUP_TREE_URI],
            hasBackupPasswordConfigured = prefs[Keys.HAS_BACKUP_PASSWORD] ?: false,
            lastAutoBackupEpochMillis = prefs[Keys.LAST_AUTO_BACKUP_MILLIS]
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateReminderDefaults(
        r24h: Boolean,
        r2h: Boolean,
        r30m: Boolean,
        r10m: Boolean,
        soundEnabled: Boolean
    ) {
        context.dataStore.edit {
            it[Keys.REMINDER_24H] = r24h
            it[Keys.REMINDER_2H] = r2h
            it[Keys.REMINDER_30M] = r30m
            it[Keys.REMINDER_10M] = r10m
            it[Keys.SOUND_ENABLED] = soundEnabled
        }
    }

    suspend fun updateAutoBackupConfig(
        enabled: Boolean,
        hour: Int,
        minute: Int
    ) {
        context.dataStore.edit {
            it[Keys.AUTO_BACKUP_ENABLED] = enabled
            it[Keys.AUTO_BACKUP_HOUR] = hour
            it[Keys.AUTO_BACKUP_MINUTE] = minute
        }
    }

    suspend fun setAutoBackupTreeUri(uri: String?) {
        context.dataStore.edit {
            if (uri == null) it.remove(Keys.AUTO_BACKUP_TREE_URI)
            else it[Keys.AUTO_BACKUP_TREE_URI] = uri
        }
    }

    suspend fun setEncryptedBackupSecret(encryptedBase64: String?) {
        context.dataStore.edit {
            if (encryptedBase64 == null) {
                it.remove(Keys.ENCRYPTED_BACKUP_SECRET)
                it[Keys.HAS_BACKUP_PASSWORD] = false
            } else {
                it[Keys.ENCRYPTED_BACKUP_SECRET] = encryptedBase64
                it[Keys.HAS_BACKUP_PASSWORD] = true
            }
        }
    }

    suspend fun getEncryptedBackupSecret(): String? =
        context.dataStore.data.first()[Keys.ENCRYPTED_BACKUP_SECRET]

    suspend fun setLastAutoBackupMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_AUTO_BACKUP_MILLIS] = millis }
    }

    suspend fun restoreFromBackup(
        themeMode: ThemeMode,
        r24h: Boolean,
        r2h: Boolean,
        r30m: Boolean,
        r10m: Boolean,
        soundEnabled: Boolean,
        autoBackupHour: Int,
        autoBackupMinute: Int
    ) {
        context.dataStore.edit {
            it[Keys.THEME_MODE] = themeMode.name
            it[Keys.REMINDER_24H] = r24h
            it[Keys.REMINDER_2H] = r2h
            it[Keys.REMINDER_30M] = r30m
            it[Keys.REMINDER_10M] = r10m
            it[Keys.SOUND_ENABLED] = soundEnabled
            it[Keys.AUTO_BACKUP_HOUR] = autoBackupHour
            it[Keys.AUTO_BACKUP_MINUTE] = autoBackupMinute
        }
    }
}
