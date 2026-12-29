package com.fynks.tools.ui

import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
import com.fynks.tools.core.ThemeMode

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
    val error: Color,
    val isDark: Boolean
)

private val LightPalette = ToolsPalette(
    background = Color(0xFFFAF9F6),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0EEE7),
    onBackground = Color(0xFF191914),
    secondary = Color(0xFF6F6E66),
    outline = Color(0xFFE3E1D8),
    codeBackground = Color(0xFFEFEEE7),
    link = Color(0xFF2F5AA6),
    highlight = Color(0xFFF2D675),
    stringColor = Color(0xFF5F7340),
    keywordColor = Color(0xFF33526B),
    numberColor = Color(0xFF9A5B3C),
    error = Color(0xFFB3261E),
    isDark = false
)

private val DarkPalette = ToolsPalette(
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
    error = Color(0xFFE57373),
    isDark = true
)

val LocalToolsPalette = staticCompositionLocalOf { LightPalette }

/**
 * Platform fonts only (no bundled font files to inflate the APK):
 * serif for reading, sans for chrome, monospace for code.
 */
private val ToolsTypography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 28.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.4.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
)

private val ToolsShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
)

@Composable
fun ToolsTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (dark) DarkPalette else LightPalette

    val colorScheme = if (dark) {
        darkColorScheme(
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
            error = palette.error,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.onBackground,
            onPrimary = palette.background,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surface,
            onSurface = palette.onBackground,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = palette.secondary,
            secondary = palette.secondary,
            onSecondary = Color.White,
            outline = palette.outline,
            outlineVariant = palette.outline,
            error = palette.error,
            onError = Color.White
        )
    }

    // Keep Android 15 edge-to-edge system bar icon contrast in sync with
    // in-app theme overrides (System / Light / Dark).
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(dark) {
            val activity = view.context as? ComponentActivity
            val style = SystemBarStyle.auto(
                lightScrim = AndroidColor.TRANSPARENT,
                darkScrim = AndroidColor.TRANSPARENT
            ) { dark }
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
