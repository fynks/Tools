package com.fynks.tools.core

import java.net.URI
import java.util.Locale

/** Where a piece of shared text should land in Tools. */
enum class ShareDestination {
    /** Fetch the URL as a Markdown document (Md behaviour). */
    READER_URL,

    /** Open the text itself as a Markdown document (Md behaviour). */
    READER_TEXT,

    /** Save the URL as a link (linked behaviour). */
    LINK
}

/**
 * Decides what shared plain text means in the merged app. Md opened any
 * shared https link as a document; linked saved any shared link. One app
 * cannot do both for the same share, so the rules are explicit and tested:
 *
 * 1. A single URL (no whitespace) is a document when it looks like Markdown
 *    ([isMarkdownUrl]), otherwise it is a saved link.
 * 2. Text that wraps a URL in at most three lines, with no Markdown
 *    structure, is a link share ("Title\nhttps://…").
 * 3. Everything else — long notes, Markdown source, prose containing a
 *    link — opens as a readable document.
 *
 * File shares never reach this object: a streamed file always opens in the
 * reader.
 */
object ShareRouter {

    fun classify(text: String): ShareDestination {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ShareDestination.READER_TEXT

        if (isSingleUrl(trimmed)) {
            return if (isMarkdownUrl(trimmed)) {
                ShareDestination.READER_URL
            } else {
                ShareDestination.LINK
            }
        }

        LinkCanonicalizer.extractUrl(trimmed) ?: return ShareDestination.READER_TEXT
        if (looksLikeMarkdown(trimmed)) return ShareDestination.READER_TEXT

        val lines = trimmed.lines()
        val urlLine = lines.indexOfFirst { LinkCanonicalizer.extractUrl(it) != null }
        // A link share is short ("Title\nhttps://…" or one line of prose
        // around the URL); a long note that happens to contain a link is a
        // document, however many lines it wraps to.
        val shortShare = lines.size <= 3 && urlLine in 0..1 && trimmed.length <= MAX_LINK_SHARE_CHARS
        return if (shortShare) ShareDestination.LINK else ShareDestination.READER_TEXT
    }

    fun isSingleUrl(text: String): Boolean {
        if (text.isEmpty() || text.any { it.isWhitespace() }) return false
        val lower = text.lowercase(Locale.ROOT)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        return LinkCanonicalizer.normalize(text) != null
    }

    /**
     * True for URLs a Markdown reader should fetch: a `.md` / `.markdown` /
     * `.mdown` path (query allowed), or any raw.githubusercontent.com URL.
     * A github.com blob page for a Markdown file is covered by the suffix
     * test; the reader rewrites it to the raw URL when fetching.
     */
    fun isMarkdownUrl(rawUrl: String): Boolean {
        val uri = try {
            URI(rawUrl.trim())
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "http" && scheme != "https") return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        val path = uri.path?.lowercase(Locale.ROOT) ?: return false
        if (path.endsWith(".md") || path.endsWith(".markdown") || path.endsWith(".mdown")) {
            return true
        }
        return host == "raw.githubusercontent.com"
    }

    /** Above this, shared text is a note to read, not a link to save. */
    private const val MAX_LINK_SHARE_CHARS = 240

    /** Cheap structural test for Markdown source (not prose with a link). */
    fun looksLikeMarkdown(text: String): Boolean {
        if (text.contains("```")) return true
        if (text.contains("](")) return true
        return text.lineSequence().any { line ->
            val t = line.trimStart()
            t.startsWith("# ") || t.startsWith("## ") || t.startsWith("> ") ||
                t.startsWith("- [ ]") || t.startsWith("- [x]", ignoreCase = true) ||
                (t.startsWith("|") && t.contains('|'))
        }
    }
}
