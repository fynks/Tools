package com.fynks.tools.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Shared spacing, sizes and shapes for the three tabs and the dialogs.
 * Values match the existing layout; they live here so every screen uses
 * the same numbers.
 */
object ToolsDimens {
    /** Left and right padding of tab content. */
    val screenPadding = 24.dp

    /** Space above the headline on each tab. */
    val screenTop = 26.dp

    /** Space below the last item on each tab. */
    val screenBottom = 30.dp

    /** Inner padding of cards. */
    val cardPadding = 16.dp

    /** Gap between link cards. */
    val cardGap = 12.dp

    /** Widest content column on tablets and in landscape. */
    val contentMaxWidth = 680.dp

    /** Height of the primary full-width buttons. */
    val primaryButtonHeight = 54.dp

    /** Height of the secondary outlined buttons. */
    val secondaryButtonHeight = 50.dp

    /** Smallest touch target, per the Material accessibility guidance. */
    val minTouchTarget = 48.dp

    val cardShape = RoundedCornerShape(12.dp)
    val buttonShape = RoundedCornerShape(12.dp)
    val fieldShape = RoundedCornerShape(10.dp)
    val pillShape = RoundedCornerShape(50)
    val dialogShape = RoundedCornerShape(20.dp)
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
}

/** Shared animation timings so tab, bar and sheet transitions match. */
object ToolsMotion {
    const val FAST_MS = 150
    const val MEDIUM_MS = 220

    fun <T> fast() = tween<T>(durationMillis = FAST_MS, easing = FastOutSlowInEasing)
    fun <T> medium() = tween<T>(durationMillis = MEDIUM_MS, easing = FastOutSlowInEasing)
}
