package com.fynks.tools.ui

import androidx.compose.ui.res.stringResource
import com.fynks.tools.R

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.fynks.tools.core.Block
import com.fynks.tools.core.Inline
import com.fynks.tools.core.ListItemData
import com.fynks.tools.core.containsImage
import com.fynks.tools.core.plainText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BlockBottom: Dp = 14.dp
private val BlockBottomCompact: Dp = 6.dp

@Composable
fun BlockView(
    block: Block,
    fontSizeSp: Int,
    query: String,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    checkedStrike: Boolean = false,
    italic: Boolean = false
) {
    val palette = LocalToolsPalette.current
    val scale = fontSizeSp / 18f
    val bottom = if (compact) BlockBottomCompact else BlockBottom

    when (block) {
        is Block.Heading -> {
            val (size, line, family, weight, color, topPad, bottomPad) = headingStyle(
                block.level, scale, palette
            )
            InlineMarkdownText(
                inlines = block.inlines,
                modifier = modifier
                    .semantics { heading() }
                    .padding(top = topPad, bottom = bottomPad),
                fontSize = size,
                lineHeight = line,
                color = color,
                query = query,
                fontFamily = family,
                fontWeight = weight,
                onOpenLink = onOpenLink
            )
        }
        is Block.Paragraph -> ParagraphView(
            inlines = block.inlines,
            fontSizeSp = fontSizeSp,
            query = query,
            onOpenLink = onOpenLink,
            modifier = modifier.padding(bottom = if (compact) 5.dp else 12.dp),
            strikethrough = checkedStrike,
            italic = italic
        )
        is Block.CodeBlock -> CodeBlockView(
            text = block.text,
            language = block.language,
            fontSizeSp = fontSizeSp,
            query = query,
            modifier = modifier.padding(bottom = bottom)
        )
        is Block.Quote -> QuoteView(
            blocks = block.blocks,
            fontSizeSp = fontSizeSp,
            query = query,
            onOpenLink = onOpenLink,
            modifier = modifier.padding(bottom = bottom)
        )
        is Block.ListBlock -> ListBlockView(
            block = block,
            fontSizeSp = fontSizeSp,
            query = query,
            onOpenLink = onOpenLink,
            modifier = modifier.padding(bottom = bottom)
        )
        is Block.Table -> TableView(
            block = block,
            fontSizeSp = fontSizeSp,
            query = query,
            onOpenLink = onOpenLink,
            modifier = modifier.padding(bottom = bottom)
        )
        is Block.ImageBlock -> ImageBlockView(
            src = block.src,
            alt = block.alt,
            modifier = modifier.padding(bottom = bottom)
        )
        Block.ThematicBreak -> Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = if (compact) 8.dp else 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .width(56.dp)
                    .height(1.5.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(palette.secondary.copy(alpha = 0.35f))
            )
        }
    }
}

private data class HeadingStyle(
    val size: androidx.compose.ui.unit.TextUnit,
    val line: androidx.compose.ui.unit.TextUnit,
    val family: FontFamily,
    val weight: FontWeight,
    val color: Color,
    val topPad: Dp,
    val bottomPad: Dp
)

private fun headingStyle(level: Int, scale: Float, palette: ToolsPalette): HeadingStyle = when (level) {
    1 -> HeadingStyle((32f * scale).sp, (39f * scale).sp, FontFamily.Serif, FontWeight.Bold, palette.onBackground, 26.dp, 12.dp)
    2 -> HeadingStyle((25f * scale).sp, (32f * scale).sp, FontFamily.Serif, FontWeight.Bold, palette.onBackground, 22.dp, 9.dp)
    3 -> HeadingStyle((20.5f * scale).sp, (27f * scale).sp, FontFamily.Serif, FontWeight.SemiBold, palette.onBackground, 18.dp, 7.dp)
    4 -> HeadingStyle((17f * scale).sp, (23f * scale).sp, FontFamily.SansSerif, FontWeight.SemiBold, palette.onBackground, 12.dp, 5.dp)
    5 -> HeadingStyle((15f * scale).sp, (20f * scale).sp, FontFamily.SansSerif, FontWeight.Bold, palette.onBackground, 10.dp, 4.dp)
    else -> HeadingStyle((13.5f * scale).sp, (18f * scale).sp, FontFamily.SansSerif, FontWeight.Bold, palette.secondary, 10.dp, 4.dp)
}

// ----------------------------------------------------------------- paragraph

private sealed interface ParagraphSegment {
    data class TextRun(val inlines: List<Inline>) : ParagraphSegment
    data class ImageRun(val image: Inline.Image) : ParagraphSegment
}

