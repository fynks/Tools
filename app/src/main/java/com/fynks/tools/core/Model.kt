package com.fynks.tools.core

import androidx.compose.runtime.Immutable

/** Reading theme chosen by the user. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Persisted reading preferences. */
@Immutable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Body text size in sp, 15..23. */
    val fontSize: Int = 18
)

/** A recently opened document, stored as an imported copy on the device. */
@Immutable
data class RecentEntry(
    val name: String,
    val path: String,
    val originalUri: String?,
    val sizeBytes: Long,
    val lastOpened: Long
)

/**
 * The document model the UI renders. It is decoupled from the
 * parser's AST so the converter stays unit-testable on the JVM.
 */
sealed interface Block {
    data class Heading(val level: Int, val inlines: List<Inline>) : Block
    data class Paragraph(val inlines: List<Inline>) : Block
    data class CodeBlock(val language: String, val text: String) : Block
    data class Quote(val blocks: List<Block>) : Block
    data class ListBlock(
        val ordered: Boolean,
        val start: Int,
        val items: List<ListItemData>
    ) : Block

    data class Table(
        val headers: List<List<Inline>>,
        val rows: List<List<List<Inline>>>
    ) : Block

    data class ImageBlock(val src: String, val alt: String, val title: String?) : Block
    data object ThematicBreak : Block
}

data class ListItemData(val checked: Boolean?, val blocks: List<Block>)

sealed interface Inline {
    data class Text(val value: String) : Inline
    data class Strong(val children: List<Inline>) : Inline
    data class Emphasis(val children: List<Inline>) : Inline
    data class Strike(val children: List<Inline>) : Inline
    data class Code(val value: String) : Inline
    data class Link(val destination: String?, val title: String?, val children: List<Inline>) : Inline
    data class Image(val src: String, val alt: String, val title: String?) : Inline
    data class Break(val hard: Boolean) : Inline
    data object Empty : Inline
}

/** A fully loaded document ready to render. */
@Immutable
class LoadedDocument(
    val name: String,
    /** Path of the imported copy inside Md's storage, or null for transient text. */
    val path: String?,
    /** Uri the document originally arrived from, used to resolve sibling images. */
    val originalUri: String?,
    val source: String,
    val blocks: List<Block>,
    val sizeBytes: Long,
    val wordCount: Int
) {
    val headings: List<HeadingRef> = blocks.mapIndexedNotNull { index, block ->
        if (block is Block.Heading) {
            val title = block.inlines.plainText().trim()
            if (title.isNotEmpty()) HeadingRef(block.level, title, index) else null
        } else {
            null
        }
    }

    val readingMinutes: Int = maxOf(1, (wordCount + 199) / 200)
}

data class HeadingRef(val level: Int, val title: String, val blockIndex: Int)

fun Inline.plainText(): String = buildString {
    appendInlinePlain(this@plainText, this)
}

fun List<Inline>.plainText(): String {
    val out = StringBuilder()
    forEach { appendInlinePlain(it, out) }
    return out.toString()
}

private fun appendInlinePlain(inline: Inline, out: StringBuilder) {
    when (inline) {
        is Inline.Text -> out.append(inline.value)
        is Inline.Code -> out.append(inline.value)
        is Inline.Strong -> inline.children.forEach { appendInlinePlain(it, out) }
        is Inline.Emphasis -> inline.children.forEach { appendInlinePlain(it, out) }
        is Inline.Strike -> inline.children.forEach { appendInlinePlain(it, out) }
        is Inline.Link -> inline.children.forEach { appendInlinePlain(it, out) }
        is Inline.Image -> out.append(inline.alt)
        is Inline.Break -> out.append(if (inline.hard) '\n' else ' ')
        Inline.Empty -> Unit
    }
}

fun Block.plainText(): String = buildString { appendBlockPlain(this@plainText, this) }

private fun appendBlockPlain(block: Block, out: StringBuilder) {
    when (block) {
        is Block.Heading -> out.append(block.inlines.plainText())
        is Block.Paragraph -> out.append(block.inlines.plainText())
        is Block.CodeBlock -> out.append(block.text)
        is Block.Quote -> block.blocks.forEach { appendBlockPlain(it, out) }
        is Block.ListBlock -> block.items.forEach { item ->
            item.blocks.forEach { appendBlockPlain(it, out) }
        }
        is Block.Table -> {
            block.headers.forEach { it.plainText().also { s -> out.append(s) } }
            block.rows.forEach { row -> row.forEach { cell -> out.append(cell.plainText()) } }
        }
        is Block.ImageBlock -> out.append(block.alt)
        Block.ThematicBreak -> Unit
    }
}

/** Case-insensitive substring test used by in-document search. */
fun Block.containsQuery(query: String): Boolean =
    query.isNotEmpty() && plainText().contains(query, ignoreCase = true)

fun Inline.containsImage(): Boolean = when (this) {
    is Inline.Image -> true
    is Inline.Strong -> children.any { it.containsImage() }
    is Inline.Emphasis -> children.any { it.containsImage() }
    is Inline.Strike -> children.any { it.containsImage() }
    is Inline.Link -> children.any { it.containsImage() }
    else -> false
}

/** Decodes Markdown bytes honouring a byte-order mark when present. */
object TextDecoding {
    fun decode(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        return String(bytes, Charsets.UTF_8)
    }
}

fun countWords(text: String): Int {
    var count = 0
    var inWord = false
    for (ch in text) {
        if (ch.isWhitespace()) {
            inWord = false
        } else if (!inWord) {
            inWord = true
            count++
        }
    }
    return count
}
