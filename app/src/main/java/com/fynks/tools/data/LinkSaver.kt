package com.fynks.tools.data

import android.content.Context
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.LinkDraft
import com.fynks.tools.core.PageMetadataFetcher
import com.fynks.tools.core.SaveResult
import com.fynks.tools.core.SavedLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

/**
 * Process-wide link saving that does not depend on an Activity or ViewModel.
 *
 * Shared links arrive through [com.fynks.tools.ShareActivity], which finishes
 * immediately so Tools' UI never opens. The save and the optional metadata
 * fetch continue in this application-scoped coroutine. The Links tab uses the
 * same instance, so both paths share one store, one write mutex and one
 * metadata semaphore. [changes] emits after every persisted update.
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
        metadataSemaphore.withPermit {
            val metadata = withContext(Dispatchers.IO) {
                try {
                    metadataFetcher.fetch(link.url)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
            if (metadata != null) {
                val updated = writeMutex.withLock {
                    withContext(Dispatchers.IO) { store.updateMetadata(link.id, metadata) }
                }
                if (updated) _changes.tryEmit(Unit)
            }
        }
    }

    companion object {
        @Volatile
        private var instance: LinkSaver? = null

        fun getInstance(context: Context): LinkSaver =
            instance ?: synchronized(this) {
                instance ?: LinkSaver(context.applicationContext).also { instance = it }
            }
    }
}
