package com.fynks.tools.data

import android.content.Context
import androidx.room.withTransaction
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.LinkDraft
import com.fynks.tools.core.LinkMetadata
import com.fynks.tools.core.SaveResult
import com.fynks.tools.core.SavedLink
import com.fynks.tools.data.db.LinkDao
import com.fynks.tools.data.db.ToolsDatabase
import com.fynks.tools.data.db.toEntity
import com.fynks.tools.data.db.toModel
import kotlinx.coroutines.CancellationException
import java.util.UUID

/** Result of [LinkStore.addAll]: what was written, skipped, or failed. */
data class BatchAddOutcome(
    val savedLinks: List<SavedLink>,
    val duplicates: Int,
    val invalid: Int,
    val failed: Boolean = false
)

/**
 * The saved-link library, in Room. Every operation is a suspend function
 * that runs its reads and writes in one transaction, so the duplicate check
 * and the insert cannot interleave with another writer. Failures come back as
 * a result value, never as an exception into the UI.
 */
class LinkStore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val db = ToolsDatabase.get(appContext)
    private val dao: LinkDao = db.linkDao()

    suspend fun all(): List<SavedLink> {
        LegacyMigration.ensure(appContext)
        return dao.all().map { it.toModel() }
    }

    suspend fun add(draft: LinkDraft): SaveResult {
        LegacyMigration.ensure(appContext)
        val canonical = LinkCanonicalizer.normalize(draft.url) ?: return SaveResult.INVALID
        val link = newLink(draft, canonical, System.currentTimeMillis())
        return attempt(SaveResult.ERROR) {
            db.withTransaction {
                if (dao.countClashing(link.id, canonical) > 0) {
                    SaveResult.DUPLICATE
                } else if (dao.insertIgnoring(listOf(link.toEntity()))[0] == -1L) {
                    SaveResult.DUPLICATE
                } else {
                    SaveResult.SAVED
                }
            }
        }
    }

    /**
     * Saves many drafts (an HTML import) in one transaction. Duplicates, both
     * against the library and within the batch itself, and invalid URLs are
     * counted and skipped. The batch shares one timestamp, so the order of
     * the file is the order shown at the top of the library.
     */
    suspend fun addAll(drafts: List<LinkDraft>): BatchAddOutcome {
        LegacyMigration.ensure(appContext)
        if (drafts.isEmpty()) return BatchAddOutcome(emptyList(), duplicates = 0, invalid = 0)
        val now = System.currentTimeMillis()
        return attempt(BatchAddOutcome(emptyList(), 0, 0, failed = true)) {
            db.withTransaction {
                val known = dao.canonicalUrls().toHashSet()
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
                    fresh += newLink(draft, canonical, now)
                }
                if (fresh.isNotEmpty()) {
                    dao.insertIgnoring(fresh.map { it.toEntity() })
                }
                BatchAddOutcome(fresh, duplicates, invalid)
            }
        }
    }

    /** Saves metadata only if the link still exists. Existing custom titles are preserved. */
    suspend fun updateMetadata(id: String, metadata: LinkMetadata): Boolean {
        LegacyMigration.ensure(appContext)
        return attempt(false) {
            db.withTransaction {
                val row = dao.byId(id)?.toModel() ?: return@withTransaction false
                dao.update(withMetadata(row, metadata).toEntity()) > 0
            }
        }
    }

    /** Applies many metadata results (one HTML import) in a single transaction. */
    suspend fun updateMetadataBatch(updates: List<Pair<String, LinkMetadata>>): Boolean {
        LegacyMigration.ensure(appContext)
        if (updates.isEmpty()) return false
        return attempt(false) {
            db.withTransaction {
                var changed = false
                updates.forEach { (id, metadata) ->
                    val row = dao.byId(id)?.toModel() ?: return@forEach
                    dao.update(withMetadata(row, metadata).toEntity())
                    changed = true
                }
                changed
            }
        }
    }

    suspend fun remove(id: String): Boolean {
        LegacyMigration.ensure(appContext)
        return attempt(false) { dao.delete(id) > 0 }
    }

    /** Restores a recently deleted link without replacing a newer duplicate. */
    suspend fun restore(link: SavedLink): Boolean {
        LegacyMigration.ensure(appContext)
        return attempt(false) {
            db.withTransaction {
                if (dao.countClashing(link.id, link.canonicalUrl) > 0) {
                    false
                } else {
                    dao.insertIgnoring(listOf(link.toEntity()))[0] != -1L
                }
            }
        }
    }

    suspend fun clear(): Boolean {
        LegacyMigration.ensure(appContext)
        return attempt(false) {
            dao.clear()
            true
        }
    }

    private fun newLink(draft: LinkDraft, canonical: String, createdAt: Long): SavedLink {
        val title = draft.title.trim().ifBlank { LinkCanonicalizer.titleFor(draft.url) }.take(120)
        return SavedLink(
            id = UUID.randomUUID().toString(),
            url = draft.url.trim(),
            title = title,
            canonicalUrl = canonical,
            createdAt = createdAt
        )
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

    /** Runs [block], returning [failure] on a database error instead of throwing. */
    private suspend fun <T> attempt(failure: T, block: suspend () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failure
        }

    companion object {
        @Volatile
        private var shared: LinkStore? = null

        /**
         * One store per process, so the UI and background saves share the
         * same database handle.
         */
        fun getInstance(context: Context): LinkStore =
            shared ?: synchronized(this) {
                shared ?: LinkStore(context).also { shared = it }
            }
    }
}
