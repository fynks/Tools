package com.fynks.tools.ui

import androidx.compose.material3.Text
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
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

/**
 * Renders a run of inline Markdown (emphasis, code, links...) into a single
 * styled [AnnotatedString]. Links are link annotations: tappable without a
 * browser engine, and searchable text stays real text.
 */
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
    val annotated = remember(inlines, query, palette, fontSize, onOpenLink) {
        buildAnnotated(
            inlines = inlines,
            query = query,
            codeFontSize = fontSize * 0.84f,
            codeBackground = palette.codeBackground,
            linkColor = palette.link,
            highlightColor = palette.highlight,
            mutedColor = palette.secondary,
            onOpenLink = onOpenLink
        )
    }
    // Text with LinkAnnotation keeps links reachable by TalkBack and lets
    // them sit inside a SelectionContainer, unlike the deprecated ClickableText.
    Text(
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
        )
    )
}

private fun buildAnnotated(
    inlines: List<Inline>,
    query: String,
    codeFontSize: TextUnit,
    codeBackground: Color,
    linkColor: Color,
    highlightColor: Color,
    mutedColor: Color,
    onOpenLink: (String) -> Unit
): AnnotatedString {
    val builder = AnnotatedString.Builder()

    fun appendWithQuery(text: String) {
        if (query.isBlank()) {
            builder.append(text)
            return
        }
        var start = 0
        while (true) {
            val found = text.indexOf(query, startIndex = start, ignoreCase = true)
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
                    builder.pushLink(
                        LinkAnnotation.Clickable(
                            tag = destination,
                            styles = TextLinkStyles(
                                style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
                            ),
                            linkInteractionListener = { onOpenLink(destination) }
                        )
                    )
                    inline.children.forEach { appendInline(it) }
                    builder.pop()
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
