package com.fynks.tools.ui

import com.fynks.tools.R

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fynks.tools.core.HtmlExporter
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.LinkDraft
import com.fynks.tools.core.SaveResult
import com.fynks.tools.core.SavedLink
import com.fynks.tools.data.HtmlLinkImporter
import com.fynks.tools.data.LinkSaveOutcome
import com.fynks.tools.data.LinkSaver
import com.fynks.tools.data.LinkStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A snackbar message with an optional one-shot action. */
data class LinksMessage(
    val text: String,
    val actionLabel: String? = null,
    val action: (() -> Unit)? = null
)

@Immutable
data class LinksUiState(
    val links: List<SavedLink> = emptyList(),
    val searchVisible: Boolean = false,
    val query: String = "",
    val addDialogVisible: Boolean = false,
    val deleteDialogVisible: Boolean = false,
    val toolsSheetVisible: Boolean = false,
    val linkPendingDeletion: SavedLink? = null,
    val exportInProgress: Boolean = false,
    val importInProgress: Boolean = false
) {
    val visibleLinks: List<SavedLink>
        get() {
            val needle = query.trim()
            if (needle.isEmpty()) return links
            return links.filter {
                it.title.contains(needle, ignoreCase = true) ||
                    it.url.contains(needle, ignoreCase = true)
            }
        }
}

/** Owns all link UI state; persistence lives in the shared [LinkSaver]. */
class LinksViewModel(application: Application) : AndroidViewModel(application) {
    private val store = LinkStore.getInstance(application)
    private val linkSaver = LinkSaver.getInstance(application)
    private val htmlImporter = HtmlLinkImporter(application)
    private val mutex = Mutex()

