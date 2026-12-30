package com.fynks.tools.core

import org.commonmark.Extension
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser

/**
 * Converts Markdown source into the app's own [Block] model using
 * CommonMark (with the GFM tables / strikethrough / task-list extensions).
 *
 * The conversion runs off the main thread and is defensive about deeply
 * nested input: nesting beyond [MAX_DEPTH] collapses to plain text instead
 * of risking a stack overflow on hostile files.
 */
object MarkdownConverter {

    private const val MAX_DEPTH = 32

    private val parser: Parser = Parser.builder()
        .extensions(
            listOf<Extension>(
                TablesExtension.create(),
                StrikethroughExtension.create(),
                TaskListItemsExtension.create()
            )
        )
        .build()

    /**
     * @param imageResolver maps a Markdown image destination to something the
     *   UI can load (https URL, file URI, content URI...). Applied to every
     *   image, inline or block-level.
     */
    fun convert(markdown: String, imageResolver: (String) -> String = { it }): List<Block> {
        val document = parser.parse(markdown)
        return convertChildren(document, 0, imageResolver)
    }

    // ------------------------------------------------------------------ blocks

    private fun convertChildren(parent: Node, depth: Int, resolve: (String) -> String): List<Block> {
        if (depth > MAX_DEPTH) {
            val text = collectText(parent).trim()
            return if (text.isEmpty()) emptyList() else listOf(Block.Paragraph(listOf(Inline.Text(text))))
        }
        val out = mutableListOf<Block>()
        for (child in parent.childList()) {
            out.addAll(convertBlock(child, depth, resolve))
        }
        return out
    }

    private fun convertBlock(node: Node, depth: Int, resolve: (String) -> String): List<Block> = when (node) {
        is Heading -> listOf(Block.Heading(node.level.coerceIn(1, 6), inlineChildren(node, resolve)))
        is Paragraph -> {
            val inlines = inlineChildren(node, resolve)
            if (inlines.plainText().isBlank() && inlines.none { it.containsImage() }) {
                emptyList()
            } else {
                listOf(Block.Paragraph(inlines))
            }
        }
        is BlockQuote -> listOf(Block.Quote(convertChildren(node, depth + 1, resolve)))
        is ThematicBreak -> listOf(Block.ThematicBreak)
        is FencedCodeBlock -> listOf(
            Block.CodeBlock(
                language = node.info?.trim()?.split(WHITESPACE)?.firstOrNull()?.lowercase() ?: "",
                text = trimTrailingNewlines(node.literal)
            )
        )
        is IndentedCodeBlock -> listOf(Block.CodeBlock("", trimTrailingNewlines(node.literal)))
        is BulletList -> listOf(listBlock(node, ordered = false, start = 1, depth, resolve))
        is OrderedList -> listOf(
            listBlock(node, ordered = true, start = node.startNumber.coerceAtLeast(1), depth, resolve)
        )
        is TableBlock -> tableBlock(node, resolve)
        is HtmlBlock -> htmlBlocks(node.literal ?: "", resolve)
        is ListItem -> convertChildren(node, depth + 1, resolve)
        else -> convertChildren(node, depth + 1, resolve)
    }

    private fun listBlock(
        listNode: Node,
        ordered: Boolean,
        start: Int,
        depth: Int,
        resolve: (String) -> String
    ): Block.ListBlock {
        val items = listNode.childList().filterIsInstance<ListItem>().map { item ->
            val children = item.childList()
            val marker = children.filterIsInstance<TaskListItemMarker>().firstOrNull()
            val blocks = children
                .filter { it !is TaskListItemMarker }
                .flatMap { convertBlock(it, depth + 1, resolve) }
            ListItemData(checked = marker?.isChecked, blocks = blocks)
        }
        return Block.ListBlock(ordered = ordered, start = start, items = items)
    }

    private fun tableBlock(node: TableBlock, resolve: (String) -> String): List<Block> {
        // Each cell: (inline content, isHeader)
        val rawRows = mutableListOf<List<Pair<List<Inline>, Boolean>>>()
        for (section in node.childList()) {
            val rows: List<Node> = when (section) {
                is TableHead, is TableBody -> section.childList().filterIsInstance<TableRow>()
                is TableRow -> listOf(section)
                else -> emptyList()
            }
            for (row in rows) {
                val cells = row.childList().filterIsInstance<TableCell>()
                    .map { cell -> inlineChildren(cell, resolve) to cell.isHeader }
                if (cells.isNotEmpty()) rawRows += cells
            }
        }
        if (rawRows.isEmpty()) return emptyList()

        val firstRow = rawRows.first()
        val hasHeader = firstRow.all { it.second }
        val headerCells = if (hasHeader) firstRow.map { it.first } else emptyList()
        val bodyRows = (if (hasHeader) rawRows.drop(1) else rawRows).map { row -> row.map { it.first } }
        return listOf(Block.Table(headers = headerCells, rows = bodyRows))
    }

