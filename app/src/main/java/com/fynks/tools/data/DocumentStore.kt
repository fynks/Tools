package com.fynks.tools.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.fynks.tools.core.AppSettings
import com.fynks.tools.core.RecentEntry
import com.fynks.tools.core.ThemeMode
import com.fynks.tools.core.long
import com.fynks.tools.core.text
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import java.io.File
import java.security.MessageDigest

/**
 * On-device persistence: reading settings, the recent-files list and the
 * imported copies of opened documents. Everything lives in the app's
 * private storage. No accounts, no analytics, no backup. See the
 * manifest's data-extraction rules.
 *
 * Imported copies matter for correctness: a share/view intent grants only
 * temporary read access to the sender's Uri, so Md copies the bytes it
 * opened into its own storage. Recents then reopen reliably, even after a
 * reboot, and the copy is pruned to the most recent files.
 */
class DocumentStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val importDir: File = File(context.filesDir, "imported").apply { mkdirs() }

    // --------------------------------------------------------------- settings

    fun loadSettings(): AppSettings {
        val theme = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)
        return AppSettings(
            themeMode = theme,
            fontSize = prefs.getInt(KEY_FONT_SIZE, 18).coerceIn(15, 23)
        )
    }

    @Synchronized
    fun saveSettings(settings: AppSettings) {
        prefs.edit {
            putString(KEY_THEME, settings.themeMode.name)
            putInt(KEY_FONT_SIZE, settings.fontSize)
        }
    }

    // ---------------------------------------------------------------- recents

    fun loadRecents(): List<RecentEntry> {
        val raw = prefs.getString(KEY_RECENTS, null) ?: return emptyList()
        return try {
            Json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
                val obj: JsonObject = element as? JsonObject ?: return@mapNotNull null
                RecentEntry(
                    name = obj.text("name").ifEmpty { "Markdown file" },
                    path = obj.text("path"),
                    originalUri = obj.text("uri").takeIf { it.isNotEmpty() },
                    sizeBytes = obj.long("size"),
                    lastOpened = obj.long("opened")
                )
            }.filter { it.path.isNotEmpty() && File(it.path).isFile }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun addRecent(entry: RecentEntry): List<RecentEntry> {
        val updated = (listOf(entry) + loadRecents().filter { it.path != entry.path }).take(MAX_RECENTS)
        saveRecents(updated)
        pruneImports(keepPaths = updated.map { it.path }.toSet())
        return updated
    }

    @Synchronized
    fun removeRecent(path: String, deleteFile: Boolean = true): List<RecentEntry> {
        val updated = loadRecents().filter { it.path != path }
        saveRecents(updated)
        // Only ever delete our own imported copies, never an original file
        // that a recent might point at.
        if (deleteFile) {
            val importPath = runCatching { importDir.canonicalPath }
                .getOrDefault(importDir.absolutePath) + File.separator
            val target = File(path)
            if (runCatching { target.canonicalPath }.getOrDefault(path).startsWith(importPath)) {
                runCatching { target.delete() }
            }
        }
        return updated
    }

    @Synchronized
    fun clearRecents() {
        saveRecents(emptyList())
        importDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun saveRecents(recents: List<RecentEntry>) {
        val array = buildJsonArray {
            recents.forEach { entry ->
                add(
                    buildJsonObject {
                        put("name", entry.name)
                        put("path", entry.path)
                        put("uri", entry.originalUri ?: "")
                        put("size", entry.sizeBytes)
                        put("opened", entry.lastOpened)
                    }
                )
            }
        }
        prefs.edit { putString(KEY_RECENTS, array.toString()) }
    }

    // ----------------------------------------------------------------- import

    /**
     * Stores [text] under imported/ (deduplicated by content hash) and
     * returns the file. Safe to call repeatedly for the same document.
     */
    @Synchronized
    fun importText(name: String, text: String): File {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
            .take(16)
        val base = name
            .substringBeforeLast('.', missingDelimiterValue = name)
            .replace(UNSAFE_NAME_CHARS, "_")
            .trim('_', '.')
            .take(48)
            .ifBlank { "document" }
        val file = File(importDir, "$base-$digest.md")
        if (!file.exists()) {
            file.writeBytes(bytes)
        }
        file.setLastModified(System.currentTimeMillis())
        return file
    }

    private fun pruneImports(keepPaths: Set<String>) {
        val files = importDir.listFiles() ?: return
        files
            .filter { it.absolutePath !in keepPaths }
            .sortedByDescending { it.lastModified() }
            .drop(MAX_KEPT_ORPHANS)
            .forEach { runCatching { it.delete() } }
    }

    private companion object {
        const val PREFS_NAME = "tools_prefs"
        const val KEY_THEME = "theme_mode"
        const val KEY_FONT_SIZE = "font_size"
        const val KEY_RECENTS = "recents"
        const val MAX_RECENTS = 15
        const val MAX_KEPT_ORPHANS = 5
        private val UNSAFE_NAME_CHARS = Regex("[^A-Za-z0-9._-]+")
    }
}
