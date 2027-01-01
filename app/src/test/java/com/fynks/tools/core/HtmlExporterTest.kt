package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlExporterTest {
    private val link = SavedLink(
        id = "one",
        url = "https://example.com/?a=1&b=2",
        title = "A <safe> title",
        canonicalUrl = "https://example.com/?a=1&b=2",
        createdAt = 0L
    )
    private val secondLink = link.copy(
        id = "two",
        url = "https://example.net/path",
        title = "Second link",
        canonicalUrl = "https://example.net/path"
    )

    @Test
    fun exportsClickableEscapedHtml() {
        val html = HtmlExporter.export(listOf(link), now = 0L)
        assertTrue(html.startsWith("<!doctype html>"))
        assertTrue(html.contains("href=\"https://example.com/?a=1&amp;b=2\""))
        assertTrue(html.contains("A &lt;safe&gt; title"))
        assertFalse(html.contains("<safe>"))
        assertTrue(html.contains("1 link"))
    }

    @Test
    fun exportsCopyableUrlListWithoutImages() {
        val html = HtmlExporter.export(listOf(link, secondLink), now = 0L)
        assertTrue(html.contains("<textarea id=\"links\""))
        assertTrue(
            html.contains(
                "https://example.com/?a=1&amp;b=2\nhttps://example.net/path"
            )
        )
        assertTrue(html.contains(">Copy all links</button>"))
        assertTrue(html.contains("navigator.clipboard.writeText(field.value)"))
        assertFalse(html.contains("<img"))
    }

    @Test
    fun urlListContainsOnlyOriginalUrls() {
        assertEquals(
            "https://example.com/?a=1&b=2\nhttps://example.net/path",
            HtmlExporter.urls(listOf(link, secondLink))
        )
    }

    @Test
    fun escapesTextareaContent() {
        val unsafe = link.copy(
            url = "https://example.com/</textarea><script>alert(1)</script>",
            canonicalUrl = "https://example.com/</textarea><script>alert(1)</script>"
        )
        val html = HtmlExporter.export(listOf(unsafe), now = 0L)
        assertFalse(html.contains("</textarea><script>alert(1)</script>"))
        assertTrue(
            html.contains(
                "&lt;/textarea&gt;&lt;script&gt;alert(1)&lt;/script&gt;"
            )
        )
    }

    @Test
    fun createsDatedFileNameWithTime() {
        val name = HtmlExporter.fileName(now = 0L)
        assertTrue(name.startsWith("tools-"))
        assertTrue(name.endsWith(".html"))
        // tools-yyyy-MM-dd-HHmmss.html — the time keeps same-day exports distinct.
        assertTrue(
            Regex("tools-\\d{4}-\\d{2}-\\d{2}-\\d{6}\\.html").matches(name)
        )
    }

    @Test
    fun fileNamesDifferAcrossExportsOnTheSameDay() {
        val morning = HtmlExporter.fileName(now = 0L)
        val anHourLater = HtmlExporter.fileName(now = 3_600_000L)
        assertFalse(morning == anHourLater)
    }
}
