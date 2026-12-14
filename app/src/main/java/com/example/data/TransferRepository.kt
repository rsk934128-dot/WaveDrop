package com.example.data

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wavedrop_prefs")

class TransferRepository(
    private val context: Context,
    private val dao: TransferHistoryDao
) {
    private object Keys {
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val LANGUAGE = stringPreferencesKey("app_language")
    }

    val history: Flow<List<TransferHistoryEntity>> = dao.observeAll()

    val deviceName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.DEVICE_NAME]?.takeIf { it.isNotBlank() }
            ?: Build.MODEL.ifBlank { "Android Phone" }
    }

    val language: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        when (prefs[Keys.LANGUAGE]) {
            AppLanguage.ENGLISH.code -> AppLanguage.ENGLISH
            else -> AppLanguage.BENGALI
        }
    }

    suspend fun setDeviceName(name: String) {
        val trimmed = name.trim().take(24)
        if (trimmed.isNotEmpty()) {
            context.dataStore.edit { prefs ->
                prefs[Keys.DEVICE_NAME] = trimmed
            }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun recordTransfer(entry: TransferHistoryEntity) {
        dao.insert(entry)
    }

    suspend fun recordTransfers(entries: List<TransferHistoryEntity>) {
        if (entries.isNotEmpty()) {
            dao.insertAll(entries)
        }
    }

    suspend fun deleteHistoryItem(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }
}