    private fun htmlBlocks(html: String, resolve: (String) -> String): List<Block> {
        val out = mutableListOf<Block>()
        for (match in IMG_TAG.findAll(html)) {
            val tag = match.value
            val src = IMG_SRC.find(tag)?.groupValues?.get(1)?.replace("&amp;", "&")
            if (!src.isNullOrBlank()) {
                val alt = IMG_ALT.find(tag)?.groupValues?.get(1) ?: ""
                out += Block.ImageBlock(resolve(src), alt.trim(), null)
            }
        }
        val text = stripHtml(html)
        if (text.isNotBlank()) {
            out += Block.Paragraph(listOf(Inline.Text(text)))
        }
        return out
    }

    // ------------------------------------------------------------------ inline

    private fun inlineChildren(parent: Node, resolve: (String) -> String): List<Inline> =
        parent.childList().flatMap { inlineNode(it, resolve) }

    private fun inlineNode(node: Node, resolve: (String) -> String): List<Inline> = when (node) {
        is Text -> listOf(Inline.Text(node.literal ?: ""))
        is StrongEmphasis -> listOf(Inline.Strong(inlineChildren(node, resolve)))
        is Emphasis -> listOf(Inline.Emphasis(inlineChildren(node, resolve)))
        is Strikethrough -> listOf(Inline.Strike(inlineChildren(node, resolve)))
        is Code -> listOf(Inline.Code(node.literal ?: ""))
        is Link -> listOf(Inline.Link(node.destination, node.title, inlineChildren(node, resolve)))
        is Image -> listOf(
            Inline.Image(
                src = resolve(node.destination ?: ""),
                alt = collectText(node).trim(),
                title = node.title
            )
        )
        is SoftLineBreak -> listOf(Inline.Break(hard = false))
        is HardLineBreak -> listOf(Inline.Break(hard = true))
        is HtmlInline -> htmlInline(node.literal ?: "", resolve)
        is TaskListItemMarker -> listOf(Inline.Empty)
        else -> inlineChildren(node, resolve)
    }

    private fun htmlInline(html: String, resolve: (String) -> String): List<Inline> {
        val lower = html.lowercase()
        if (lower.contains("<img")) {
            val src = IMG_SRC.find(html)?.groupValues?.get(1)?.replace("&amp;", "&")
            if (!src.isNullOrBlank()) {
                val alt = IMG_ALT.find(html)?.groupValues?.get(1) ?: ""
                return listOf(Inline.Image(resolve(src), alt.trim(), null))
            }
            return listOf(Inline.Empty)
        }
        if (lower.contains("<br")) return listOf(Inline.Break(hard = true))
        // Other tags (<b>, <i>, <code> wrappers...) are dropped: their inner
        // text arrives as its own nodes around them.
        return listOf(Inline.Empty)
    }

    // ----------------------------------------------------------------- helpers

    private fun Node.childList(): List<Node> {
        val out = mutableListOf<Node>()
        var child = firstChild
        while (child != null) {
            out += child
            child = child.next
        }
        return out
    }

    private fun collectText(node: Node): String = buildString {
        fun walk(n: Node) {
            when (n) {
                is Text -> append(n.literal ?: "")
                is Code -> append(n.literal ?: "")
                else -> {
                    var child = n.firstChild
                    while (child != null) {
                        walk(child)
                        child = child.next
                    }
                }
            }
        }
        walk(node)
    }

    private fun trimTrailingNewlines(text: String?): String =
        (text ?: "").trimEnd('\n', '\r')

    private fun stripHtml(html: String): String {
        var text = IMG_TAG.replace(html, " ")
        text = text.replace(BR_TAG, "\n")
        text = text.replace(BLOCK_CLOSE_TAG, "\n")
        text = text.replace(ANY_TAG, "")
        text = decodeEntities(text)
        return text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    private fun decodeEntities(text: String): String {
        if (!text.contains('&')) return text
        return text
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
    }

    private val WHITESPACE = Regex("\\s+")
    private val BR_TAG = Regex("(?i)<br[^>]*>")
    private val BLOCK_CLOSE_TAG = Regex("(?i)</(p|div|li|tr|h[1-6])>")
    private val ANY_TAG = Regex("<[^>]+>")
    private val IMG_TAG = Regex("(?i)<img\\b[^>]*>")
    private val IMG_SRC = Regex("(?i)src\\s*=\\s*[\"']([^\"']+)[\"']")
    private val IMG_ALT = Regex("(?i)alt\\s*=\\s*[\"']([^\"']*)[\"']")
}
