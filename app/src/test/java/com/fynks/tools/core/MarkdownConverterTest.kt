package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownConverterTest {

    private fun blocksOf(markdown: String): List<Block> = MarkdownConverter.convert(markdown)

    private fun firstParagraph(markdown: String): List<Inline> =
        (blocksOf(markdown).first() as Block.Paragraph).inlines

    @Test
    fun `headings carry their level and inline styling`() {
        val heading = blocksOf("## Hello **world**").first() as Block.Heading
        assertEquals(2, heading.level)
        assertEquals("Hello world", heading.inlines.plainText())
        assertTrue(heading.inlines.any { it is Inline.Strong })
    }

    @Test
    fun `fenced code keeps language and content`() {
        val code = blocksOf("```kotlin\nval answer = 42\n```").first() as Block.CodeBlock
        assertEquals("kotlin", code.language)
        assertEquals("val answer = 42", code.text)
    }

    @Test
    fun `gfm table separates header and rows`() {
        val markdown = """
            | Name | Reads |
            | --- | --- |
            | notes | fast |
            | readme | faster |
        """.trimIndent()
        val table = blocksOf(markdown).first() as Block.Table
        assertEquals(2, table.headers.size)
        assertEquals("Name", table.headers[0].plainText())
        assertEquals(2, table.rows.size)
        assertEquals("readme", table.rows[1][0].plainText())
    }

    @Test
    fun `task list items expose their checked state`() {
        val list = blocksOf("- [x] done\n- [ ] todo\n- plain").first() as Block.ListBlock
        assertEquals(listOf(true, false, null), list.items.map { it.checked })
    }

    @Test
    fun `ordered list keeps its start number`() {
        val list = blocksOf("3. third\n4. fourth").first() as Block.ListBlock
        assertTrue(list.ordered)
        assertEquals(3, list.start)
    }

    @Test
    fun `strikethrough and inline code survive conversion`() {
        val inlines = firstParagraph("A ~~gone~~ and `code` here")
        assertTrue(inlines.any { it is Inline.Strike })
        assertTrue(inlines.any { it is Inline.Code })
    }

    @Test
    fun `blockquote and thematic break are preserved`() {
        val blocks = blocksOf("> quoted words\n\n---")
        assertTrue(blocks[0] is Block.Quote)
        assertTrue(blocks[1] is Block.ThematicBreak)
    }

    @Test
    fun `image destinations pass through the resolver`() {
        val inlines = MarkdownConverter.convert(
            markdown = "![diagram](pics/flow.png)",
            imageResolver = { "resolved:$it" }
        ).first().let { (it as Block.Paragraph).inlines }
        val image = inlines.filterIsInstance<Inline.Image>().firstOrNull()
        assertNotNull(image)
        assertEquals("resolved:pics/flow.png", image?.src)
        assertEquals("diagram", image?.alt)
    }

    @Test
    fun `links keep destination and children`() {
        val inlines = firstParagraph("See [the guide](https://example.com/guide)")
        val link = inlines.filterIsInstance<Inline.Link>().firstOrNull()
        assertNotNull(link)
        assertEquals("https://example.com/guide", link?.destination)
        assertEquals("the guide", link?.children?.plainText())
    }

    @Test
    fun `html image tags become image blocks`() {
        val blocks = blocksOf("<p><img src=\"https://example.com/a.png\" alt=\"A picture\"></p>")
        val image = blocks.filterIsInstance<Block.ImageBlock>().firstOrNull()
        assertNotNull(image)
        assertEquals("https://example.com/a.png", image?.src)
        assertEquals("A picture", image?.alt)
    }

    @Test
    fun `deeply nested quotes do not overflow`() {
        val markdown = "> ".repeat(200) + "deep"
        val blocks = blocksOf(markdown)
        assertTrue(blocks.isNotEmpty())
    }

    @Test
    fun `utf8 bom is stripped`() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "# Title".toByteArray(Charsets.UTF_8)
        assertEquals("# Title", TextDecoding.decode(bytes))
    }

    @Test
    fun `utf16le bom is honoured`() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "Hi".toByteArray(Charsets.UTF_16LE)
        assertEquals("Hi", TextDecoding.decode(bytes))
    }
}
