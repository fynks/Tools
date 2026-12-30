package com.fynks.tools.data

import android.content.Context
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.LinkDraft
import com.fynks.tools.core.LinkMetadata
import com.fynks.tools.core.PageMetadataFetcher
import com.fynks.tools.core.SaveResult
import com.fynks.tools.core.SavedLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Result of persisting a link draft. [link] is non-null only for a new save. */
data class LinkSaveOutcome(
    val result: SaveResult,
    val link: SavedLink? = null
)

/** Result of an HTML import: the newly saved links plus what was skipped. */
data class BatchImportOutcome(
    val savedLinks: List<SavedLink>,
    val duplicates: Int,
    val invalid: Int,
    val failed: Boolean = false
) {
    /** Short user-facing summary shared by the Links tab and the share dialog. */
    fun describe(): String = when {
        failed -> "Couldn't save links"
        savedLinks.isNotEmpty() -> {
            val saved = if (savedLinks.size == 1) "1 link saved" else "${savedLinks.size} links saved"
            if (duplicates > 0) {
                val dup = if (duplicates == 1) "1 already saved" else "$duplicates already saved"
                "$saved · $dup"
            } else {
                saved
            }
        }
        duplicates > 0 -> if (duplicates == 1) "1 already saved" else "$duplicates already saved"
        else -> "No links found in that HTML file"
    }
}

/**
 * Process-wide link saving that does not depend on an Activity or ViewModel.
 *
 * Shared links arrive through [com.fynks.tools.ShareActivity], which finishes
 * immediately so Tools' UI never opens. The save and the optional metadata
 * fetch continue in this application-scoped coroutine. The Links tab uses the
 * same instance, so both paths share one store, one write mutex and one
 * metadata semaphore. [changes] emits after every persisted update
 * (batch imports persist metadata in small flushes, not per page).
 */
class LinkSaver private constructor(context: Context) {
    private val store = LinkStore.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val writeMutex = Mutex()
    private val metadataSemaphore = Semaphore(2)
    private val metadataFetcher by lazy { PageMetadataFetcher() }

    private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val changes: SharedFlow<Unit> = _changes.asSharedFlow()

    /** Persists [draft] off the main thread and returns the saved link, if new. */
    suspend fun save(draft: LinkDraft): LinkSaveOutcome = writeMutex.withLock {
        val result = withContext(Dispatchers.IO) {
            if (LinkCanonicalizer.normalize(draft.url) == null) {
                SaveResult.INVALID
            } else {
                store.add(draft)
            }
        }
        val links = withContext(Dispatchers.IO) { store.all() }
        val canonical = LinkCanonicalizer.normalize(draft.url)
        val saved = if (result == SaveResult.SAVED && canonical != null) {
            links.firstOrNull { it.canonicalUrl == canonical }
        } else {
            null
        }
        if (result == SaveResult.SAVED) _changes.tryEmit(Unit)
        LinkSaveOutcome(result, saved)
    }

    /**
     * Persists an HTML import's worth of drafts in one store write.
     * Duplicates and invalid URLs are counted, not saved.
     */
    suspend fun saveBatch(drafts: List<LinkDraft>): BatchImportOutcome = writeMutex.withLock {
        val outcome = withContext(Dispatchers.IO) { store.addAll(drafts) }
        if (outcome.savedLinks.isNotEmpty()) _changes.tryEmit(Unit)
        BatchImportOutcome(
            savedLinks = outcome.savedLinks,
            duplicates = outcome.duplicates,
            invalid = outcome.invalid,
            failed = outcome.failed
        )
    }

