package com.fynks.tools.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fynks.tools.core.AppSettings
import com.fynks.tools.core.HtmlExporter
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.SavedLink
import com.fynks.tools.core.ThemeMode
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * The Links tab: linked's library, search, add/delete flows, metadata cards
 * and HTML export, drawn in Md's visual language (warm paper, hairline
 * rules, serif headlines). Page preview images are metadata only and are
 * never downloaded, exactly as in linked.
 */
@Composable
fun LinksTab(
    viewModel: LinksViewModel,
    state: LinksUiState,
    settings: AppSettings,
    onThemeMode: (ThemeMode) -> Unit,
    onFontSize: (Int) -> Unit,
    onRestoreLastFile: (Boolean) -> Unit,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    val context = LocalContext.current
    var showSettings by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }

    val openLink: (SavedLink) -> Unit = { link ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
        } catch (_: Exception) {
            showMessage("No app can open this link")
        }
    }

    BackHandler(
        enabled = state.searchVisible && !state.addDialogVisible &&
            !state.deleteDialogVisible && state.linkPendingDeletion == null
    ) {
        viewModel.setSearchVisible(false)
    }

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        BrandTopBar(
            onSettings = { showSettings = true },
            trailingActions = {
                IconButton(onClick = { viewModel.setSearchVisible(!state.searchVisible) }) {
                    AppIcon(
                        kind = if (state.searchVisible) AppIconKind.CLOSE else AppIconKind.SEARCH,
                        tint = palette.onBackground,
                        size = 22.dp,
                        contentDescription = if (state.searchVisible) "Close search" else "Search links"
                    )
                }
            }
        )

        if (state.searchVisible) {
            LinkSearchField(
                query = state.query,
                onQueryChange = viewModel::setQuery,
                onClose = { viewModel.setSearchVisible(false) }
            )
        }

        val visibleLinks = remember(state.links, state.query) { state.visibleLinks }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Saved links.",
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 31.sp,
                        lineHeight = 38.sp,
                        color = palette.onBackground
                    )
                )
            }
            item {
                Text(
                    text = if (state.links.isEmpty()) {
                        "Share a link here, or add one below. Links stay on this device."
                    } else {
                        "${savedLinkCountLabel(state.links.size)} · Tap to open, long press to delete."
                    },
                    modifier = Modifier.padding(top = 10.dp, bottom = 20.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = palette.secondary
                    )
                )
            }
            item {
                Button(
                    onClick = { viewModel.setAddDialogVisible(true) },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.onBackground,
                        contentColor = palette.background
                    )
                ) {
                    AppIcon(AppIconKind.ADD, tint = palette.background, size = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Add a link",
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    )
                }
            }

            if (state.links.isEmpty()) {
                item {
                    Text(
                        text = "No saved links yet. Shared links land here.",
                        modifier = Modifier.padding(top = 28.dp),
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = palette.secondary
                        )
                    )
                }
            } else if (visibleLinks.isEmpty()) {
                item {
                    Text(
                        text = "No matching links. Try a different word.",
                        modifier = Modifier.padding(top = 28.dp),
                        style = TextStyle(
                            fontFamily = FontFamily.Serif,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = palette.secondary
                        )
                    )
                }
            } else {
                items(visibleLinks, key = { it.id }) { link ->
                    LinkCard(
                        link = link,
                        onOpen = { openLink(link) },
                        onDelete = { viewModel.requestDeleteLink(link) }
                    )
                }

                item {
                    Spacer(Modifier.height(10.dp))
                    SectionLabel("LINK TOOLS")
                }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.outline),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Column {
                            ToolActionRow(
                                icon = AppIconKind.EXPORT,
                                title = "Export HTML",
                                subtitle = if (state.exportInProgress) {
                                    "Saving HTML file"
                                } else {
                                    "Save all links as one HTML file"
                                },
                                enabled = !state.exportInProgress,
                                onClick = { exportLauncher.launch(HtmlExporter.fileName()) }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 56.dp),
                                color = palette.outline,
                                thickness = 1.dp
                            )
                            ToolActionRow(
                                icon = AppIconKind.COPY,
                                title = "Copy all links",
                                subtitle = "One URL per line, to the clipboard",
                                enabled = true,
                                onClick = {
                                    copyPlainText(context, HtmlExporter.urls(state.links), "Links")
                                    showMessage("Links copied.")
                                }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 56.dp),
                                color = palette.outline,
                                thickness = 1.dp
                            )
                            ToolActionRow(
                                icon = AppIconKind.DELETE,
                                title = "Delete all links",
                                subtitle = "Remove every saved link",
                                enabled = true,
                                destructive = true,
                                onClick = { viewModel.setDeleteDialogVisible(true) }
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Links stay on your device · No account needed",
                    modifier = Modifier.fillMaxWidth().padding(top = 26.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.5.sp,
                        color = palette.secondary
                    ),
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            onThemeMode = onThemeMode,
            onFontSize = onFontSize,
            onRestoreLastFile = onRestoreLastFile,
            onDismiss = { showSettings = false }
        )
    }
    if (state.addDialogVisible) {
        AddLinkDialog(
            onDismiss = { viewModel.setAddDialogVisible(false) },
            onAdd = viewModel::addLink
        )
    }
    if (state.deleteDialogVisible) {
        DeleteAllDialog(
            onDismiss = { viewModel.setDeleteDialogVisible(false) },
            onConfirm = viewModel::deleteAll
        )
    }
    state.linkPendingDeletion?.let { link ->
        DeleteLinkDialog(
            link = link,
            onDismiss = viewModel::dismissDeleteLink,
            onConfirm = { viewModel.removeLink(link.id) }
        )
    }
}

internal fun savedLinkCountLabel(count: Int): String =
    if (count == 1) "1 saved link" else "$count saved links"

