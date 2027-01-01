package com.fynks.tools.data

import android.content.Context
import androidx.room.withTransaction
import com.fynks.tools.core.RecentEntry
import com.fynks.tools.data.db.RecentDao
import com.fynks.tools.data.db.ToolsDatabase
import com.fynks.tools.data.db.toEntity
import com.fynks.tools.data.db.toModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.io.File
import java.security.MessageDigest

/**
 * The recent-files list (Room) and the imported copies of opened documents
 * (files). Everything lives in the app's private storage. No accounts, no
 * analytics, no backup. See the manifest's data-extraction rules.
 *
 * Imported copies matter for correctness: a share/view intent grants only
 * temporary read access to the sender's Uri, so Tools copies the bytes it
 * opened into its own storage. Recents then reopen reliably, even after a
 * reboot, and the copy is pruned to the most recent files.
 */
class DocumentStore(context: Context) {

    private val appContext = context.applicationContext
    private val db = ToolsDatabase.get(appContext)
    private val recents: RecentDao = db.recentDao()

    val importDir: File = File(context.filesDir, "imported").apply { mkdirs() }

    // ---------------------------------------------------------------- recents

    /**
     * The recent files, newest first. Entries whose file has gone missing are
     * dropped here. The flow re-emits on every change to the list.
     */
    fun observeRecents(): Flow<List<RecentEntry>> = flow {
        LegacyMigration.ensure(appContext)
        emitAll(
            recents.observeAll()
                .map { rows -> rows.map { it.toModel() }.filter { File(it.path).isFile } }
        )
    }.flowOn(Dispatchers.IO)

    suspend fun addRecent(entry: RecentEntry) {
        LegacyMigration.ensure(appContext)
        db.withTransaction {
            recents.upsert(entry.toEntity())
            recents.trimTo(MAX_RECENTS)
        }
        pruneImports(keepPaths = recents.paths().toSet())
    }

    suspend fun removeRecent(path: String, deleteFile: Boolean = true) {
        LegacyMigration.ensure(appContext)
        recents.delete(path)
        // Only ever delete our own imported copies, never an original file
        // that a recent might point at.
        if (deleteFile) deleteImportedCopy(path)
    }

    suspend fun clearRecents() {
        LegacyMigration.ensure(appContext)
        recents.clear()
        importDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun deleteImportedCopy(path: String) {
        val importPath = runCatching { importDir.canonicalPath }
            .getOrDefault(importDir.absolutePath) + File.separator
        val target = File(path)
        if (runCatching { target.canonicalPath }.getOrDefault(path).startsWith(importPath)) {
            runCatching { target.delete() }
        }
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
        const val MAX_RECENTS = 15
        const val MAX_KEPT_ORPHANS = 5
        private val UNSAFE_NAME_CHARS = Regex("[^A-Za-z0-9._-]+")
    }
}
