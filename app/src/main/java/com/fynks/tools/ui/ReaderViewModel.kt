package com.fynks.tools.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fynks.tools.core.AppSettings
import com.fynks.tools.core.LoadedDocument
import com.fynks.tools.core.RecentEntry
import com.fynks.tools.core.TextDecoding
import com.fynks.tools.core.ThemeMode
import com.fynks.tools.core.countWords
import com.fynks.tools.data.DocumentStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Owns everything about the document being read: opening it (picker, share
 * sheet, "open with", recents, a bundled welcome guide), importing it into
 * private storage, parsing it off the main thread, and the reading settings.
 *
 * A single [UiState] flow keeps the UI dumb: the composables only render
 * state and forward events.
 */
class ReaderViewModel(private val app: Application) : AndroidViewModel(app) {

    data class UiState(
        val document: LoadedDocument? = null,
        val showDocument: Boolean = false,
        val sourceMode: Boolean = false,
        val settings: AppSettings = AppSettings(),
        val recents: List<RecentEntry> = emptyList(),
        val loading: Boolean = false,
        val error: String? = null
    )

    private val store = DocumentStore(app)
    private val _ui = MutableStateFlow(
        UiState(settings = store.loadSettings(), recents = store.loadRecents())
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private var loadJob: Job? = null

    init {
        val settings = _ui.value.settings
        val last = store.lastPath
        if (settings.restoreLastFile && !last.isNullOrBlank() && File(last).isFile) {
            val originalUri = _ui.value.recents.firstOrNull { it.path == last }?.originalUri
            openPath(last, originalUri)
        }
    }

    // ------------------------------------------------------------- entry points

    /** Handles a fresh intent: cold start arrives here once from onCreate,
     *  later shares arrive through onNewIntent (launchMode=singleTask). */
    fun onIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                // Plain-text shares are classified by ShareRouter in
                // MainActivity (document vs saved link); only a streamed
                // file reaches this ViewModel directly.
                val stream = streamExtra(intent) ?: clipDataUri(intent)
                if (stream != null) openUri(stream)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val first = streamListExtra(intent)?.firstOrNull() ?: clipDataUri(intent)
                if (first != null) openUri(first)
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: clipDataUri(intent)
                if (uri != null) openUri(uri)
            }
            else -> Unit
        }
    }

    fun openUri(uri: Uri) {
        val name = queryDisplayName(uri)
        load(name, uri.toString()) {
            val text = readUriText(uri)
            LoadPayload(text, store.importText(name, text))
        }
    }

    fun openPath(path: String, originalUri: String?) {
        val file = File(path)
        load(file.name.ifBlank { "Markdown file" }, originalUri) {
            val text = TextDecoding.decode(readLimited(FileInputStream(file)))
            LoadPayload(text, file)
        }
    }

    fun openWelcome() {
        val name = "Welcome to Tools.md"
        load(name, null) {
            val bytes = app.assets.open(WELCOME_ASSET).use { readLimited(it) }
            val text = TextDecoding.decode(bytes)
            LoadPayload(text, store.importText(name, text))
        }
    }

    fun openSharedText(text: String) {
        val name = suggestName(text)
        load(name, null) { LoadPayload(text, store.importText(name, text)) }
    }

    fun openUrl(url: String) {
        val fetchUrl = githubRawUrl(url) ?: url
        val name = urlDisplayName(fetchUrl)
        load(name, fetchUrl) {
            val text = fetchMarkdown(fetchUrl)
            LoadPayload(text, store.importText(name, text))
        }
    }

    fun backToLibrary() {
        _ui.value = _ui.value.copy(showDocument = false)
    }

    fun setSourceMode(sourceMode: Boolean) {
        _ui.value = _ui.value.copy(sourceMode = sourceMode)
    }

    // --------------------------------------------------------------- settings

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }
    fun setFontSize(size: Int) = updateSettings { it.copy(fontSize = size.coerceIn(15, 23)) }
    fun setRestoreLastFile(restore: Boolean) = updateSettings { it.copy(restoreLastFile = restore) }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_ui.value.settings)
        store.saveSettings(updated)
        _ui.value = _ui.value.copy(settings = updated)
    }

    // ---------------------------------------------------------------- recents

    fun removeRecent(entry: RecentEntry) {
        val recents = store.removeRecent(entry.path)
        _ui.value = _ui.value.copy(recents = recents)
    }

    fun clearRecents() {
        store.clearRecents()
        _ui.value = _ui.value.copy(recents = emptyList())
    }

    fun clearError() {
        if (_ui.value.error != null) _ui.value = _ui.value.copy(error = null)
    }

    // ------------------------------------------------------------------- load

    private data class LoadPayload(val text: String, val file: File)

    private fun load(name: String, originalUri: String?, loader: suspend () -> LoadPayload) {
        loadJob?.cancel()
        _ui.value = _ui.value.copy(loading = true, error = null)
        loadJob = viewModelScope.launch {
            try {
                val payload = withContext(Dispatchers.IO) { loader() }
                val blocks = withContext(Dispatchers.Default) {
                    com.fynks.tools.core.MarkdownConverter.convert(payload.text) { src ->
                        resolveImage(src, originalUri, payload.file)
                    }
                }
                val document = LoadedDocument(
                    name = name,
                    path = payload.file.absolutePath,
                    originalUri = originalUri,
                    source = payload.text,
                    blocks = blocks,
                    sizeBytes = payload.file.length(),
                    wordCount = countWords(payload.text)
                )
                val recents = store.addRecent(
                    RecentEntry(
                        name = name,
                        path = document.path ?: payload.file.absolutePath,
                        originalUri = originalUri,
                        sizeBytes = document.sizeBytes,
                        lastOpened = System.currentTimeMillis()
                    )
                )
                store.lastPath = payload.file.absolutePath
                _ui.value = _ui.value.copy(
                    document = document,
                    recents = recents,
                    showDocument = true,
                    sourceMode = false,
                    loading = false,
                    error = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(loading = false, error = friendlyError(e))
            }
        }
    }

    // ------------------------------------------------------------------ input

    private fun readUriText(uri: Uri): String {
        val resolver = app.contentResolver
        val bytes = try {
            val stream = resolver.openInputStream(uri)
                ?: throw IOException("Couldn't open that file.")
            stream.use { readLimited(it) }
        } catch (e: SecurityException) {
            // Some senders hand over a file:// Uri; fall back to the raw path.
            val path = uri.path ?: throw e
            readLimited(FileInputStream(File(path)))
        }
        return TextDecoding.decode(bytes)
    }

    private fun readLimited(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > MAX_BYTES) {
                throw IOException("That file is larger than 8 MB, so Tools won't open it.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun fetchMarkdown(url: String): String {
        // Redirects are followed manually so every hop passes the
        // public-address check (UrlSafety) before it is fetched.
        var current = url
        var redirects = 0
        while (true) {
            if (!com.fynks.tools.core.UrlSafety.isSafeHttpUrl(current)) {
                throw IOException("Couldn't download that link.")
            }
            val connection = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Tools/1.0 (Android)")
                setRequestProperty("Accept", "text/markdown, text/plain;q=0.9, */*;q=0.5")
            }
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: throw IOException("Couldn't download that link.")
                    if (++redirects > MAX_REDIRECTS) {
                        throw IOException("Couldn't download that link.")
                    }
                    current = java.net.URI(current).resolve(location).toString()
                    continue
                }
                if (code !in 200..299) throw IOException("Couldn't download that link (HTTP $code).")
                val stream = connection.inputStream
                    ?: throw IOException("Couldn't download that link.")
                return TextDecoding.decode(stream.use { readLimited(it) })
            } finally {
                connection.disconnect()
            }
        }
    }

    // ----------------------------------------------------------- image resolve

    /**
     * Markdown images are usually relative to the document. Resolve them
     * against, in order: the sibling files of the original content Uri
     * (SAF / file-manager shares), then the sibling files of the source file
     * on disk (file:// shares). Anything else (https, data URIs) is passed
     * through untouched for Coil to load.
     */
    private fun resolveImage(rawSrc: String, originalUri: String?, sourceFile: File?): String {
        val src = rawSrc.trim().trim('<', '>')
        if (src.isBlank()) return src
        val lower = src.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://") ||
            lower.startsWith("data:") || lower.startsWith("blob:")
        ) {
            return src
        }
        val clean = Uri.decode(src.substringBefore('#').substringBefore('?')).trim()
        if (clean.isBlank()) return src
        val normalized = normalizeRelative(clean)

        val original = originalUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        if (original?.scheme == "content") {
            val resolved = resolveContentSibling(original, normalized)
            if (resolved != null) return resolved
        }
        if (original?.scheme == "file") {
            val parent = original.path?.let { File(it).parentFile }
            if (parent != null) {
                val candidate = if (normalized.startsWith("/")) File(normalized) else File(parent, normalized)
                if (candidate.isFile) return Uri.fromFile(candidate).toString()
            }
        }
        if (sourceFile != null) {
            val parent = sourceFile.parentFile
            if (parent != null) {
                val candidate = if (normalized.startsWith("/")) File(normalized) else File(parent, normalized)
                if (candidate.isFile) return Uri.fromFile(candidate).toString()
            }
        }
        return src
    }

    private fun resolveContentSibling(uri: Uri, normalizedPath: String): String? {
        return try {
            val documentId = DocumentsContract.getDocumentId(uri)
            val parentId = documentId.substringBeforeLast('/', missingDelimiterValue = "")
            val authority = uri.authority ?: return null
            val treeUri = if (DocumentsContract.isTreeUri(uri)) {
                uri
            } else {
                DocumentsContract.buildTreeDocumentUri(authority, documentId)
            }
            val relative = normalizedPath.trimStart('/')
            if (relative.isEmpty()) return null
            val targetId = if (parentId.isEmpty()) relative else "$parentId/$relative"
            val candidate = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetId)
            app.contentResolver.query(
                candidate,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) candidate.toString() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeRelative(path: String): String {
        val absolute = path.startsWith("/")
        val parts = mutableListOf<String>()
        for (segment in path.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts.add(segment)
            }
        }
        return (if (absolute) "/" else "") + parts.joinToString("/")
    }

    // ------------------------------------------------------------------ names

    private fun queryDisplayName(uri: Uri): String {
        try {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)?.trim()
                    if (!name.isNullOrEmpty()) return name
                }
            }
        } catch (_: Exception) {
            // Fall through to path-based naming.
        }
        val segment = uri.lastPathSegment?.let { Uri.decode(it) } ?: return "Markdown file"
        val fileName = segment.substringAfterLast('/').substringAfterLast(':')
        return fileName.ifBlank { "Markdown file" }
    }

    private fun suggestName(text: String): String {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return "Shared text"
        val cleaned = firstLine.trim().trimStart('#', '>', ' ', '\t')
            .replace(Regex("[*_`\\[\\]()!]"), "")
            .trim()
        val name = cleaned.take(52).trim()
        return if (name.isEmpty()) "Shared text" else name
    }

    private fun urlDisplayName(url: String): String {
        val segment = runCatching { Uri.parse(url).lastPathSegment }.getOrNull()
            ?.let { Uri.decode(it) }
        val cleaned = segment?.substringAfterLast('/')?.trim().orEmpty()
        return when {
            cleaned.isNotEmpty() && cleaned.contains('.') -> cleaned
            cleaned.isNotEmpty() -> "$cleaned.md"
            else -> "Shared document.md"
        }
    }

    /** Turns a github.com/.../blob/... page link into its raw Markdown URL. */
    private fun githubRawUrl(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        if (!uri.host.equals("github.com", ignoreCase = true)) return null
        val segments = uri.pathSegments.filter { it.isNotEmpty() }
        if (segments.size < 5 || segments[2] != "blob") return null
        val owner = segments[0]
        val repo = segments[1]
        val branch = segments[3]
        val path = segments.drop(4).joinToString("/") { Uri.encode(it) }
        return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
    }

    private fun friendlyError(e: Exception): String = when (e) {
        is FileNotFoundException, is SecurityException ->
            "That file is no longer available. It may have been moved or deleted."
        is IOException -> e.message?.takeIf { it.isNotBlank() } ?: "Couldn't open that file."
        else -> "Something went wrong opening that file."
    }

    // ----------------------------------------------------------------- intents

    @Suppress("DEPRECATION")
    private fun streamExtra(intent: Intent): Uri? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
    }

    @Suppress("DEPRECATION")
    private fun streamListExtra(intent: Intent): List<Uri>? {
        return if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
        }
    }

    private fun clipDataUri(intent: Intent): Uri? {
        val clip = intent.clipData ?: return null
        if (clip.itemCount <= 0) return null
        return runCatching { clip.getItemAt(0).uri }.getOrNull()
    }

    private companion object {
        const val MAX_BYTES = 8 * 1024 * 1024
        const val MAX_REDIRECTS = 5
        const val WELCOME_ASSET = "welcome.md"
    }
}
