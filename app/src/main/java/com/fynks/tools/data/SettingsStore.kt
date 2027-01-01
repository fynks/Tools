package com.fynks.tools.data

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.toMutablePreferences
import androidx.datastore.preferences.core.toPreferences
import androidx.datastore.preferences.preferencesDataStore
import com.fynks.tools.core.AppSettings
import com.fynks.tools.core.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore by preferencesDataStore(
    name = "tools_settings",
    produceMigrations = { context -> listOf(LegacySettingsMigration(context)) }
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

    private companion object {
        const val DEFAULT_FONT_SIZE = 18
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_FONT_SIZE = intPreferencesKey("font_size")
    }
}

/**
 * Copies theme and font size from the old SharedPreferences file the first
 * time DataStore opens. Only those two keys are read; the recents list is
 * migrated into Room by [LegacyMigration] instead.
 */
private class LegacySettingsMigration(private val context: Context) : DataMigration<Preferences> {

    private val legacy by lazy {
        context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
    }

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        !currentData.contains(KEY_THEME) &&
            !currentData.contains(KEY_FONT_SIZE) &&
            (legacy.contains(LEGACY_KEY_THEME) || legacy.contains(LEGACY_KEY_FONT_SIZE))

    override suspend fun migrate(currentData: Preferences): Preferences {
        val mutable = currentData.toMutablePreferences()
        legacy.getString(LEGACY_KEY_THEME, null)?.let { mutable[KEY_THEME] = it }
        if (legacy.contains(LEGACY_KEY_FONT_SIZE)) {
            mutable[KEY_FONT_SIZE] = legacy.getInt(LEGACY_KEY_FONT_SIZE, 18)
        }
        return mutable.toPreferences()
    }

    override suspend fun cleanUp() = Unit

    private companion object {
        const val LEGACY_PREFS = "tools_prefs"
        const val LEGACY_KEY_THEME = "theme_mode"
        const val LEGACY_KEY_FONT_SIZE = "font_size"
    }
}
