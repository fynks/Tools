package com.fynks.tools.data

import android.annotation.SuppressLint
import android.content.Context
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.LinkDraft
import com.fynks.tools.core.LinkMetadata
import com.fynks.tools.core.SaveResult
import com.fynks.tools.core.SavedLink
import com.fynks.tools.core.long
import com.fynks.tools.core.text
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import java.util.UUID

/** Result of [LinkStore.addAll]: what was written, skipped, or failed. */
data class BatchAddOutcome(
    val savedLinks: List<SavedLink>,
    val duplicates: Int,
    val invalid: Int,
    val failed: Boolean = false
)

/**
 * Small on-device store. The list is intentionally kept in SharedPreferences:
 * linked has no account, database migrations or background sync to maintain.
 * The parsed list is cached in memory because one ViewModel owns this store.
 * All public methods are synchronized and called from the IO dispatcher.
 */
@SuppressLint("ApplySharedPref")
class LinkStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var cachedLinks: List<SavedLink>? = null

    @Synchronized
    fun all(): List<SavedLink> {
        cachedLinks?.let { return it }
        val (links, hadDescriptions) = readLinks()
        cachedLinks = links
        if (hadDescriptions) {
            // One-time purge: libraries saved before descriptions were
            // dropped still carry the key in JSON. Rewriting once here
            // removes it from storage for good; the field is simply not
            // read into the model any more.
            writeLinks(links)
        }
        return links
    }

    @Synchronized
    fun add(draft: LinkDraft): SaveResult {
        val canonical = LinkCanonicalizer.normalize(draft.url) ?: return SaveResult.INVALID
        val current = all()
        if (current.any { it.canonicalUrl == canonical }) return SaveResult.DUPLICATE

        val title = draft.title.trim().ifBlank { LinkCanonicalizer.titleFor(draft.url) }.take(120)
        val saved = SavedLink(
            id = UUID.randomUUID().toString(),
            url = draft.url.trim(),
            title = title,
            canonicalUrl = canonical,
            createdAt = System.currentTimeMillis()
        )
        return if (writeLinks(listOf(saved) + current)) SaveResult.SAVED else SaveResult.ERROR
    }

    /**
     * Saves many drafts (an HTML import) in one write. Duplicates, both against
     * the library and within the batch itself, and invalid URLs are counted
     * and skipped. The batch shares one timestamp, so file order is the
     * order shown at the top of the library.
     */
    @Synchronized
    fun addAll(drafts: List<LinkDraft>): BatchAddOutcome {
        if (drafts.isEmpty()) return BatchAddOutcome(emptyList(), duplicates = 0, invalid = 0)
        val current = all()
        val known = current.mapTo(HashSet()) { it.canonicalUrl }
        val now = System.currentTimeMillis()
        val fresh = mutableListOf<SavedLink>()
        var duplicates = 0
        var invalid = 0
        drafts.forEach { draft ->
            val canonical = LinkCanonicalizer.normalize(draft.url)
            if (canonical == null) {
                invalid++
                return@forEach
            }
            if (!known.add(canonical)) {
                duplicates++
                return@forEach
            }
            val title = draft.title.trim().ifBlank { LinkCanonicalizer.titleFor(draft.url) }.take(120)
            fresh += SavedLink(
                id = UUID.randomUUID().toString(),
                url = draft.url.trim(),
                title = title,
                canonicalUrl = canonical,
                createdAt = now
            )
        }
        if (fresh.isEmpty()) return BatchAddOutcome(emptyList(), duplicates, invalid)
        return if (writeLinks(fresh + current)) {
            BatchAddOutcome(fresh, duplicates, invalid)
        } else {
            BatchAddOutcome(emptyList(), duplicates, invalid, failed = true)
        }
    }

    /** Saves metadata only if the link still exists. Existing custom titles are preserved. */
    @Synchronized
    fun updateMetadata(id: String, metadata: LinkMetadata): Boolean {
        val current = all()
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return false
        val updatedLinks = current.toMutableList()
            .apply { set(index, withMetadata(current[index], metadata)) }
        return writeLinks(updatedLinks)
    }

    /**
     * Applies many metadata results (one HTML import) with a single write,
     * instead of rewriting the whole library JSON once per fetched page.
     */
    @Synchronized
    fun updateMetadataBatch(updates: List<Pair<String, LinkMetadata>>): Boolean {
        if (updates.isEmpty()) return false
        val current = all()
        val byId = updates.toMap()
        var changed = false
        val updatedLinks = current.map { link ->
            val metadata = byId[link.id] ?: return@map link
            changed = true
            withMetadata(link, metadata)
        }
        return changed && writeLinks(updatedLinks)
    }

    private fun withMetadata(link: SavedLink, metadata: LinkMetadata): SavedLink {
        val fallbackTitle = LinkCanonicalizer.titleFor(link.url).take(120)
        return link.copy(
            title = if (link.title == fallbackTitle && !metadata.title.isNullOrBlank()) {
                metadata.title.orEmpty().take(160)
            } else {
                link.title
            },
            metadataFetchedAt = System.currentTimeMillis()
        )
    }

    @Synchronized
    fun remove(id: String): Boolean {
        val current = all()
        val updated = current.filterNot { it.id == id }
        return if (updated.size == current.size) false else writeLinks(updated)
    }

    /** Restores a recently deleted link without replacing a newer duplicate. */
    @Synchronized
    fun restore(link: SavedLink): Boolean {
        val current = all()
        if (current.any { it.id == link.id || it.canonicalUrl == link.canonicalUrl }) return false
        return writeLinks(listOf(link) + current)
    }

    @Synchronized
    fun clear(): Boolean {
        val cleared = prefs.edit().remove(KEY_LINKS).commit()
        if (cleared) cachedLinks = emptyList()
        return cleared
    }

    /** The parsed links, plus whether the stored JSON still carries legacy description keys. */
    private fun readLinks(): Pair<List<SavedLink>, Boolean> {
        val raw = prefs.getString(KEY_LINKS, null) ?: return emptyList<SavedLink>() to false
        return try {
            val links = Json.parseToJsonElement(raw).jsonArray.mapNotNull { element ->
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
            }.sortedByDescending { it.createdAt }
            links to raw.contains("\"description\"")
        } catch (_: Exception) {
            emptyList<SavedLink>() to false
        }
    }

    private fun writeLinks(links: List<SavedLink>): Boolean {
        val ordered = links.sortedByDescending { it.createdAt }
        val array = buildJsonArray {
            ordered.forEach { link ->
                add(
                    buildJsonObject {
                        put("id", link.id)
                        put("url", link.url)
                        put("title", link.title)
                        put("canonical", link.canonicalUrl)
                        put("created", link.createdAt)
                        put("metadataFetched", link.metadataFetchedAt)
                    }
                )
            }
        }
        val written = prefs.edit().putString(KEY_LINKS, array.toString()).commit()
        if (written) cachedLinks = ordered
        return written
    }

    companion object {
        private const val PREFS_NAME = "tools_links"
        private const val KEY_LINKS = "links"

        @Volatile
        private var shared: LinkStore? = null

        /**
         * One store per process. Background shares and the UI must share the
         * in-memory cache, otherwise one would see a stale link list.
         */
        fun getInstance(context: Context): LinkStore =
            shared ?: synchronized(this) {
                shared ?: LinkStore(context.applicationContext).also { shared = it }
            }
    }
}
