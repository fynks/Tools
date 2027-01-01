package com.fynks.tools.data

import android.annotation.SuppressLint
import android.content.Context
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.RecentEntry
import com.fynks.tools.core.SavedLink
import com.fynks.tools.core.long
import com.fynks.tools.core.text
import com.fynks.tools.data.db.ToolsDatabase
import com.fynks.tools.data.db.toEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray

/**
 * One-time import of the JSON lists that older versions kept in
 * SharedPreferences (saved links and recents) into Room.
 *
 * Runs before the first store access, and is safe to repeat: rows that
 * already exist are skipped, and the legacy key is removed only after its
 * rows are written. A malformed legacy list is left untouched rather than
 * discarded, so nothing the user saved is destroyed.
 */
@SuppressLint("ApplySharedPref")
object LegacyMigration {

    private const val LINKS_PREFS = "tools_links"
    private const val KEY_LINKS = "links"
    private const val RECENTS_PREFS = "tools_prefs"
    private const val KEY_RECENTS = "recents"

    private val mutex = Mutex()

    @Volatile
    private var done = false

    /**
     * Makes sure the import has happened. Every store calls this first, so
     * no read can see the library before its legacy rows are in. A failure
     * (for example a disk error) leaves the legacy data in place and is
     * retried on the next call.
     */
    suspend fun ensure(context: Context) {
        if (done) return
        mutex.withLock {
            if (done) return
            done = runCatching { migrate(context.applicationContext) }
                .onFailure { if (it is CancellationException) throw it }
                .isSuccess
        }
    }

    private suspend fun migrate(context: Context) {
        val db = ToolsDatabase.get(context)

        val linkPrefs = context.getSharedPreferences(LINKS_PREFS, Context.MODE_PRIVATE)
        linkPrefs.getString(KEY_LINKS, null)?.let { raw ->
            val links = LegacyJson.parseLinks(raw) ?: return@let
            if (links.isNotEmpty()) {
                db.linkDao().insertIgnoring(links.map { it.toEntity() })
            }
            linkPrefs.edit().remove(KEY_LINKS).commit()
        }

        val recentPrefs = context.getSharedPreferences(RECENTS_PREFS, Context.MODE_PRIVATE)
        recentPrefs.getString(KEY_RECENTS, null)?.let { raw ->
            val recents = LegacyJson.parseRecents(raw) ?: return@let
            if (recents.isNotEmpty()) {
                db.recentDao().upsertAll(recents.map { it.toEntity() })
            }
            recentPrefs.edit().remove(KEY_RECENTS).commit()
        }
    }
}

/**
 * Parsers for the legacy JSON. Each returns null when the text is not a JSON
 * array at all, which the migration reads as "leave it alone". Individual
 * malformed entries are skipped, as the old reader did.
 */
object LegacyJson {

    fun parseLinks(raw: String): List<SavedLink>? = try {
        Json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
            val obj: JsonObject = element as? JsonObject ?: return@mapNotNull null
            val url = obj.text("url").trim()
            val canonical = obj.text("canonical").ifBlank {
                LinkCanonicalizer.normalize(url) ?: ""
            }
            if (url.isEmpty() || canonical.isEmpty()) return@mapNotNull null
            SavedLink(
                id = obj.text("id").ifBlank { url.hashCode().toString() },
                url = url,
                title = obj.text("title").ifBlank { LinkCanonicalizer.titleFor(url) },
                canonicalUrl = canonical,
                createdAt = obj.long("created"),
                metadataFetchedAt = obj.long("metadataFetched")
            )
        }
    } catch (_: Exception) {
        null
    }

    fun parseRecents(raw: String): List<RecentEntry>? = try {
        Json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
            val obj: JsonObject = element as? JsonObject ?: return@mapNotNull null
            val path = obj.text("path")
            if (path.isEmpty()) return@mapNotNull null
            RecentEntry(
                name = obj.text("name").ifEmpty { "Markdown file" },
                path = path,
                originalUri = obj.text("uri").takeIf { it.isNotEmpty() },
                sizeBytes = obj.long("size"),
                lastOpened = obj.long("opened")
            )
        }
    } catch (_: Exception) {
        null
    }
}
