package com.fynks.tools.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlExporterTest {

    @Test
    fun `escapes titles and urls in exported html`() {
        val link = SavedLink(
            id = "one",
            url = "https://example.com/?a=1&b=2",
            title = "A <safe> title",
            canonicalUrl = "https://example.com/?a=1&b=2",
            createdAt = 0L
        )
        val html = HtmlExporter.export(listOf(link), now = 0L)
        assertTrue(html.contains("href=\"https://example.com/?a=1&amp;b=2\""))
        assertTrue(html.contains("A &lt;safe&gt; title"))
        assertFalse(html.contains("<safe>"))

        val unsafe = link.copy(
            url = "https://example.com/</textarea><script>alert(1)</script>",
            canonicalUrl = "https://example.com/</textarea><script>alert(1)</script>"
        )
        val escaped = HtmlExporter.export(listOf(unsafe), now = 0L)
        assertFalse(escaped.contains("</textarea><script>alert(1)</script>"))
    }

    @Test
    fun `export file name includes the time`() {
        assertTrue(
            Regex("tools-\\d{4}-\\d{2}-\\d{2}-\\d{6}\\.html")
                .matches(HtmlExporter.fileName(now = 0L))
        )
        assertFalse(HtmlExporter.fileName(0L) == HtmlExporter.fileName(3_600_000L))
    }
}
