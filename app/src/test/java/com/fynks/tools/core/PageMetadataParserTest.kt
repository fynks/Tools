package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PageMetadataParserTest {
    @Test
    fun readsOpenGraphTitle() {
        val html = """
            <html><head>
              <meta content="A &amp; B" property="og:title">
              <meta property="og:description" content="A useful description">
            </head><body></body></html>
        """.trimIndent()

        val metadata = PageMetadataParser.parse(html, "https://example.com/articles/one")

        assertEquals("A & B", metadata.title)
    }

    @Test
    fun fallsBackToDocumentTitle() {
        val html = "<html><head><title>Example page</title>" +
            "<meta name=\"description\" content=\"Page description\"></head></html>"

        val metadata = PageMetadataParser.parse(html, "https://example.com/page")

        assertEquals("Example page", metadata.title)
    }

    @Test
    fun prefersOpenGraphOverTwitterEvenWhenDocumentOrderIsReversed() {
        val html = "<meta name=\"twitter:title\" content=\"Twitter title\">" +
            "<meta property=\"og:title\" content=\"Open Graph title\">"

        val metadata = PageMetadataParser.parse(html, "https://example.com/page")

        assertEquals("Open Graph title", metadata.title)
    }
}