private fun segmentParagraph(inlines: List<Inline>): List<ParagraphSegment> {
    val out = mutableListOf<ParagraphSegment>()
    val chunk = mutableListOf<Inline>()
    fun flush() {
        if (chunk.isNotEmpty()) {
            out += ParagraphSegment.TextRun(chunk.toList())
            chunk.clear()
        }
    }
    fun walk(inline: Inline) {
        when (inline) {
            is Inline.Image -> {
                flush()
                out += ParagraphSegment.ImageRun(inline)
            }
            is Inline.Strong -> inline.children.forEach { walk(it) }
            is Inline.Emphasis -> inline.children.forEach { walk(it) }
            is Inline.Strike -> inline.children.forEach { walk(it) }
            is Inline.Link -> inline.children.forEach { walk(it) }
            else -> chunk += inline
        }
    }
    inlines.forEach { walk(it) }
    flush()
    return out
}

@Composable
private fun ParagraphView(
    inlines: List<Inline>,
    fontSizeSp: Int,
    query: String,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    strikethrough: Boolean = false,
    italic: Boolean = false
) {
    val palette = LocalToolsPalette.current
    val bodySize = fontSizeSp.sp
    val segments = remember(inlines) { segmentParagraph(inlines) }
    val textColor = if (italic) palette.secondary else palette.onBackground
    val textStyle = if (italic) FontStyle.Italic else FontStyle.Normal
    if (inlines.none { it.containsImage() }) {
        InlineMarkdownText(
            inlines = inlines,
            modifier = modifier,
            fontSize = bodySize,
            lineHeight = bodySize * 1.66f,
            color = textColor,
            query = query,
            strikethrough = strikethrough,
            fontStyle = textStyle,
            onOpenLink = onOpenLink
        )
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        segments.forEach { segment ->
            when (segment) {
                is ParagraphSegment.TextRun -> {
                    if (segment.inlines.plainText().isNotBlank()) {
                        InlineMarkdownText(
                            inlines = segment.inlines,
                            fontSize = bodySize,
                            lineHeight = bodySize * 1.66f,
                            color = textColor,
                            query = query,
                            strikethrough = strikethrough,
                            fontStyle = textStyle,
                            onOpenLink = onOpenLink
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
                is ParagraphSegment.ImageRun -> {
                    ImageBlockView(
                        src = segment.image.src,
                        alt = segment.image.alt,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
            }
        }
    }
}

// --------------------------------------------------------------------- quote

@Composable
private fun QuoteView(
    blocks: List<Block>,
    fontSizeSp: Int,
    query: String,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surfaceVariant.copy(alpha = if (palette.isDark) 0.72f else 0.85f))
            .drawBehind {
                drawRoundRect(
                    color = palette.onBackground.copy(alpha = 0.42f),
                    topLeft = Offset(0f, 8.dp.toPx()),
                    size = Size(3.dp.toPx(), (size.height - 16.dp.toPx()).coerceAtLeast(0f)),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                )
            }
            .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)
    ) {
        blocks.forEach { child ->
            BlockView(
                block = child,
                fontSizeSp = fontSizeSp,
                query = query,
                onOpenLink = onOpenLink,
                compact = true,
                italic = true
            )
        }
    }
}

// ---------------------------------------------------------------------- list

@Composable
private fun ListBlockView(
    block: Block.ListBlock,
    fontSizeSp: Int,
    query: String,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        block.items.forEachIndexed { index, item ->
            ListItemRow(
                item = item,
                ordered = block.ordered,
                number = block.start + index,
                fontSizeSp = fontSizeSp,
                query = query,
                onOpenLink = onOpenLink,
                modifier = Modifier.padding(bottom = 7.dp)
            )
        }
    }
}

@Composable
private fun ListItemRow(
    item: ListItemData,
    ordered: Boolean,
    number: Int,
    fontSizeSp: Int,
    query: String,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    var checked by remember(item) { mutableStateOf(item.checked) }
    val isChecked = checked == true

    Row(modifier = modifier.fillMaxWidth()) {
        Box(Modifier.width(30.dp).padding(top = 3.dp)) {
            when {
                item.checked != null -> CheckboxMark(
                    checked = isChecked,
                    onClick = { checked = !isChecked },
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                ordered -> Text(
                    text = "$number.",
                    modifier = Modifier.fillMaxWidth().padding(end = 9.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontSize = fontSizeSp.sp,
                        color = palette.secondary
                    ),
                    textAlign = TextAlign.End
                )
                else -> Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 3.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.onBackground)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            item.blocks.forEach { child ->
                BlockView(
                    block = child,
                    fontSizeSp = fontSizeSp,
                    query = query,
                    onOpenLink = onOpenLink,
                    compact = true,
                    checkedStrike = isChecked && child is Block.Paragraph
                )
            }
        }
    }
}

@Composable
private fun CheckboxMark(checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalToolsPalette.current
    val shape = RoundedCornerShape(5.dp)
    Box(
        modifier = modifier
            .size(19.dp)
            .clip(shape)
            .background(if (checked) palette.onBackground else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (checked) palette.onBackground else palette.secondary,
                shape = shape
            )
            .toggleable(value = checked, role = Role.Checkbox) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            AppIcon(AppIconKind.CHECK, tint = palette.background, size = 13.dp)
        }
    }
}

// --------------------------------------------------------------------- table

@Composable
private fun TableView(
    block: Block.Table,
    fontSizeSp: Int,
    query: String,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    val allRows: List<List<List<Inline>>> =
        if (block.headers.isNotEmpty()) listOf(block.headers) + block.rows else block.rows
    if (allRows.isEmpty()) return
    val headerCount = if (block.headers.isNotEmpty()) 1 else 0
    val shape = ToolsDimens.cardShape

    Column(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.outline, shape)
    ) {
        allRows.forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) {
                HorizontalDivider(color = palette.outline, thickness = 0.75.dp)
            }
            val isHeader = rowIndex < headerCount
            Row(
                modifier = Modifier.background(
                    if (isHeader) palette.surfaceVariant else Color.Transparent
                )
            ) {
                row.forEach { cell ->
                    val cellWidth = (cell.plainText().length * 7 + 40).coerceIn(118, 260).dp
                    Box(Modifier.width(cellWidth).padding(horizontal = 13.dp, vertical = 10.dp)) {
                        InlineMarkdownText(
                            inlines = cell,
                            fontSize = (fontSizeSp - 4).sp,
                            lineHeight = (fontSizeSp - 4).sp * 1.35f,
                            color = if (isHeader) palette.onBackground else palette.onBackground.copy(alpha = 0.92f),
                            query = query,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
                            onOpenLink = onOpenLink
                        )
                    }
                }
            }
        }
    }
}

