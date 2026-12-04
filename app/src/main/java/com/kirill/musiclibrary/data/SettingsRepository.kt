package com.kirill.musiclibrary.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val lastCheckedAt: Long = 0L,
)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Persists the two user preferences and the last catalogue refresh metadata. */
class SettingsRepository(private val context: Context) : RefreshStore {

    private val themeKey = intPreferencesKey("theme_mode")
    private val dynamicKey = booleanPreferencesKey("dynamic_color")
    private val lastCheckedKey = longPreferencesKey("last_checked_at")
    private val lastSourceHashKey = stringPreferencesKey("last_source_hash")
    private val lastGeneratedAtKey = stringPreferencesKey("last_generated_at")

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = ThemeMode.entries.getOrElse(prefs[themeKey] ?: ThemeMode.SYSTEM.ordinal) {
                ThemeMode.SYSTEM
            },
            dynamicColor = prefs[dynamicKey] ?: true,
            lastCheckedAt = prefs[lastCheckedKey] ?: 0L,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[themeKey] = mode.ordinal }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[dynamicKey] = enabled }
    }

    override suspend fun lastCheckedAt(): Long =
        context.settingsDataStore.data.map { it[lastCheckedKey] ?: 0L }.first()

    override suspend fun recordRefresh(checkedAtMs: Long, sourceHash: String, generatedAt: String) {
        context.settingsDataStore.edit {
            it[lastCheckedKey] = checkedAtMs
            it[lastSourceHashKey] = sourceHash
            it[lastGeneratedAtKey] = generatedAt
        }
    }
}
