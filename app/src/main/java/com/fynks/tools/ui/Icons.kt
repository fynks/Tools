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
 * Hand-drawn line icons, in Md's style: a few strokes drawn just for Tools,
 * so the set costs nothing and keeps one quiet visual language across the
 * reader, links and keyboard screens. (The extended Material icons set is
 * several megabytes; none of it earns its place here.)
 */
enum class AppIconKind {
    SEARCH, CLOSE, BACK, MORE, SHARE, LIST, SLIDERS, DOCUMENT, COPY, CHECK,
    CHEVRON_UP, CHEVRON_DOWN, ADD, DELETE, EXPORT, OPEN, LINK, KEYBOARD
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
        val stroke = (this.size.minDimension * 0.082f).coerceAtLeast(1.4f)
        val p: (Float, Float) -> Offset = { x, y -> Offset(x * w, y * h) }
        val line: (Offset, Offset) -> Unit = { a, b ->
            drawLine(tint, a, b, strokeWidth = stroke, cap = StrokeCap.Round)
        }
        val pathStroke: (List<Offset>) -> Unit = { points ->
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path, tint,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        val ring: (Offset, Float) -> Unit = { center, radius ->
            drawCircle(tint, radius, center, style = Stroke(width = stroke))
        }
        val dot: (Offset, Float) -> Unit = { center, radius ->
            drawCircle(tint, radius, center)
        }

        when (kind) {
            AppIconKind.SEARCH -> {
                ring(p(0.42f, 0.42f), w * 0.27f)
                line(p(0.61f, 0.61f), p(0.82f, 0.82f))
            }
            AppIconKind.CLOSE -> {
                line(p(0.26f, 0.26f), p(0.74f, 0.74f))
                line(p(0.74f, 0.26f), p(0.26f, 0.74f))
            }
            AppIconKind.BACK -> pathStroke(listOf(p(0.62f, 0.18f), p(0.32f, 0.5f), p(0.62f, 0.82f)))
            AppIconKind.CHEVRON_UP -> pathStroke(listOf(p(0.24f, 0.64f), p(0.5f, 0.38f), p(0.76f, 0.64f)))
            AppIconKind.CHEVRON_DOWN -> pathStroke(listOf(p(0.24f, 0.38f), p(0.5f, 0.62f), p(0.76f, 0.38f)))
            AppIconKind.MORE -> {
                dot(p(0.5f, 0.24f), w * 0.075f)
                dot(p(0.5f, 0.5f), w * 0.075f)
                dot(p(0.5f, 0.76f), w * 0.075f)
            }
            AppIconKind.ADD -> {
                line(p(0.5f, 0.22f), p(0.5f, 0.78f))
                line(p(0.22f, 0.5f), p(0.78f, 0.5f))
            }
            AppIconKind.SHARE -> {
                line(p(0.34f, 0.5f), p(0.68f, 0.3f))
                line(p(0.34f, 0.5f), p(0.68f, 0.7f))
                dot(p(0.68f, 0.3f), w * 0.13f)
                dot(p(0.68f, 0.7f), w * 0.13f)
                dot(p(0.34f, 0.5f), w * 0.13f)
            }
            AppIconKind.LIST -> {
                listOf(0.28f, 0.5f, 0.72f).forEach { y ->
                    dot(p(0.22f, y), w * 0.07f)
                    line(p(0.38f, y), p(0.84f, y))
                }
            }
            AppIconKind.SLIDERS -> {
                line(p(0.16f, 0.3f), p(0.84f, 0.3f))
                line(p(0.16f, 0.5f), p(0.84f, 0.5f))
                line(p(0.16f, 0.7f), p(0.84f, 0.7f))
                dot(p(0.64f, 0.3f), w * 0.1f)
                dot(p(0.36f, 0.5f), w * 0.1f)
                dot(p(0.56f, 0.7f), w * 0.1f)
            }
            AppIconKind.DOCUMENT -> {
                val page = Path().apply {
                    moveTo(p(0.32f, 0.1f).x, p(0.32f, 0.1f).y)
                    lineTo(p(0.56f, 0.1f).x, p(0.56f, 0.1f).y)
                    lineTo(p(0.72f, 0.26f).x, p(0.72f, 0.26f).y)
                    lineTo(p(0.72f, 0.9f).x, p(0.72f, 0.9f).y)
                    lineTo(p(0.32f, 0.9f).x, p(0.32f, 0.9f).y)
                    close()
                }
                drawPath(
                    page, tint,
                    style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                line(p(0.56f, 0.1f), p(0.56f, 0.28f))
                line(p(0.56f, 0.28f), p(0.72f, 0.28f))
                line(p(0.42f, 0.46f), p(0.62f, 0.46f))
                line(p(0.42f, 0.6f), p(0.62f, 0.6f))
                line(p(0.42f, 0.74f), p(0.56f, 0.74f))
            }
            AppIconKind.COPY -> {
                val corner = CornerRadius(w * 0.08f, w * 0.08f)
                drawRoundRect(
                    tint, topLeft = p(0.38f, 0.16f), size = Size(w * 0.46f, h * 0.68f),
                    cornerRadius = corner, style = Stroke(width = stroke)
                )
                drawRoundRect(
                    tint, topLeft = p(0.16f, 0.34f), size = Size(w * 0.46f, h * 0.56f),
                    cornerRadius = corner, style = Stroke(width = stroke)
                )
            }
            AppIconKind.CHECK -> pathStroke(listOf(p(0.2f, 0.54f), p(0.42f, 0.76f), p(0.8f, 0.28f)))
            AppIconKind.DELETE -> {
                pathStroke(listOf(p(0.28f, 0.34f), p(0.34f, 0.82f), p(0.66f, 0.82f), p(0.72f, 0.34f)))
                line(p(0.22f, 0.34f), p(0.78f, 0.34f))
                line(p(0.4f, 0.22f), p(0.6f, 0.22f))
                line(p(0.44f, 0.48f), p(0.46f, 0.68f))
                line(p(0.56f, 0.48f), p(0.54f, 0.68f))
            }
            AppIconKind.EXPORT -> {
                line(p(0.5f, 0.18f), p(0.5f, 0.62f))
                pathStroke(listOf(p(0.32f, 0.46f), p(0.5f, 0.64f), p(0.68f, 0.46f)))
                pathStroke(listOf(p(0.22f, 0.68f), p(0.22f, 0.84f), p(0.78f, 0.84f), p(0.78f, 0.68f)))
            }
            AppIconKind.OPEN -> {
                pathStroke(listOf(p(0.3f, 0.72f), p(0.72f, 0.3f)))
                pathStroke(listOf(p(0.42f, 0.26f), p(0.76f, 0.26f), p(0.76f, 0.6f)))
                pathStroke(listOf(p(0.24f, 0.42f), p(0.24f, 0.76f), p(0.58f, 0.76f)))
            }
            AppIconKind.LINK -> {
                val corner = CornerRadius(w * 0.12f, w * 0.12f)
                val linkW = w * 0.44f
                val linkH = h * 0.26f
                listOf(p(0.38f, 0.5f), p(0.62f, 0.5f)).forEach { center ->
                    withTransform({ rotate(-45f, center) }) {
                        drawRoundRect(
                            tint,
                            topLeft = Offset(center.x - linkW / 2f, center.y - linkH / 2f),
                            size = Size(linkW, linkH),
                            cornerRadius = corner,
                            style = Stroke(width = stroke)
                        )
                    }
                }
            }
            AppIconKind.KEYBOARD -> {
                val corner = CornerRadius(w * 0.12f, w * 0.12f)
                drawRoundRect(
                    tint, topLeft = p(0.08f, 0.24f), size = Size(w * 0.84f, h * 0.52f),
                    cornerRadius = corner, style = Stroke(width = stroke)
                )
                listOf(0.24f, 0.39f, 0.54f, 0.69f).forEach { x -> dot(p(x, 0.4f), w * 0.045f) }
                dot(p(0.24f, 0.55f), w * 0.045f)
                dot(p(0.76f, 0.55f), w * 0.045f)
                line(p(0.38f, 0.66f), p(0.62f, 0.66f))
            }
        }
    }
}

/**
 * The Tools mark: a dark tile with three sliders, matching the launcher
 * icon so the home screen and the drawer icon feel like one object.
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
            val stroke = w * 0.09f
            val rows = listOf(
                Triple(0.33f, 0.24f, 0.76f),
                Triple(0.5f, 0.24f, 0.76f),
                Triple(0.67f, 0.24f, 0.76f)
            )
            val knobs = listOf(0.62f, 0.38f, 0.55f)
            rows.forEachIndexed { index, (y, x1, x2) ->
                drawLine(
                    foreground,
                    start = Offset(x1 * w, y * h),
                    end = Offset(x2 * w, y * h),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                val knob = Offset(knobs[index] * w, y * h)
                drawCircle(foreground, w * 0.105f, knob)
                drawCircle(background, w * 0.045f, knob)
            }
        }
    }
}
