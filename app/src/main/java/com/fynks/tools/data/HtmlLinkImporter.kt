package com.fynks.tools.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.fynks.tools.core.HtmlLinkExtractor
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.LinkDraft
import com.fynks.tools.core.TextDecoding
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale

/**
 * Reads HTML files (picked in the Links tab, shared, or opened) and turns
 * them into link drafts via [HtmlLinkExtractor]. Blocking: call from a
 * background dispatcher. Reads are bounded, like reader documents.
 */
class HtmlLinkImporter(context: Context) {
    private val appContext = context.applicationContext

    /** Drafts from one file, deduplicated by canonical URL within the file. */
    fun readDrafts(uri: Uri): List<LinkDraft> {
        val html = TextDecoding.decode(readLimited(openStream(uri)))
        return HtmlLinkExtractor.extract(html)
    }

    /** Drafts from several files (a multi-file share), deduplicated across all of them. */
    fun readDrafts(uris: List<Uri>): List<LinkDraft> {
        val byCanonical = LinkedHashMap<String, LinkDraft>()
        uris.forEach { uri ->
            HtmlLinkExtractor.extract(TextDecoding.decode(readLimited(openStream(uri)))).forEach { draft ->
                val canonical = LinkCanonicalizer.normalize(draft.url)
                if (canonical != null && !byCanonical.containsKey(canonical)) {
                    byCanonical[canonical] = draft
                }
            }
        }
        return byCanonical.values.toList()
    }

    /** Best-effort picker/share display name for a file Uri. */
    fun displayName(uri: Uri): String {
        runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0) cursor.getString(index)?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "HTML file"
    }

    private fun openStream(uri: Uri): InputStream {
        try {
            return appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("Couldn't open that file.")
        } catch (e: SecurityException) {
            // Only fall back for explicit file:// URIs outside the app's private data directory.
            if (!uri.scheme.equals("file", ignoreCase = true)) throw e
            val path = uri.path ?: throw e
            val target = File(path).canonicalFile
            val privateRoot = appContext.dataDir.canonicalPath + File.separator
            if (target.path == appContext.dataDir.canonicalPath || target.path.startsWith(privateRoot)) {
                throw SecurityException("Refusing to read app-private path")
            }
            return FileInputStream(target)
        }
    }

    private fun readLimited(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        input.use {
            while (true) {
                val read = it.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_BYTES) {
                    throw IOException("That HTML file is too large to import.")
                }
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray()
    }

    private companion object {
        const val MAX_BYTES = 16 * 1024 * 1024
    }
}

/**
 * Shared by the activities that can receive an HTML file: which Uris a
 * share/view intent carries, and whether one of them is an HTML file
 * (by MIME type, or by an `.html`/`.htm` path — some senders share files
 * as `text/plain` or a wildcard type, with only the stream saying what it is).
 */
object HtmlShareIntents {

    @Suppress("DEPRECATION")
    fun streamUris(intent: Intent): List<Uri> {
        val list = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
        }
        if (!list.isNullOrEmpty()) return list
        val single = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
        }
        if (single != null) return listOf(single)
        intent.data?.let { return listOf(it) }
        val clip = intent.clipData
        if (clip != null && clip.itemCount > 0) {
            return (0 until clip.itemCount).mapNotNull { index ->
                runCatching { clip.getItemAt(index).uri }.getOrNull()
            }
        }
        return emptyList()
    }

    fun isHtmlFile(intent: Intent, uri: Uri): Boolean {
        val type = intent.type?.lowercase(Locale.ROOT)
        if (type == "text/html" || type == "application/xhtml+xml") return true
        val path = uri.path?.lowercase(Locale.ROOT) ?: return false
        return path.endsWith(".html") || path.endsWith(".htm")
    }
}
