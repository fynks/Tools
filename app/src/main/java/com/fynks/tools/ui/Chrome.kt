package com.fynks.tools.ui

import androidx.core.net.toUri
import androidx.compose.ui.res.stringResource
import com.fynks.tools.R

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fynks.tools.BuildConfig
import com.fynks.tools.core.AppSettings
import com.fynks.tools.core.HeadingRef
import com.fynks.tools.core.ThemeMode
import java.util.Locale
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// --------------------------------------------------------------- top bars

@Composable
fun BrandTopBar(
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    trailingActions: @Composable () -> Unit = {}
) {
    val palette = LocalToolsPalette.current
    Surface(color = palette.background) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(54.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolsMark(background = palette.onBackground, foreground = palette.background, size = 32.dp)
            Text(
                text = stringResource(R.string.brand_name),
                modifier = Modifier.padding(start = 10.dp),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = palette.onBackground)
            )
            Spacer(Modifier.weight(1f))
            trailingActions()
            IconButton(onClick = onSettings) {
                AppIcon(
                    AppIconKind.SLIDERS,
                    tint = palette.onBackground,
                    size = 23.dp,
                    contentDescription = stringResource(R.string.settings)
                )
            }
        }
        HorizontalDivider(color = palette.outline, thickness = 0.75.dp)
    }
}

// ------------------------------------------------- shared screen building blocks
// One headline, subhead and card for every tab: the three tools share a
// single design system instead of three near-copies.

@Composable
fun ScreenHeadline(text: String) {
    val palette = LocalToolsPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold, color = palette.onBackground)
    )
}

@Composable
fun ScreenSubhead(text: String, modifier: Modifier = Modifier) {
    val palette = LocalToolsPalette.current
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium.copy(color = palette.secondary)
    )
}

/** The one card shape: surface fill, hairline outline, 12dp corners, no elevation. */
@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalToolsPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ToolsDimens.cardShape,
        color = palette.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        content()
    }
}

/** "Today" / "Yesterday" / "12 Mar" (or with year) for list rows. */
@Composable
internal fun relativeDayLabel(millis: Long, includeYear: Boolean): String {
    if (millis <= 0L) return ""
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.date_today)
        today.minusDays(1) -> stringResource(R.string.date_yesterday)
        else -> date.format(
            DateTimeFormatter.ofPattern(if (includeYear) "d MMM yyyy" else "d MMM", LocalConfiguration.current.locales[0])
        )
    }
}

/** "512 B" / "1.5 KB" / "2.0 MB" for file metadata rows. */
internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun ReaderTopBar(
    title: String,
    showTocButton: Boolean,
    menuExpanded: Boolean,
    onBack: () -> Unit,
    onToc: () -> Unit,
    onSearch: () -> Unit,
    onShare: () -> Unit,
    onMoreClick: () -> Unit,
    onDismissMenu: () -> Unit,
    menuContent: @Composable () -> Unit,
    bottom: @Composable () -> Unit = {}
) {
    val palette = LocalToolsPalette.current
    Surface(color = palette.background) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(54.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    AppIcon(
                        AppIconKind.BACK,
                        tint = palette.onBackground,
                        size = 24.dp,
                        contentDescription = stringResource(R.string.cd_back_to_library)
                    )
                }
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).padding(start = 2.dp, end = 8.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showTocButton) {
                    IconButton(onClick = onToc) {
                        AppIcon(
                            AppIconKind.LIST,
                            tint = palette.onBackground,
                            size = 23.dp,
                            contentDescription = stringResource(R.string.contents)
                        )
                    }
                }
                IconButton(onClick = onSearch) {
                    AppIcon(
                        AppIconKind.SEARCH,
                        tint = palette.onBackground,
                        size = 23.dp,
                        contentDescription = stringResource(R.string.cd_search_in_file)
                    )
                }
                IconButton(onClick = onShare) {
                    AppIcon(
                        AppIconKind.SHARE,
                        tint = palette.onBackground,
                        size = 22.dp,
                        contentDescription = stringResource(R.string.cd_share_file)
                    )
                }
                Box {
                    IconButton(onClick = onMoreClick) {
                        AppIcon(
                            AppIconKind.MORE,
                            tint = palette.onBackground,
                            size = 23.dp,
                            contentDescription = stringResource(R.string.cd_more_actions)
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = onDismissMenu) {
                        menuContent()
                    }
                }
            }
            bottom()
            HorizontalDivider(color = palette.outline, thickness = 0.75.dp)
        }
    }
}

// --------------------------------------------------------------- search bar

@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    currentMatch: Int,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalToolsPalette.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .weight(1f)
                .clip(ToolsDimens.fieldShape)
                .background(palette.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 2.dp)
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).padding(vertical = 7.dp),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onBackground),
                cursorBrush = SolidColor(palette.onBackground),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onNext() }),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_file),
                                style = MaterialTheme.typography.bodyMedium.copy(color = palette.secondary)
                            )
                        }
                        inner()
                    }
                }
            )
        }
        if (query.isNotEmpty()) {
            Text(
                text = when {
                    matchCount == 0 -> "0"
                    currentMatch < 0 -> "–/$matchCount"
                    else -> "${currentMatch + 1}/$matchCount"
                },
                modifier = Modifier.padding(start = 10.dp),
                style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
            )
        }
        IconButton(onClick = onPrevious, enabled = matchCount > 0) {
            AppIcon(
                AppIconKind.CHEVRON_UP,
                tint = if (matchCount > 0) palette.onBackground else palette.secondary.copy(alpha = 0.35f),
                size = 22.dp,
                contentDescription = stringResource(R.string.cd_previous_match)
            )
        }
        IconButton(onClick = onNext, enabled = matchCount > 0) {
            AppIcon(
                AppIconKind.CHEVRON_DOWN,
                tint = if (matchCount > 0) palette.onBackground else palette.secondary.copy(alpha = 0.35f),
                size = 22.dp,
                contentDescription = stringResource(R.string.cd_next_match)
            )
        }
        IconButton(onClick = onClose) {
            AppIcon(
                AppIconKind.CLOSE,
                tint = palette.onBackground,
                size = 21.dp,
                contentDescription = stringResource(R.string.cd_close_search)
            )
        }
    }
}