// --------------------------------------------------------------------- image

@Composable
private fun ImageBlockView(
    src: String,
    alt: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        AsyncImage(
            model = src,
            contentDescription = alt.ifBlank { stringResource(R.string.cd_image) },
            modifier = Modifier
                .fillMaxWidth()
                .clip(ToolsDimens.cardShape)
                .background(palette.surfaceVariant),
            contentScale = ContentScale.FillWidth,
            placeholder = ColorPainter(palette.surfaceVariant),
            error = ColorPainter(palette.surfaceVariant)
        )
        if (alt.isNotBlank() && !alt.startsWith("http")) {
            Text(
                text = alt,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                style = MaterialTheme.typography.displayMedium.copy(fontStyle = FontStyle.Italic, color = palette.secondary),
                textAlign = TextAlign.Center
            )
        }
    }
}

// ---------------------------------------------------------------------- code

@Composable
private fun CodeBlockView(
    text: String,
    language: String,
    fontSizeSp: Int,
    query: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copied by remember(text, language) { mutableStateOf(false) }
    val scale = fontSizeSp / 18f
    val highlighted = remember(text, query, palette) { highlightCode(text, palette, query) }
    val shape = ToolsDimens.cardShape

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.codeBackground)
            .border(1.dp, palette.outline, shape)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 1.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = language.ifBlank { "code" }.uppercase(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.3.sp,
                    color = palette.secondary,
                )
            )
            if (copied) {
                Text(
                    text = stringResource(R.string.copied),
                    modifier = Modifier.padding(end = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
                )
            }
            IconButton(
                onClick = {
                    copyPlainText(context, text, "Code")
                    copied = true
                    scope.launch {
                        delay(1_400)
                        copied = false
                    }
                },
                modifier = Modifier.size(ToolsDimens.minTouchTarget)
            ) {
                AppIcon(
                    kind = if (copied) AppIconKind.CHECK else AppIconKind.COPY,
                    tint = if (copied) palette.onBackground else palette.secondary,
                    size = 17.dp,
                    contentDescription = stringResource(R.string.cd_copy_code)
                )
            }
        }
        HorizontalDivider(color = palette.outline, thickness = 0.75.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 10.dp)
        ) {
            SelectionContainer {
                Text(
                    text = highlighted,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = (13.5f * scale).sp,
                        lineHeight = (20f * scale).sp,
                        color = palette.onBackground
                    )
                )
            }
        }
    }
}

