package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlLinkExtractorTest {

    @Test
    fun extractsAnchorsWithTitlesAndDecodesEntities() {
        val html = """
            <html><body>
              <a href="https://example.com/a?x=1&amp;y=2">First &amp; title</a>
              <a href="https://example.net/second">Second</a>
            </body></html>
        """.trimIndent()
        val drafts = HtmlLinkExtractor.extract(html)
        assertEquals(2, drafts.size)
        assertEquals("https://example.com/a?x=1&y=2", drafts[0].url)
        assertEquals("First & title", drafts[0].title)
        assertEquals("https://example.net/second", drafts[1].url)
        assertEquals("Second", drafts[1].title)
    }

    @Test
    fun skipsNonHttpAndFragmentHrefs() {
        val html = """
            <a href="javascript:void(0)">JS</a>
            <a href="mailto:a@example.com">Mail</a>
            <a href="tel:+123">Call</a>
            <a href="#section">Anchor</a>
            <a href="data:text/html;base64,SGk=">Data</a>
            <a href="ftp://example.com/file">FTP</a>
            <a href="https://example.com/kept">Kept</a>
        """.trimIndent()
        val drafts = HtmlLinkExtractor.extract(html)
        assertEquals(listOf("https://example.com/kept"), drafts.map { it.url })
    }

    @Test
    fun dedupesByCanonicalUrlKeepingFirstTitle() {
        val html = """
            <a href="https://example.com/article">Original title</a>
            <a href="HTTPS://EXAMPLE.COM:443/article">Duplicate title</a>
            <a href="https://example.com/article">Third title</a>
        """.trimIndent()
        val drafts = HtmlLinkExtractor.extract(html)
        assertEquals(1, drafts.size)
        assertEquals("Original title", drafts[0].title)
    }

    @Test
    fun ignoresLinkStylesheetsScriptsAndImages() {
        val html = """
            <html><head>
              <link rel="stylesheet" href="https://example.com/style.css">
              <script src="https://example.com/app.js"></script>
            </head><body>
              <img src="https://example.com/pic.png" alt="pic">
              <a href="https://example.com/page">Page</a>
            </body></html>
        """.trimIndent()
        val drafts = HtmlLinkExtractor.extract(html)
        assertEquals(listOf("https://example.com/page"), drafts.map { it.url })
    }

    @Test
    fun fallsBackToTitleAttributeThenUrlTitle() {
        val html = """
            <a href="https://example.com/from-attr" title="Attr title"></a>
            <a href="https://example.org/my-article">   </a>
        """.trimIndent()
        val drafts = HtmlLinkExtractor.extract(html)
        assertEquals("Attr title", drafts[0].title)
        assertEquals("my article", drafts[1].title)
    }

    @Test
    fun flattensNestedMarkupInAnchorText() {
        val html = """<a href="https://example.com/x">Read <b>this</b>  now</a>"""
        val drafts = HtmlLinkExtractor.extract(html)
        assertEquals("Read this now", drafts[0].title)
    }

    @Test
    fun resolvesRelativeHrefsAgainstBaseUrlOnly() {
        val html = """<a href="/posts/one">One</a><a href="posts/two">Two</a>"""
        val withoutBase = HtmlLinkExtractor.extract(html)
        assertTrue(withoutBase.isEmpty())
        val withBase = HtmlLinkExtractor.extract(html, "https://example.com/blog/")
        assertEquals(
            listOf("https://example.com/posts/one", "https://example.com/blog/posts/two"),
            withBase.map { it.url }
        )
    }

    @Test
    fun toolsExportImportRoundTripDedupesTextareaUrls() {
        val links = listOf(
            SavedLink("one", "https://example.com/?a=1&b=2", "A title", "https://example.com/?a=1&b=2", 0L),
            SavedLink("two", "https://example.net/path", "B title", "https://example.net/path", 0L)
        )
        val html = HtmlExporter.export(links, now = 0L)
        val drafts = HtmlLinkExtractor.extract(html)
        assertEquals(2, drafts.size)
        assertEquals("https://example.com/?a=1&b=2", drafts[0].url)
        assertEquals("A title", drafts[0].title)
        assertEquals("https://example.net/path", drafts[1].url)
    }

    @Test
    fun emptyHtmlYieldsNoDrafts() {
        assertTrue(HtmlLinkExtractor.extract("").isEmpty())
        assertTrue(HtmlLinkExtractor.extract("<p>No links here</p>").isEmpty())
    }
}
