package com.fynks.tools.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fynks.tools.core.AppSettings
import com.fynks.tools.core.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Name of the SharedPreferences file the old settings lived in. */
private const val LEGACY_PREFS = "tools_prefs"

private val KEY_THEME = stringPreferencesKey("theme_mode")
private val KEY_FONT_SIZE = intPreferencesKey("font_size")

private const val DEFAULT_FONT_SIZE = 18

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tools_settings",
    // Copies theme and font size from the old SharedPreferences file the first
    // time DataStore opens. Only these two keys move; the recents list goes to
    // Room via LegacyMigration.
    produceMigrations = { context ->
        listOf(
            SharedPreferencesMigration(
                context = context,
                sharedPreferencesName = LEGACY_PREFS,
                keysToMigrate = setOf(KEY_THEME.name, KEY_FONT_SIZE.name)
            )
        )
    }
)

/**
 * App settings (theme, font size) in DataStore. Reads are a Flow, so the UI
 * follows changes without any synchronous disk access on the main thread.
 */
class SettingsStore(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    val settings: Flow<AppSettings> = store.data
        .catch { error ->
            // A corrupt or unreadable file falls back to defaults rather than crashing.
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs -> prefs.toAppSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toAppSettings())
            prefs[KEY_THEME] = next.themeMode.name
            prefs[KEY_FONT_SIZE] = next.fontSize
        }
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val theme = this[KEY_THEME]?.let { name ->
            runCatching { ThemeMode.valueOf(name) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        return AppSettings(
            themeMode = theme,
            fontSize = (this[KEY_FONT_SIZE] ?: DEFAULT_FONT_SIZE).coerceIn(15, 23)
        )
    }
}
