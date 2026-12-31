package com.fynks.tools.core

import java.util.Locale

/** Where a piece of shared text should land in Tools. */
enum class ShareDestination {
    /** Open the text itself as a Markdown document. */
    READER_TEXT,

    /** Save the URL as a link (linked behaviour). */
    LINK
}

/**
 * Decides what shared plain text means in the merged app. URLs always go
 * to Links. The reader only opens local files and shared text, never URLs.
 * The rules are explicit and tested:
 *
 * 1. A single URL (no whitespace) is always a saved link, even a `.md` one.
 * 2. Short text wrapping a URL, a title line, little after the URL, no
 *    Markdown structure, is a link share ("Title\nhttps://…").
 * 3. Everything else, Markdown source, notes that argue after their
 *    links, opens as a readable document.
 *
 * File shares never reach this object: a streamed file always opens in the
 * reader.
 */
object ShareRouter {

    fun classify(text: String): ShareDestination {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ShareDestination.READER_TEXT

        if (isSingleUrl(trimmed)) return ShareDestination.LINK

        val url = LinkCanonicalizer.extractUrl(trimmed) ?: return ShareDestination.READER_TEXT
        if (looksLikeMarkdown(trimmed)) return ShareDestination.READER_TEXT

        val nonBlankLines = trimmed.lines().filter { it.isNotBlank() }
        val urlLine = nonBlankLines.indexOfFirst { LinkCanonicalizer.extractUrl(it) != null }
        val afterUrl = trimmed.substring(trimmed.indexOf(url) + url.length).trim()
        // A link share is a title (and at most a word or two) around the URL:
        // "Title\nhttps://…", "Title\n\nhttps://…", "Read this: https://…".
        // A note argues after its links, so substantial text after the URL means document.
        val shortShare = nonBlankLines.size <= 3 && urlLine in 0..1 && afterUrl.length <= MAX_AFTER_URL_CHARS
        return if (shortShare) ShareDestination.LINK else ShareDestination.READER_TEXT
    }

    /**
     * Builds a link draft from shared plain text, or null when [text] should
     * open as a document. Shared by the headless share handler and the main
     * activity so both agree on what counts as a saved link.
     */
    fun draftFromShare(text: String?, explicitTitle: String? = null): LinkDraft? {
        if (text.isNullOrEmpty() || classify(text) != ShareDestination.LINK) return null
        return LinkCanonicalizer.fromShared(text, explicitTitle)
    }

    fun isSingleUrl(text: String): Boolean {
        if (text.isEmpty() || text.any { it.isWhitespace() }) return false
        val lower = text.lowercase(Locale.ROOT)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        return LinkCanonicalizer.normalize(text) != null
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
                (t.startsWith("|") && t.indexOf('|', 1) != -1)
        }
    }
}
