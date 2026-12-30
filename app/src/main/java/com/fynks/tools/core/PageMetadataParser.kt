package com.fynks.tools.core

import org.jsoup.Jsoup

/** Extracts the small set of page metadata used by linked cards. */
object PageMetadataParser {
    fun parse(html: String, baseUrl: String): LinkMetadata {
        val document = Jsoup.parse(html, baseUrl)
        val title = meta(document, "og:title", "twitter:title")
            ?: document.title().trim().takeIf { it.isNotEmpty() }
        val description = meta(document, "og:description", "twitter:description", "description")

        return LinkMetadata(
            title = clean(title, 160),
            description = clean(description, 300)
        )
    }

    private fun meta(document: org.jsoup.nodes.Document, vararg keys: String): String? {
        val elements = document.select("meta[property], meta[name]")
        keys.forEach { wanted ->
            elements.firstOrNull { element ->
                val key = element.attr("property").ifBlank { element.attr("name") }
                key.equals(wanted, ignoreCase = true) && element.attr("content").isNotBlank()
            }?.let { return it.attr("content").trim() }
        }
        return null
    }

    private fun clean(value: String?, maxLength: Int): String? {
        if (value.isNullOrBlank()) return null
        // Meta content is already entity-decoded by the outer parse; only
        // values that actually contain markup need the extra strip pass.
        val stripped = if (value.contains('<')) Jsoup.parse(value).text() else value
        val text = stripped.replace(WHITESPACE, " ").trim()
        val taken = text.take(maxLength)
        // Drop a dangling high surrogate split by the cap.
        val trimmed = if (taken.isNotEmpty() && taken.last().isHighSurrogate()) taken.dropLast(1) else taken
        return trimmed.takeIf { it.isNotEmpty() }
    }

    private val WHITESPACE = Regex("\\s+")
}