    /**
     * Fire-and-forget HTML import for a share: save the batch, report back
     * on the main thread, then fetch titles/descriptions for the new links
     * in parallel (see [fetchMetadataBatch]). Continues in the application
     * scope after the calling activity finishes.
     */
    fun importInBackground(
        drafts: List<LinkDraft>,
        onResult: ((BatchImportOutcome) -> Unit)? = null
    ) {
        scope.launch {
            val outcome = try {
                saveBatch(drafts)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                BatchImportOutcome(emptyList(), duplicates = 0, invalid = 0, failed = true)
            }
            if (onResult != null) {
                withContext(Dispatchers.Main) { onResult(outcome) }
            }
            if (outcome.savedLinks.isNotEmpty()) fetchMetadataBatch(outcome.savedLinks)
        }
    }

    /** Fire-and-forget save for a share, followed by a bounded metadata fetch. */
    fun saveInBackground(
        draft: LinkDraft,
        onResult: ((SaveResult) -> Unit)? = null
    ) {
        scope.launch {
            val outcome = try {
                save(draft)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                LinkSaveOutcome(SaveResult.ERROR)
            }
            if (onResult != null) {
                withContext(Dispatchers.Main) { onResult(outcome.result) }
            }
            val link = outcome.link
            if (link != null) fetchMetadata(link)
        }
    }

    /** Network work stays outside the write mutex; only two requests run at once. */
    suspend fun fetchMetadata(link: SavedLink) {
        val metadata = metadataSemaphore.withPermit { fetchRemoteMetadata(link) } ?: return
        persistMetadata(link.id, metadata)
    }

    /**
     * Fetches metadata for a whole import at once. [parallelism] requests
     * run concurrently (six by default, against two for a single share), so
     * a large HTML file fills in its titles/descriptions far sooner than
     * one-by-one. Results stream back through a channel and are persisted
     * [METADATA_FLUSH_SIZE] at a time: one library rewrite per batch
     * instead of one per page, while cards still fill in progressively.
     */
    suspend fun fetchMetadataBatch(
        links: List<SavedLink>,
        parallelism: Int = BATCH_METADATA_PARALLELISM
    ) {
        if (links.isEmpty()) return
        val semaphore = Semaphore(parallelism.coerceAtLeast(1))
        val results = Channel<Pair<String, LinkMetadata>>(Channel.UNLIMITED)
        coroutineScope {
            val producers = links.map { link ->
                async {
                    val metadata = semaphore.withPermit { fetchRemoteMetadata(link) }
                    if (metadata != null) results.send(link.id to metadata)
                }
            }
            launch {
                producers.awaitAll()
                results.close()
            }
            val buffer = mutableListOf<Pair<String, LinkMetadata>>()
            for (result in results) {
                buffer += result
                if (buffer.size >= METADATA_FLUSH_SIZE) {
                    persistMetadataBatch(buffer)
                    buffer.clear()
                }
            }
            if (buffer.isNotEmpty()) persistMetadataBatch(buffer)
        }
    }

    /** One bounded page fetch; null when the page yields no metadata. */
    private suspend fun fetchRemoteMetadata(link: SavedLink): LinkMetadata? =
        withContext(Dispatchers.IO) {
            try {
                metadataFetcher.fetch(link.url)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    private suspend fun persistMetadata(id: String, metadata: LinkMetadata) {
        val updated = writeMutex.withLock {
            withContext(Dispatchers.IO) { store.updateMetadata(id, metadata) }
        }
        if (updated) _changes.tryEmit(Unit)
    }

    private suspend fun persistMetadataBatch(results: List<Pair<String, LinkMetadata>>) {
        val updated = writeMutex.withLock {
            withContext(Dispatchers.IO) { store.updateMetadataBatch(results) }
        }
        if (updated) _changes.tryEmit(Unit)
    }

    companion object {
        /** Concurrent metadata requests during an HTML import. */
        const val BATCH_METADATA_PARALLELISM = 6

        /** Fetched results buffered before one batched store write. */
        const val METADATA_FLUSH_SIZE = 8

        @Volatile
        private var instance: LinkSaver? = null

        fun getInstance(context: Context): LinkSaver =
            instance ?: synchronized(this) {
                instance ?: LinkSaver(context.applicationContext).also { instance = it }
            }
    }
}
