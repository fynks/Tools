package com.fynks.tools.ui

import androidx.compose.foundation.text.ClickableText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.fynks.tools.core.Inline

private const val URL_TAG = "md_url"

/**
 * Renders a run of inline Markdown (emphasis, code, links...) into a single
 * styled [AnnotatedString]. Links are the classic string-annotation kind:
 * tappable without a browser engine, and searchable text stays real text.
 */
@Suppress("DEPRECATION")
@Composable
fun InlineMarkdownText(
    inlines: List<Inline>,
    modifier: Modifier = Modifier,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    color: Color,
    query: String = "",
    strikethrough: Boolean = false,
    fontFamily: FontFamily = FontFamily.Serif,
    fontWeight: FontWeight = FontWeight.Normal,
    fontStyle: FontStyle = FontStyle.Normal,
    onOpenLink: (String) -> Unit = {}
) {
    val palette = LocalToolsPalette.current
    val annotated = remember(inlines, query, palette) {
        buildAnnotated(
            inlines = inlines,
            query = query,
            codeFontSize = fontSize * 0.84f,
            codeBackground = palette.codeBackground,
            linkColor = palette.link,
            highlightColor = palette.highlight,
            mutedColor = palette.secondary
        )
    }
    ClickableText(
        text = annotated,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            fontSize = fontSize,
            lineHeight = lineHeight,
            textDecoration = if (strikethrough) TextDecoration.LineThrough else TextDecoration.None
        ),
        onClick = { offset ->
            annotated.getStringAnnotations(URL_TAG, offset, offset)
                .firstOrNull()
                ?.let { onOpenLink(it.item) }
        }
    )
}

private fun buildAnnotated(
    inlines: List<Inline>,
    query: String,
    codeFontSize: TextUnit,
    codeBackground: Color,
    linkColor: Color,
    highlightColor: Color,
    mutedColor: Color
): AnnotatedString {
    val builder = AnnotatedString.Builder()

    fun appendWithQuery(text: String) {
        if (query.isBlank()) {
            builder.append(text)
            return
        }
        val lowerText = text.lowercase()
        val lowerQuery = query.lowercase()
        var start = 0
        while (true) {
            val found = lowerText.indexOf(lowerQuery, start)
            if (found < 0) break
            builder.append(text.substring(start, found))
            builder.pushStyle(SpanStyle(background = highlightColor))
            builder.append(text.substring(found, found + query.length))
            builder.pop()
            start = found + query.length
        }
        builder.append(text.substring(start))
    }

    fun appendInline(inline: Inline) {
        when (inline) {
            is Inline.Text -> appendWithQuery(inline.value)
            is Inline.Code -> {
                builder.pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = codeFontSize,
                        fontWeight = FontWeight.Medium,
                        background = codeBackground
                    )
                )
                appendWithQuery(inline.value)
                builder.pop()
            }
            is Inline.Strong -> {
                builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                inline.children.forEach { appendInline(it) }
                builder.pop()
            }
            is Inline.Emphasis -> {
                builder.pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                inline.children.forEach { appendInline(it) }
                builder.pop()
            }
            is Inline.Strike -> {
                builder.pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                inline.children.forEach { appendInline(it) }
                builder.pop()
            }
            is Inline.Link -> {
                val destination = inline.destination?.trim()
                if (!destination.isNullOrEmpty()) {
                    val annotationIndex = builder.pushStringAnnotation(URL_TAG, destination)
                    val styleIndex = builder.pushStyle(
                        SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
                    )
                    inline.children.forEach { appendInline(it) }
                    builder.pop(styleIndex)
                    builder.pop(annotationIndex)
                } else {
                    inline.children.forEach { appendInline(it) }
                }
            }
            is Inline.Image -> {
                if (inline.alt.isNotBlank()) {
                    builder.pushStyle(
                        SpanStyle(
                            color = mutedColor,
                            fontStyle = FontStyle.Italic,
                            fontSize = 13.sp
                        )
                    )
                    builder.append("[Image: ${inline.alt}]")
                    builder.pop()
                }
                Unit
            }
            is Inline.Break -> builder.append(if (inline.hard) "\n" else " ")
            Inline.Empty -> Unit
        }
    }

    inlines.forEach { appendInline(it) }
    return builder.toAnnotatedString()
}
