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
 * 2. Short text wrapping a URL — a title line, little after the URL, no
 *    Markdown structure — is a link share ("Title\nhttps://…").
 * 3. Everything else — Markdown source, notes that argue after their
 *    links — opens as a readable document.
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

        val url = LinkCanonicalizer.extractUrl(trimmed) ?: return ShareDestination.READER_TEXT
        if (looksLikeMarkdown(trimmed)) return ShareDestination.READER_TEXT

        val lines = trimmed.lines()
        val urlLine = lines.indexOfFirst { LinkCanonicalizer.extractUrl(it) != null }
        val afterUrl = trimmed.substring(trimmed.indexOf(url) + url.length).trim()
        // A link share is a title (and at most a word or two) around the URL:
        // "Title\nhttps://…", "Read this: https://…". A note argues after its
        // links, so substantial text after the URL means document.
        val shortShare = lines.size <= 3 && urlLine in 0..1 && afterUrl.length <= MAX_AFTER_URL_CHARS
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

    /** Text after the URL beyond this reads as a note, not a link share. */
    private const val MAX_AFTER_URL_CHARS = 40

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
