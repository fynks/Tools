package com.fynks.tools.core

import org.jsoup.Jsoup

/**
 * Pulls saveable links out of an HTML file: browser bookmark exports,
 * Tools' own HTML export, or any page saved/shaped as a file.
 *
 * Only `<a href>` anchors count. Stylesheet `<link>` URLs, scripts and
 * images are not links a reader saved on purpose, so they are ignored.
 * Hrefs are entity-decoded by the parser (`&amp;` becomes `&`), resolved
 * against [baseUrl] when one is known, and kept only when they are valid
 * http/https URLs ([LinkCanonicalizer]). Duplicates collapse by canonical
 * URL, keeping the first title seen — which also makes Tools' export
 * (anchors plus a textarea of the same URLs) import exactly once.
 */
object HtmlLinkExtractor {

    fun extract(html: String, baseUrl: String = ""): List<LinkDraft> {
        if (html.isBlank()) return emptyList()
        val document = Jsoup.parse(html, baseUrl)
        val drafts = LinkedHashMap<String, LinkDraft>()
        document.select("a[href]").forEach { anchor ->
            val href = anchor.attr("href").trim()
            if (href.isEmpty() || href.startsWith("#")) return@forEach
            val candidate = if (baseUrl.isNotBlank()) {
                anchor.absUrl("href").takeIf { it.isNotBlank() } ?: href
            } else {
                href
            }
            val canonical = LinkCanonicalizer.normalize(candidate) ?: return@forEach
            if (drafts.containsKey(canonical)) return@forEach
            val title = cleanTitle(anchor.text())
                ?: cleanTitle(anchor.attr("title"))
                ?: LinkCanonicalizer.titleFor(candidate)
            drafts[canonical] = LinkDraft(url = candidate, title = title.take(120))
        }
        return drafts.values.toList()
    }

    private val WHITESPACE = Regex("\\s+")

    private fun cleanTitle(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val collapsed = raw.replace(WHITESPACE, " ").trim()
        if (collapsed.isEmpty()) return null
        val taken = collapsed.take(120)
        // Drop a dangling high surrogate split by the cap.
        val trimmed = if (taken.isNotEmpty() && taken.last().isHighSurrogate()) taken.dropLast(1) else taken
        return trimmed.takeIf { it.isNotEmpty() }
    }
}
