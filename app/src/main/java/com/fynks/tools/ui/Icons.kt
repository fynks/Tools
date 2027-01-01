package com.fynks.tools.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Hand-drawn line icons, in Md's style: one quiet visual language across the
 * reader, links and misc screens. Every glyph is built on the same 24dp
 * grid with matching optical margins, round caps and joins, and a single
 * stroke weight, so the set reads as one family at 13-24dp.
 */
enum class AppIconKind {
    SEARCH, CLOSE, BACK, MORE, SHARE, LIST, SLIDERS, DOCUMENT, COPY, CHECK,
    CHEVRON_UP, CHEVRON_DOWN, ADD, DELETE, EXPORT, IMPORT, OPEN, LINK, KEYBOARD, MISC
}

@Composable
fun AppIcon(
    kind: AppIconKind,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    contentDescription: String? = null
) {
    val described = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(modifier = described.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = this.size.minDimension
        val stroke = (s * 0.082f).coerceAtLeast(1.35f)
        val cap = StrokeCap.Round
        val join = StrokeJoin.Round
        val outline = Stroke(width = stroke, cap = cap, join = join)

        fun p(x: Float, y: Float) = Offset(x * w, y * h)

        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(tint, p(x1, y1), p(x2, y2), strokeWidth = stroke, cap = cap)
        }

        fun poly(vararg coords: Float) {
            val path = Path().apply {
                moveTo(coords[0] * w, coords[1] * h)
                var i = 2
                while (i < coords.size) {
                    lineTo(coords[i] * w, coords[i + 1] * h)
                    i += 2
                }
            }
            drawPath(path, tint, style = outline)
        }

        fun strokePath(build: Path.() -> Unit) {
            val path = Path().apply(build)
            drawPath(path, tint, style = outline)
        }

        fun ring(cx: Float, cy: Float, r: Float, width: Float = stroke) {
            drawCircle(tint, r * s, p(cx, cy), style = Stroke(width = width))
        }

        fun dot(cx: Float, cy: Float, r: Float) {
            drawCircle(tint, r * s, p(cx, cy))
        }

        when (kind) {
            AppIconKind.SEARCH -> {
                ring(0.43f, 0.43f, 0.26f)
                line(0.62f, 0.62f, 0.83f, 0.83f)
            }
            AppIconKind.CLOSE -> {
                line(0.26f, 0.26f, 0.74f, 0.74f)
                line(0.74f, 0.26f, 0.26f, 0.74f)
            }
            AppIconKind.BACK -> {
                line(0.78f, 0.5f, 0.26f, 0.5f)
                poly(0.47f, 0.29f, 0.26f, 0.5f, 0.47f, 0.71f)
            }
            AppIconKind.CHEVRON_UP -> poly(0.25f, 0.62f, 0.5f, 0.37f, 0.75f, 0.62f)
            AppIconKind.CHEVRON_DOWN -> poly(0.25f, 0.38f, 0.5f, 0.63f, 0.75f, 0.38f)
            AppIconKind.MORE -> {
                dot(0.5f, 0.25f, 0.062f)
                dot(0.5f, 0.5f, 0.062f)
                dot(0.5f, 0.75f, 0.062f)
            }
            AppIconKind.ADD -> {
                line(0.5f, 0.22f, 0.5f, 0.78f)
                line(0.22f, 0.5f, 0.78f, 0.5f)
            }
            AppIconKind.SHARE -> {
                line(0.29f, 0.5f, 0.72f, 0.24f)
                line(0.29f, 0.5f, 0.72f, 0.76f)
                dot(0.29f, 0.5f, 0.085f)
                dot(0.72f, 0.24f, 0.085f)
                dot(0.72f, 0.76f, 0.085f)
            }
            AppIconKind.LIST -> {
                listOf(0.27f, 0.5f, 0.73f).forEach { y ->
                    dot(0.24f, y, 0.052f)
                    line(0.41f, y, 0.83f, y)
                }
            }
            AppIconKind.SLIDERS -> {
                val rows = listOf(0.3f to 0.6f, 0.5f to 0.42f, 0.7f to 0.5f)
                val knobRadius = 0.06f
                val gap = 0.135f
                rows.forEach { (y, knobX) ->
                    line(0.2f, y, knobX - gap, y)
                    line(knobX + gap, y, 0.8f, y)
                    ring(knobX, y, knobRadius)
                }
            }
            AppIconKind.DOCUMENT -> {
                strokePath {
                    moveTo(0.27f * w, 0.13f * h)
                    lineTo(0.57f * w, 0.13f * h)
                    lineTo(0.74f * w, 0.30f * h)
                    lineTo(0.74f * w, 0.87f * h)
                    lineTo(0.27f * w, 0.87f * h)
                    close()
                }
                poly(0.57f, 0.13f, 0.57f, 0.30f, 0.74f, 0.30f)
                line(0.38f, 0.45f, 0.63f, 0.45f)
                line(0.38f, 0.59f, 0.63f, 0.59f)
                line(0.38f, 0.73f, 0.55f, 0.73f)
            }
            AppIconKind.COPY -> {
                val corner = CornerRadius(0.08f * s, 0.08f * s)
                // Front sheet.
                drawRoundRect(
                    tint,
                    topLeft = p(0.16f, 0.32f),
                    size = Size(w * 0.50f, h * 0.56f),
                    cornerRadius = corner,
                    style = outline
                )
                // Back sheet, visible only where the front does not cover it.
                strokePath {
                    moveTo(0.38f * w, 0.32f * h)
                    lineTo(0.38f * w, 0.21f * h)
                    quadraticTo(0.38f * w, 0.13f * h, 0.46f * w, 0.13f * h)
                    lineTo(0.75f * w, 0.13f * h)
                    quadraticTo(0.85f * w, 0.13f * h, 0.85f * w, 0.23f * h)
                    lineTo(0.85f * w, 0.60f * h)
                    quadraticTo(0.85f * w, 0.70f * h, 0.75f * w, 0.70f * h)
                    lineTo(0.66f * w, 0.70f * h)
                }
            }
            AppIconKind.CHECK -> poly(0.2f, 0.53f, 0.42f, 0.75f, 0.8f, 0.27f)
            AppIconKind.DELETE -> {
                strokePath {
                    moveTo(0.31f * w, 0.32f * h)
                    lineTo(0.36f * w, 0.82f * h)
                    quadraticTo(0.365f * w, 0.87f * h, 0.42f * w, 0.87f * h)
                    lineTo(0.58f * w, 0.87f * h)
                    quadraticTo(0.635f * w, 0.87f * h, 0.64f * w, 0.82f * h)
                    lineTo(0.69f * w, 0.32f * h)
                }
                line(0.22f, 0.32f, 0.78f, 0.32f)
                poly(0.4f, 0.32f, 0.4f, 0.22f, 0.6f, 0.22f, 0.6f, 0.32f)
                line(0.44f, 0.46f, 0.44f, 0.7f)
                line(0.56f, 0.46f, 0.56f, 0.7f)
            }
            AppIconKind.EXPORT -> {
                line(0.5f, 0.16f, 0.5f, 0.64f)
                poly(0.31f, 0.45f, 0.5f, 0.64f, 0.69f, 0.45f)
                poly(0.22f, 0.68f, 0.22f, 0.84f, 0.78f, 0.84f, 0.78f, 0.68f)
            }
            AppIconKind.IMPORT -> {
                // Tray with an up arrow: bring a file out of the tray in.
                line(0.5f, 0.64f, 0.5f, 0.2f)
                poly(0.32f, 0.38f, 0.5f, 0.2f, 0.68f, 0.38f)
                poly(0.22f, 0.68f, 0.22f, 0.84f, 0.78f, 0.84f, 0.78f, 0.68f)
            }
            AppIconKind.OPEN -> {
                strokePath {
                    moveTo(0.72f * w, 0.52f * h)
                    lineTo(0.72f * w, 0.74f * h)
                    quadraticTo(0.72f * w, 0.78f * h, 0.68f * w, 0.78f * h)
                    lineTo(0.26f * w, 0.78f * h)
                    quadraticTo(0.22f * w, 0.78f * h, 0.22f * w, 0.74f * h)
                    lineTo(0.22f * w, 0.32f * h)
                    quadraticTo(0.22f * w, 0.28f * h, 0.26f * w, 0.28f * h)
                    lineTo(0.46f * w, 0.28f * h)
                }
                line(0.46f, 0.54f, 0.8f, 0.2f)
                poly(0.52f, 0.2f, 0.8f, 0.2f, 0.8f, 0.48f)
            }
            AppIconKind.LINK -> {
                // Two facing link ends with a connecting bar.
                strokePath {
                    moveTo(0.44f * w, 0.32f * h)
                    lineTo(0.31f * w, 0.32f * h)
                    arcTo(Rect(0.13f * w, 0.32f * h, 0.49f * w, 0.68f * h), -90f, -180f, false)
                    lineTo(0.44f * w, 0.68f * h)
                }
                strokePath {
                    moveTo(0.56f * w, 0.32f * h)
                    lineTo(0.69f * w, 0.32f * h)
                    arcTo(Rect(0.51f * w, 0.32f * h, 0.87f * w, 0.68f * h), -90f, 180f, false)
                    lineTo(0.56f * w, 0.68f * h)
                }
                line(0.39f, 0.5f, 0.61f, 0.5f)
            }
            AppIconKind.KEYBOARD -> {
                val corner = CornerRadius(0.0833f * s, 0.0833f * s)
                drawRoundRect(
                    tint,
                    topLeft = p(0.0833f, 0.25f),
                    size = Size(w * 0.8334f, h * 0.5f),
                    cornerRadius = corner,
                    style = outline
                )
                listOf(0.25f, 0.4167f, 0.5833f, 0.75f).forEach { x ->
                    dot(x, 0.4167f, 0.0417f)
                }
                dot(0.25f, 0.5833f, 0.0417f)
                dot(0.75f, 0.5833f, 0.0417f)
                line(0.4167f, 0.5833f, 0.5833f, 0.5833f)
            }
            AppIconKind.MISC -> {
                // Four small rounded squares: a grid of little tools,
                // in the same stroke weight as every other glyph.
                val corner = CornerRadius(0.0833f * s, 0.0833f * s)
                val cell = Size(w * 0.30f, h * 0.30f)
                listOf(0.19f to 0.19f, 0.51f to 0.19f, 0.19f to 0.51f, 0.51f to 0.51f)
                    .forEach { (x, y) ->
                        drawRoundRect(
                            tint,
                            topLeft = p(x, y),
                            size = cell,
                            cornerRadius = corner,
                            style = outline
                        )
                    }
            }
        }
    }
}

/**
 * The Tools mark: a tile with three slider tracks and ring knobs, the same
 * geometry as the adaptive launcher foreground and the splash icon.
 */
@Composable
fun ToolsMark(background: Color, foreground: Color, modifier: Modifier = Modifier, size: Dp = 34.dp) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(background)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val s = this.size.minDimension
            val trackStroke = s * 0.065f
            val knobStroke = s * 0.05f
            val knobRadius = s * 0.065f
            val gap = s * 0.1425f
            val rows = listOf(0.3f to 0.6f, 0.5f to 0.42f, 0.7f to 0.5f)
            rows.forEach { (y, knobX) ->
                drawLine(
                    foreground,
                    start = Offset(0.2f * w, y * h),
                    end = Offset((knobX) * w - gap, y * h),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    foreground,
                    start = Offset(knobX * w + gap, y * h),
                    end = Offset(0.8f * w, y * h),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    foreground,
                    radius = knobRadius,
                    center = Offset(knobX * w, y * h),
                    style = Stroke(width = knobStroke)
                )
            }
        }
    }
}