// ----------------------------------------------------------- segmented input

@Composable
fun SegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    Row(
        modifier = modifier
            .clip(ToolsDimens.pillShape)
            .background(palette.surfaceVariant)
            .padding(3.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(ToolsDimens.pillShape)
                    .background(if (selected) palette.onBackground else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab) { onSelect(index) }
                    .heightIn(min = ToolsDimens.minTouchTarget - 6.dp)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = if (selected) palette.background else palette.secondary)
                )
            }
        }
    }
}

/** Quiet centred empty state: a small icon over a serif italic line. */
@Composable
fun EmptyState(text: String, icon: AppIconKind, modifier: Modifier = Modifier) {
    val palette = LocalToolsPalette.current
    Column(
        modifier = modifier.fillMaxWidth().padding(top = 30.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(palette.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(icon, tint = palette.secondary, size = 24.dp)
        }
        Text(
            text = text,
            modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.headlineMedium.copy(fontStyle = FontStyle.Italic, color = palette.secondary),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SectionLabel(text: String) {
    val palette = LocalToolsPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.5.sp,
            color = palette.secondary,
        )
    )
}

// -------------------------------------------------------------- settings sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    onThemeMode: (ThemeMode) -> Unit,
    onFontSize: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalToolsPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
        contentColor = palette.onBackground,
        shape = ToolsDimens.sheetShape
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 26.dp)
        ) {
            Text(
                text = stringResource(R.string.settings),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, color = palette.onBackground)
            )
            Text(
                text = stringResource(R.string.settings_subtitle),
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
            )

            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("THEME")
                Spacer(Modifier.weight(1f))
                Text(
                    text = when (settings.themeMode) {
                        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                        ThemeMode.DARK -> stringResource(R.string.theme_dark)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
                )
            }
            PaperCard(modifier = Modifier.padding(top = 10.dp)) {
                SegmentedControl(
                    labels = listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                    selectedIndex = settings.themeMode.ordinal,
                    onSelect = { onThemeMode(ThemeMode.entries[it]) },
                    modifier = Modifier.fillMaxWidth().padding(6.dp)
                )
            }

            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("TEXT SIZE")
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${settings.fontSize} sp",
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
                )
            }
            PaperCard(modifier = Modifier.padding(top = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "A",
                    modifier = Modifier.width(28.dp),
                    style = MaterialTheme.typography.displayMedium.copy(color = palette.secondary)
                )
                Slider(
                    value = settings.fontSize.toFloat(),
                    onValueChange = { onFontSize(it.roundToInt()) },
                    modifier = Modifier.weight(1f),
                    valueRange = 15f..23f,
                    steps = 7
                )
                Text(
                    text = "A",
                    modifier = Modifier.width(32.dp),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, color = palette.onBackground),
                    textAlign = androidx.compose.ui.text.style.TextAlign.End
                )
            }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = palette.outline, thickness = 1.dp)
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                Text(
                    text = stringResource(R.string.brand_name),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, color = palette.onBackground)
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = BuildConfig.VERSION_NAME,
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
                )
            }
        }
    }
}

// ----------------------------------------------------------------- TOC sheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TocSheet(
    headings: List<HeadingRef>,
    onPick: (HeadingRef) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalToolsPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.background,
        contentColor = palette.onBackground,
        shape = ToolsDimens.sheetShape
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 22.dp)
        ) {
            Text(
                text = stringResource(R.string.contents),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = palette.onBackground)
            )
            Text(
                text = when (headings.size) {
                    1 -> "1 heading"
                    else -> "${headings.size} headings"
                },
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
            )
            Spacer(Modifier.height(12.dp))
            if (headings.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_headings),
                    style = MaterialTheme.typography.headlineMedium.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                )
            } else {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
                    itemsIndexed(headings, key = { _, heading -> heading.blockIndex }) { index, heading ->
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onPick(heading) }
                                    .padding(
                                        start = ((heading.level - 1).coerceAtLeast(0) * 16).dp,
                                        top = 11.dp,
                                        bottom = 11.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = heading.title,
                                    modifier = Modifier.weight(1f),
                                    style = if (heading.level <= 2) {
                                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, color = palette.onBackground)
                                    } else {
                                        MaterialTheme.typography.bodyMedium.copy(color = palette.onBackground)
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (index < headings.lastIndex) {
                                HorizontalDivider(color = palette.outline, thickness = 0.75.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Opens an http(s) link in a Chrome Custom Tab (matching the reader) and
 * falls back to a plain VIEW intent when no Custom Tabs provider exists.
 * Returns false when no app can handle the link.
 */
fun openInBrowser(context: Context, rawUrl: String): Boolean {
    val uri = runCatching { rawUrl.trim().toUri() }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "http" && scheme != "https" && scheme != "mailto") return false
    return try {
        if (scheme == "http" || scheme == "https") {
            CustomTabsIntent.Builder().build().launchUrl(context, uri)
        } else {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
        true
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (_: Exception) {
            false
        }
    }
}
