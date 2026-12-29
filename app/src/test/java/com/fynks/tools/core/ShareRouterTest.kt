package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareRouterTest {

    @Test
    fun `single markdown urls open as documents`() {
        assertEquals(
            ShareDestination.READER_URL,
            ShareRouter.classify("https://raw.githubusercontent.com/fynks/Md/main/README.md")
        )
        assertEquals(
            ShareDestination.READER_URL,
            ShareRouter.classify("https://github.com/fynks/Md/blob/main/README.md")
        )
        assertEquals(
            ShareDestination.READER_URL,
            ShareRouter.classify("https://example.com/notes/guide.markdown?x=1")
        )
    }

    @Test
    fun `single web urls save as links`() {
        assertEquals(
            ShareDestination.LINK,
            ShareRouter.classify("https://example.com/article")
        )
        assertEquals(
            ShareDestination.LINK,
            ShareRouter.classify("http://www.example.com/story?id=3")
        )
    }

    @Test
    fun `title plus url shares save as links`() {
        assertEquals(
            ShareDestination.LINK,
            ShareRouter.classify("Example article\nhttps://example.com/article")
        )
    }

    @Test
    fun `markdown text opens as a document`() {
        val markdown = "# Release notes\n\n- [x] Ship it\n\nSee [docs](https://example.com/docs)."
        assertEquals(ShareDestination.READER_TEXT, ShareRouter.classify(markdown))
    }

    @Test
    fun `long prose with a link opens as a document`() {
        val prose = "I read this yesterday and thought of you. It explains the whole thing " +
            "better than I could: https://example.com/long-story and then keeps going " +
            "for several more sentences after the link ends here."
        assertEquals(ShareDestination.READER_TEXT, ShareRouter.classify(prose))
    }

    @Test
    fun `plain text without a url opens as a document`() {
        assertEquals(
            ShareDestination.READER_TEXT,
            ShareRouter.classify("just a note\nsecond line")
        )
    }

    @Test
    fun `markdown url detection`() {
        assertTrue(ShareRouter.isMarkdownUrl("https://example.com/a/b.md"))
        assertTrue(ShareRouter.isMarkdownUrl("https://raw.githubusercontent.com/a/b/c"))
        assertFalse(ShareRouter.isMarkdownUrl("https://example.com/a/b.html"))
        assertFalse(ShareRouter.isMarkdownUrl("not a url"))
    }

    @Test
    fun `single url detection rejects text with spaces`() {
        assertTrue(ShareRouter.isSingleUrl("https://example.com/a"))
        assertFalse(ShareRouter.isSingleUrl("see https://example.com/a"))
        assertFalse(ShareRouter.isSingleUrl("just text"))
    }
}
