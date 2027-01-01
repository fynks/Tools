package com.fynks.tools.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyJsonTest {

    @Test
    fun `links keep their ids, timestamps and canonical urls`() {
        val raw = """
            [
              {"id":"a1","url":"https://example.com/x","title":"X",
               "canonical":"https://example.com/x","created":100,"metadataFetched":7}
            ]
        """.trimIndent()

        val links = LegacyJson.parseLinks(raw)!!

        assertEquals(1, links.size)
        assertEquals("a1", links[0].id)
        assertEquals("https://example.com/x", links[0].canonicalUrl)
        assertEquals(100L, links[0].createdAt)
        assertEquals(7L, links[0].metadataFetchedAt)
    }

    @Test
    fun `malformed link entries are skipped, not fatal`() {
        val raw = """[{"title":"no url"}, 42, {"id":"b","url":"https://ok.test","canonical":"https://ok.test"}]"""

        val links = LegacyJson.parseLinks(raw)!!

        assertEquals(listOf("b"), links.map { it.id })
    }

    @Test
    fun `text that is not a json array is reported as unreadable`() {
        assertNull(LegacyJson.parseLinks("not json"))
        assertNull(LegacyJson.parseRecents("{\"not\":\"an array\"}"))
    }

    @Test
    fun `recents read the legacy field names`() {
        val raw = """[{"name":"Notes.md","path":"/data/imported/notes.md","uri":"content://x","size":12,"opened":999}]"""

        val recents = LegacyJson.parseRecents(raw)!!

        assertEquals(1, recents.size)
        assertEquals("Notes.md", recents[0].name)
        assertEquals("/data/imported/notes.md", recents[0].path)
        assertEquals("content://x", recents[0].originalUri)
        assertEquals(12L, recents[0].sizeBytes)
        assertEquals(999L, recents[0].lastOpened)
    }

    @Test
    fun `recents without a path are dropped and an empty uri becomes null`() {
        val raw = """[{"path":""},{"path":"/a.md","uri":""}]"""

        val recents = LegacyJson.parseRecents(raw)!!

        assertEquals(1, recents.size)
        assertTrue(recents[0].originalUri == null)
        assertEquals("Markdown file", recents[0].name)
    }
}
