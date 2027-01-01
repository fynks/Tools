package com.fynks.tools.ui

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The Tools palette (from Md): warm paper, ink text, hairline rules. No gradients,
 * no glass, and no accent colour competing with the document.
 */
@Immutable
data class ToolsPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val secondary: Color,
    val outline: Color,
    val codeBackground: Color,
    val link: Color,
    val highlight: Color,
    val stringColor: Color,
    val keywordColor: Color,
    val numberColor: Color,
    val error: Color
)

private val ToolsDarkPalette = ToolsPalette(
    background = Color(0xFF121210),
    surface = Color(0xFF1B1B18),
    surfaceVariant = Color(0xFF232320),
    onBackground = Color(0xFFEDEBE3),
    secondary = Color(0xFFA3A29A),
    outline = Color(0xFF33332E),
    codeBackground = Color(0xFF1E1E1B),
    link = Color(0xFF93B4E8),
    highlight = Color(0xFF8A6D22),
    stringColor = Color(0xFFA9C48A),
    keywordColor = Color(0xFF9DB8D8),
    numberColor = Color(0xFFD8A48A),
    error = Color(0xFFE57373)
)

val LocalToolsPalette = staticCompositionLocalOf { ToolsDarkPalette }

/**
 * Platform fonts only (no bundled font files to inflate the APK):
 * serif for reading, sans for chrome, monospace for code.
 */
private val ToolsTypography = Typography(
    // Small serif marks: the small "A" beside the text size slider, image captions
    displayMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    // Screen headlines ("Saved links.")
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 31.sp,
        lineHeight = 38.sp
    ),
    // Empty states, "No headings" and image captions (serif, set in italic at use)
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    // Sheet titles
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    // Dialog titles and the contents sheet title
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    // Card titles and the current keyboard label
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 28.sp
    ),
    // Screen subheads and field text
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    // Descriptions, URLs and helper text
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    // Button labels
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    // Text buttons and top bar titles
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    // Metadata and small captions
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

private val ToolsShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
)

@Composable
fun ToolsTheme(content: @Composable () -> Unit) {
    val palette = ToolsDarkPalette
    val colorScheme = darkColorScheme(
        primary = palette.onBackground,
        onPrimary = palette.background,
        background = palette.background,
        onBackground = palette.onBackground,
        surface = palette.surface,
        onSurface = palette.onBackground,
        surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = palette.secondary,
        secondary = palette.secondary,
        onSecondary = palette.background,
        outline = palette.outline,
        outlineVariant = palette.outline,
        primaryContainer = palette.surfaceVariant,
        onPrimaryContainer = palette.onBackground,
        secondaryContainer = palette.surfaceVariant,
        onSecondaryContainer = palette.onBackground,
        surfaceContainerLowest = palette.background,
        surfaceContainerLow = palette.surface,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surfaceVariant,
        surfaceContainerHighest = palette.surfaceVariant,
        error = palette.error,
        onError = Color.White
    )

    // The app is dark only, so the system bars always get light icons.
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(Unit) {
            val activity = view.context as? ComponentActivity
            val style = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            activity?.enableEdgeToEdge(
                statusBarStyle = style,
                navigationBarStyle = style
            )
            onDispose {}
        }
    }

    CompositionLocalProvider(LocalToolsPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme, typography = ToolsTypography, shapes = ToolsShapes) {
            content()
        }
    }
}
