package com.asfine.mythought.core

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "app_settings")

class AppSettingsStore(
    private val context: Context
) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val FINGERPRINT = booleanPreferencesKey("fingerprint_enabled")
    }

    val darkModeEnabled: Flow<Boolean> = context.settingsDataStore.data
        .map { prefs: Preferences -> prefs[Keys.DARK_MODE] ?: false }

    val fingerprintEnabled: Flow<Boolean> = context.settingsDataStore.data
        .map { prefs: Preferences -> prefs[Keys.FINGERPRINT] ?: false }

    val promptsEnabled: Flow<Boolean> = context.settingsDataStore.data
        .map { it[booleanPreferencesKey("opening_prompts")] ?: true }
    suspend fun setPromptsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[booleanPreferencesKey("opening_prompts")] = enabled }
    }

    fun journalHydrated(owner: String): Flow<Boolean> = context.settingsDataStore.data
        .map { it[booleanPreferencesKey("journal_hydrated_$owner")] ?: false }
    suspend fun markJournalHydrated(owner: String) {
        context.settingsDataStore.edit { it[booleanPreferencesKey("journal_hydrated_$owner")] = true }
    }

    suspend fun setDarkModeEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun setFingerprintEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.FINGERPRINT] = enabled
        }
    }
}
