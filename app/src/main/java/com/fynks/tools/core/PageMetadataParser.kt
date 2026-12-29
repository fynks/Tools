package com.fynks.tools.core

import org.jsoup.Jsoup
import java.net.URI

/** Extracts the small set of page metadata used by linked cards. */
object PageMetadataParser {
    fun parse(html: String, baseUrl: String): LinkMetadata {
        val document = Jsoup.parse(html, baseUrl)
        val title = meta(document, "og:title", "twitter:title")
            ?: document.title().trim().takeIf { it.isNotEmpty() }
        val description = meta(document, "og:description", "twitter:description", "description")
        val faviconUrl = sequenceOf(
            "link[rel~=icon]",
            "link[rel=apple-touch-icon]",
            "link[rel=apple-touch-icon-precomposed]"
        ).mapNotNull { selector ->
            document.select(selector).firstNotNullOfOrNull { element ->
                element.attr("href").trim().takeIf { it.isNotEmpty() }
            }
        }.mapNotNull { href -> resolveHttpUrl(baseUrl, href) }
            .firstOrNull()
            ?: resolveHttpUrl(baseUrl, "/favicon.ico")

        return LinkMetadata(
            title = clean(title, 160),
            description = clean(description, 300),
            faviconUrl = faviconUrl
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

    private fun resolveHttpUrl(baseUrl: String, value: String): String? {
        if (value.isBlank() || value.startsWith("data:", ignoreCase = true)) return null
        return try {
            val resolved = URI(baseUrl).resolve(value.trim()).toString()
            LinkCanonicalizer.normalize(resolved)
                ?.takeIf {
                    it.length <= 2048 &&
                        (it.startsWith("http://", ignoreCase = true) ||
                            it.startsWith("https://", ignoreCase = true))
                }
        } catch (_: Exception) {
            null
        }
    }

    private fun clean(value: String?, maxLength: Int): String? {
        if (value.isNullOrBlank()) return null
        val text = Jsoup.parse(value).text().replace(Regex("\\s+"), " ").trim()
        val taken = text.take(maxLength)
        // Drop a dangling high surrogate split by the cap.
        val trimmed = if (taken.isNotEmpty() && taken.last().isHighSurrogate()) taken.dropLast(1) else taken
        return trimmed.takeIf { it.isNotEmpty() }
    }
}