@Composable
private fun LinkSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalToolsPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceVariant)
                .padding(horizontal = 12.dp, vertical = 2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(AppIconKind.SEARCH, tint = palette.secondary, size = 18.dp)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 15.sp,
                            color = palette.onBackground
                        ),
                        cursorBrush = SolidColor(palette.onBackground),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Search,
                            keyboardType = KeyboardType.Text
                        ),
                        decorationBox = { inner ->
                            Box {
                                if (query.isEmpty()) {
                                    Text(
                                        text = "Search links",
                                        style = TextStyle(
                                            fontFamily = FontFamily.SansSerif,
                                            fontSize = 15.sp,
                                            color = palette.secondary
                                        )
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(36.dp)
                    ) {
                        AppIcon(
                            AppIconKind.CLOSE,
                            tint = palette.secondary,
                            size = 17.dp,
                            contentDescription = "Clear search"
                        )
                    }
                }
            }
        }
        IconButton(onClick = onClose) {
            AppIcon(
                AppIconKind.CLOSE,
                tint = palette.onBackground,
                size = 21.dp,
                contentDescription = "Close search"
            )
        }
    }
}

@Composable
private fun LinkCard(
    link: SavedLink,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalToolsPalette.current
    val site = remember(link.siteName, link.url) {
        link.siteName.ifBlank { domainFromUrl(link.url) }
    }
    val date = remember(link.createdAt) { formatLinkDate(link.createdAt) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClickLabel = "Open link",
                onLongClickLabel = "Delete link",
                onClick = onOpen,
                onLongClick = onDelete
            ),
        shape = RoundedCornerShape(12.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.outline),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (site.isNotEmpty()) {
                    Text(
                        text = site.uppercase(),
                        modifier = Modifier.weight(1f),
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            letterSpacing = 1.4.sp,
                            color = palette.secondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                AppIcon(
                    AppIconKind.OPEN,
                    tint = palette.secondary,
                    size = 18.dp,
                    contentDescription = "Open link"
                )
            }
            Text(
                text = link.title,
                modifier = Modifier.padding(top = 6.dp),
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    color = palette.onBackground
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (link.description.isNotBlank()) {
                Text(
                    text = link.description,
                    modifier = Modifier.padding(top = 4.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = palette.secondary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = link.url,
                modifier = Modifier.padding(top = 8.dp),
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = palette.secondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (date.isNotEmpty()) {
                Text(
                    text = date,
                    modifier = Modifier.padding(top = 10.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 11.sp,
                        letterSpacing = 0.6.sp,
                        color = palette.secondary
                    )
                )
            }
        }
    }
}

private fun domainFromUrl(url: String): String = try {
    URI(url).host?.removePrefix("www.").orEmpty()
} catch (_: Exception) {
    ""
}

private fun formatLinkDate(millis: Long): String {
    if (millis <= 0L) return ""
    val date = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    val sameDay = date.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        date.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return "Today"
    return SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
}

@Composable
private fun ToolActionRow(
    icon: AppIconKind,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    val palette = LocalToolsPalette.current
    val tint = if (destructive) palette.error else palette.onBackground
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(kind = icon, tint = tint, size = 22.dp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp)
        ) {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = tint
                )
            )
            Text(
                text = subtitle,
                modifier = Modifier.padding(top = 3.dp),
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp,
                    color = palette.secondary
                )
            )
        }
    }
}

@Composable
private fun AddLinkDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var url by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    val palette = LocalToolsPalette.current
    val titleFocus = remember { FocusRequester() }
    val saveLink = {
        if (LinkCanonicalizer.normalize(url) == null) {
            showError = true
        } else {
            onAdd(url, title)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        title = {
            Text(
                text = "Add a link",
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    color = palette.onBackground
                )
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { newValue ->
                        url = newValue
                        showError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("URL") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    isError = showError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { titleFocus.requestFocus() }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.onBackground,
                        unfocusedBorderColor = palette.outline,
                        cursorColor = palette.onBackground,
                        focusedLabelColor = palette.onBackground,
                        unfocusedLabelColor = palette.secondary
                    )
                )
                if (showError) {
                    Text(
                        text = "Enter a valid http or https link",
                        modifier = Modifier.padding(top = 8.dp),
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 13.sp,
                            color = palette.error
                        )
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(titleFocus)
                        .padding(top = 12.dp),
                    label = { Text("Title") },
                    placeholder = { Text("Optional") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { saveLink() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.onBackground,
                        unfocusedBorderColor = palette.outline,
                        cursorColor = palette.onBackground,
                        focusedLabelColor = palette.onBackground,
                        unfocusedLabelColor = palette.secondary
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = saveLink) {
                Text("Save", color = palette.onBackground)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.secondary)
            }
        }
    )
}

@Composable
private fun DeleteLinkDialog(
    link: SavedLink,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalToolsPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        title = {
            Text(
                text = "Delete this link?",
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    color = palette.onBackground
                )
            )
        },
        text = {
            Column {
                Text(
                    link.title,
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        color = palette.onBackground
                    )
                )
                Text(
                    text = link.url,
                    modifier = Modifier.padding(top = 8.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp,
                        color = palette.secondary
                    )
                )
                Text(
                    text = "This removes the link from this device.",
                    modifier = Modifier.padding(top = 10.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.sp,
                        color = palette.secondary
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = palette.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.secondary)
            }
        }
    )
}

@Composable
private fun DeleteAllDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalToolsPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        title = {
            Text(
                text = "Delete all links?",
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    color = palette.onBackground
                )
            )
        },
        text = {
            Text(
                "This removes every saved link from this device.",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 14.sp,
                    color = palette.secondary
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete all", color = palette.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.secondary)
            }
        }
    )
}