    private val _uiState = MutableStateFlow(LinksUiState())
    val uiState: StateFlow<LinksUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<LinksMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<LinksMessage> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            mutex.withLock { reloadLocked() }
        }
        // A background share can land while Tools is already open.
        viewModelScope.launch {
            linkSaver.changes.collect {
                mutex.withLock { reloadLocked() }
            }
        }
    }

    fun addLink(url: String, title: String) {
        saveDraft(LinkCanonicalizer.fromShared(url, title))
    }

    private fun saveDraft(draft: LinkDraft?) {
        viewModelScope.launch {
            val outcome = draft?.let { linkSaver.save(it) }
                ?: LinkSaveOutcome(SaveResult.INVALID)
            val links = withContext(Dispatchers.IO) { store.all() }
            _uiState.update { current ->
                current.copy(
                    links = links,
                    addDialogVisible = false
                )
            }
            val message = LinksMessage(
                when (outcome.result) {
                    SaveResult.SAVED -> getApplication<Application>().getString(R.string.share_link_saved)
                    SaveResult.DUPLICATE -> getApplication<Application>().getString(R.string.share_link_duplicate)
                    SaveResult.INVALID -> getApplication<Application>().getString(R.string.invalid_link)
                    SaveResult.ERROR -> getApplication<Application>().getString(R.string.share_link_error)
                }
            )
            _messages.emit(message)
            val link = outcome.link
            if (link != null) linkSaver.fetchMetadata(link)
        }
    }

    fun requestDeleteLink(link: SavedLink) {
        _uiState.update { it.copy(linkPendingDeletion = link) }
    }

    fun dismissDeleteLink() {
        _uiState.update { it.copy(linkPendingDeletion = null) }
    }

    fun removeLink(id: String) {
        viewModelScope.launch {
            val message = mutex.withLock {
                val linkToRestore = _uiState.value.links.firstOrNull { it.id == id }
                val removed = withContext(Dispatchers.IO) { store.remove(id) }
                val links = withContext(Dispatchers.IO) { store.all() }
                _uiState.update {
                    it.copy(
                        links = links,
                        linkPendingDeletion = if (it.linkPendingDeletion?.id == id) {
                            null
                        } else {
                            it.linkPendingDeletion
                        }
                    )
                }
                if (removed && linkToRestore != null) {
                    LinksMessage(
                        text = getApplication<Application>().getString(R.string.link_removed),
                        actionLabel = getApplication<Application>().getString(R.string.undo),
                        action = { undoRemove(linkToRestore) }
                    )
                } else {
                    LinksMessage(getApplication<Application>().getString(if (removed) R.string.link_removed else R.string.link_remove_failed))
                }
            }
            _messages.emit(message)
        }
    }

    fun undoRemove(link: SavedLink) {
        viewModelScope.launch {
            val message = mutex.withLock {
                val restored = withContext(Dispatchers.IO) { store.restore(link) }
                val links = withContext(Dispatchers.IO) { store.all() }
                _uiState.update { it.copy(links = links) }
                LinksMessage(getApplication<Application>().getString(if (restored) R.string.link_restored else R.string.link_restore_failed))
            }
            _messages.emit(message)
        }
    }

    fun deleteAll() {
        viewModelScope.launch {
            val message = mutex.withLock {
                val cleared = withContext(Dispatchers.IO) { store.clear() }
                val links = withContext(Dispatchers.IO) { store.all() }
                _uiState.update {
                    it.copy(
                        links = links,
                        deleteDialogVisible = false,
                        toolsSheetVisible = false,
                        linkPendingDeletion = null,
                        query = "",
                        searchVisible = false
                    )
                }
                LinksMessage(getApplication<Application>().getString(if (cleared) R.string.links_deleted else R.string.links_delete_failed))
            }
            _messages.emit(message)
        }
    }

    /**
     * Imports every link in a picked HTML file (bookmark export, Tools'
     * own export, any saved page). New links are stored in one batch, then
     * their metadata is fetched in parallel; cards fill in as results land.
     */
    fun importHtml(uri: Uri) {
        if (_uiState.value.importInProgress) return
        _uiState.update { it.copy(importInProgress = true) }
        viewModelScope.launch {
            var savedLinks: List<SavedLink> = emptyList()
            val message: String = try {
                val drafts = withContext(Dispatchers.IO) { htmlImporter.readDrafts(uri) }
                if (drafts.isEmpty()) {
                    getApplication<Application>().getString(R.string.share_html_no_links)
                } else {
                    val outcome = linkSaver.saveBatch(drafts)
                    savedLinks = outcome.savedLinks
                    mutex.withLock { reloadLocked() }
                    outcome.describe()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                getApplication<Application>().getString(R.string.share_html_unreadable)
            }
            _uiState.update { it.copy(importInProgress = false) }
            _messages.emit(LinksMessage(message))
            if (savedLinks.isNotEmpty()) linkSaver.fetchMetadataBatch(savedLinks)
        }
    }

    fun exportTo(uri: Uri) {
        if (_uiState.value.exportInProgress) return
        _uiState.update { it.copy(exportInProgress = true) }
        viewModelScope.launch {
            val message = mutex.withLock {
                val text = try {
                    withContext(Dispatchers.IO) {
                        val html = HtmlExporter.export(store.all())
                        val output = getApplication<Application>().contentResolver
                            .openOutputStream(uri, "wt")
                            ?: error("No output stream")
                        output.use { it.write(html.toByteArray(Charsets.UTF_8)) }
                    }
                    getApplication<Application>().getString(R.string.links_exported)
                } catch (_: Exception) {
                    getApplication<Application>().getString(R.string.links_export_failed)
                } finally {
                    _uiState.update { it.copy(exportInProgress = false) }
                }
                LinksMessage(text)
            }
            _messages.emit(message)
        }
    }

    fun showMessage(message: String) {
        viewModelScope.launch { _messages.emit(LinksMessage(message)) }
    }

    fun setSearchVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                searchVisible = visible,
                query = if (visible) it.query else ""
            )
        }
    }

    fun setQuery(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun setAddDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(addDialogVisible = visible) }
    }

    fun setDeleteDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(deleteDialogVisible = visible) }
    }

    fun setToolsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(toolsSheetVisible = visible) }
    }

    private suspend fun reloadLocked() {
        val links = withContext(Dispatchers.IO) { store.all() }
        _uiState.update { it.copy(links = links) }
    }
}
