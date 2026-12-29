package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PageMetadataParserTest {
    @Test
    fun readsOpenGraphMetadataAndResolvesRelativeFavicon() {
        val html = """
            <html><head>
              <meta content="A &amp; B" property="og:title">
              <meta property="og:description" content="A useful description">
              <link rel="icon" href="/icons/site.png">
            </head><body></body></html>
        """.trimIndent()

        val metadata = PageMetadataParser.parse(html, "https://example.com/articles/one")

        assertEquals("A & B", metadata.title)
        assertEquals("A useful description", metadata.description)
        assertEquals("https://example.com/icons/site.png", metadata.faviconUrl)
    }

    @Test
    fun fallsBackToDocumentTitleAndDefaultFavicon() {
        val html = "<html><head><title>Example page</title>" +
            "<meta name=\"description\" content=\"Page description\"></head></html>"

        val metadata = PageMetadataParser.parse(html, "https://example.com/page")

        assertEquals("Example page", metadata.title)
        assertEquals("Page description", metadata.description)
        assertEquals("https://example.com/favicon.ico", metadata.faviconUrl)
    }

    @Test
    fun prefersOpenGraphOverTwitterEvenWhenDocumentOrderIsReversed() {
        val html = "<meta name=\"twitter:title\" content=\"Twitter title\">" +
            "<meta property=\"og:title\" content=\"Open Graph title\">"

        val metadata = PageMetadataParser.parse(html, "https://example.com/page")

        assertEquals("Open Graph title", metadata.title)
    }

    @Test
    fun ignoresUnsafeFaviconHrefs() {
        val html = "<link rel=\"icon\" href=\"javascript:alert(1)\">" +
            "<link rel=\"icon\" href=\"data:image/png;base64,abc\">"

        val metadata = PageMetadataParser.parse(html, "https://example.com/page")

        assertEquals("https://example.com/favicon.ico", metadata.faviconUrl)
    }

    @Test
    fun supportsHttpPagesAndFavicons() {
        val html = "<link rel=\"shortcut icon\" href=\"http://example.com/favicon.png\">"

        val metadata = PageMetadataParser.parse(html, "http://example.com/page")

        assertEquals("http://example.com/favicon.png", metadata.faviconUrl)
    }
}