internal fun copyPlainText(context: Context, text: String, label: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private val CODE_REGEX = Regex(
    """(/\*[\s\S]*?\*/|//[^\n]*|#[^\n]*)|("(?:\\.|[^"\n])*"|'(?:\\.|[^'\n])*')|\b(fun|val|var|class|object|interface|data|sealed|when|if|else|for|while|do|return|import|package|public|private|protected|open|final|static|void|int|long|double|float|boolean|bool|string|func|def|const|let|var|new|try|catch|throw|throws|extends|implements|abstract|enum|impl|mut|pub|fn|async|await|yield|true|false|null|nil|None|True|False|this|self|super|in|of|is|not|and|or|break|continue|switch|case|default|print|echo|SELECT|FROM|WHERE|INSERT|INTO|VALUES|UPDATE|DELETE|JOIN|LEFT|RIGHT|INNER|OUTER|GROUP|ORDER|BY|LIMIT)\b|\b(0[xX][0-9a-fA-F_]+|\d[\d_]*(?:\.\d+)?)\b"""
)

/** Muted syntax tinting: comments, strings, keywords, numbers. */
private fun highlightCode(code: String, palette: ToolsPalette, query: String): AnnotatedString {
    val builder = AnnotatedString.Builder()
    var last = 0
    for (match in CODE_REGEX.findAll(code)) {
        if (match.range.first > last) {
            builder.append(code.substring(last, match.range.first))
        }
        val style = when {
            match.groupValues[1].isNotEmpty() -> SpanStyle(
                color = palette.secondary,
                fontStyle = FontStyle.Italic
            )
            match.groupValues[2].isNotEmpty() -> SpanStyle(color = palette.stringColor)
            match.groupValues[3].isNotEmpty() -> SpanStyle(
                color = palette.keywordColor,
                fontWeight = FontWeight.SemiBold
            )
            else -> SpanStyle(color = palette.numberColor)
        }
        builder.pushStyle(style)
        builder.append(match.value)
        builder.pop()
        last = match.range.last + 1
    }
    if (last < code.length) builder.append(code.substring(last))

    if (query.isNotBlank()) {
        var start = 0
        while (true) {
            val found = code.indexOf(query, startIndex = start, ignoreCase = true)
            if (found < 0) break
            builder.addStyle(
                SpanStyle(background = palette.highlight),
                found,
                found + query.length
            )
            start = found + query.length
        }
    }
    return builder.toAnnotatedString()
}

// -------------------------------------------------------------------- source

@Composable
fun SourceView(
    source: String,
    listState: LazyListState,
    fontSizeSp: Int,
    query: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    val lines = remember(source) { source.split("\n") }
    val textStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = (fontSizeSp - 3.5f).coerceAtLeast(12f).sp,
        lineHeight = (fontSizeSp - 3.5f).coerceAtLeast(12f).sp * 1.55f,
        color = palette.onBackground
    )
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 24.dp, end = 24.dp, top = 16.dp, bottom = 40.dp
        )
    ) {
        items(count = lines.size, key = { it }) { index ->
            val line = lines[index]
            val annotated = remember(line, query, palette) {
                sourceLineAnnotated(line, query, palette)
            }
            SelectionContainer {
                Text(
                    text = annotated,
                    modifier = Modifier.fillMaxWidth(),
                    style = textStyle
                )
            }
        }
    }
}

private fun sourceLineAnnotated(line: String, query: String, palette: ToolsPalette): AnnotatedString {
    val builder = AnnotatedString.Builder()
    val display = line.ifEmpty { " " }
    val trimmed = line.trimStart()
    when {
        trimmed.startsWith("#") -> {
            builder.pushStyle(
                SpanStyle(color = palette.onBackground, fontWeight = FontWeight.SemiBold)
            )
            builder.append(display)
            builder.pop()
        }
        trimmed.startsWith("```") -> {
            builder.pushStyle(SpanStyle(color = palette.secondary))
            builder.append(display)
            builder.pop()
        }
        else -> builder.append(display)
    }
    if (query.isNotBlank() && line.isNotEmpty()) {
        val lowerLine = line.lowercase()
        val lowerQuery = query.lowercase()
        var start = 0
        while (true) {
            val found = lowerLine.indexOf(lowerQuery, start)
            if (found < 0) break
            builder.addStyle(
                SpanStyle(background = palette.highlight),
                found,
                found + query.length
            )
            start = found + query.length
        }
    }
    return builder.toAnnotatedString()
}
