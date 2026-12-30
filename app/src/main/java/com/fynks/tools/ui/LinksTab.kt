package com.fynks.tools.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fynks.tools.core.HtmlExporter
import com.fynks.tools.core.LinkCanonicalizer
import com.fynks.tools.core.SavedLink

/**
 * The Links tab: linked's library, search, add/delete flows, metadata cards
 * and HTML export, drawn in Md's visual language (warm paper, hairline
 * rules, serif headlines). Cards show only title, description, and the link
 * URL.
 */
@Composable
fun LinksTab(
    viewModel: LinksViewModel,
    state: LinksUiState,
    onSettings: () -> Unit,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }

    // */* stays in the list: some file managers report .html files with a
    // generic or missing MIME type, and anything unparsable is reported.
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importHtml(uri)
    }

    val openLink: (SavedLink) -> Unit = { link ->
        if (!openInBrowser(context, link.url)) {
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
            onSettings = onSettings,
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
            modifier = Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenHeadline("Saved links.")
            }
            item {
                ScreenSubhead(
                    text = if (state.links.isEmpty()) {
                        "Links shared to Tools appear here."
                    } else {
                        "${savedLinkCountLabel(state.links.size)} · Tap to open, long-press to delete."
                    },
                    modifier = Modifier.padding(top = 10.dp, bottom = 20.dp)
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
                        text = "No saved links yet.",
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
                    Column {
                        Text(
                            text = "No matching links.",
                            modifier = Modifier.padding(top = 28.dp),
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = palette.secondary
                            )
                        )
                        TextButton(
                            onClick = { viewModel.setQuery("") },
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = "Clear search",
                                style = TextStyle(
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = palette.onBackground
                                )
                            )
                        }
                    }
                }
            } else {
                items(visibleLinks, key = { it.id }, contentType = { "link" }) { link ->
                    LinkCard(
                        link = link,
                        onOpen = { openLink(link) },
                        onDelete = { viewModel.requestDeleteLink(link) },
                        modifier = Modifier.animateItem()
                    )
                }
            }

            // Link tools are always shown: importing is how an empty
            // library gets its first links. Export/delete enable only
            // once something is saved.
            item {
                Spacer(Modifier.height(10.dp))
                SectionLabel("LINK TOOLS")
            }
            item {
                PaperCard {
                    Column {
                        ToolActionRow(
                            icon = AppIconKind.IMPORT,
                            title = "Import HTML",
                            subtitle = if (state.importInProgress) {
                                "Reading HTML file"
                            } else {
                                "Save links from an HTML file"
                            },
                            enabled = !state.importInProgress,
                            onClick = {
                                importLauncher.launch(
                                    arrayOf("text/html", "application/xhtml+xml", "*/*")
                                )
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 56.dp),
                            color = palette.outline,
                            thickness = 1.dp
                        )
                        ToolActionRow(
                            icon = AppIconKind.EXPORT,
                            title = "Export HTML",
                            subtitle = if (state.exportInProgress) {
                                "Saving HTML file"
                            } else {
                                "Save all links as one HTML file"
                            },
                            enabled = state.links.isNotEmpty() && !state.exportInProgress,
                            onClick = { exportLauncher.launch(HtmlExporter.fileName()) }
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
                            enabled = state.links.isNotEmpty(),
                            destructive = true,
                            onClick = { viewModel.setDeleteDialogVisible(true) }
                        )
                    }
                }
            }

        }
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
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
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
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).padding(vertical = 9.dp),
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
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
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
                    IconButton(onClick = { onQueryChange("") }) {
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
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    PaperCard(
        modifier = modifier.combinedClickable(
            onClickLabel = "Open link",
            onLongClickLabel = "Delete link",
            onClick = onOpen,
            onLongClick = onDelete
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = link.title,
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
        }
    }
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

/** One dialog shell (title, confirm, cancel) with the palette applied once. */
@Composable
private fun ToolsAlertDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    confirmDestructive: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = LocalToolsPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.background,
        title = {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    color = palette.onBackground
                )
            )
        },
        text = content,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (confirmDestructive) palette.error else palette.onBackground)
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
private fun AddLinkDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var url by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var showError by rememberSaveable { mutableStateOf(false) }
    val palette = LocalToolsPalette.current
    val context = LocalContext.current
    val titleFocus = remember { FocusRequester() }
    val urlFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { urlFocus.requestFocus() }
    fun normalizeInput(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        return candidate.takeIf { LinkCanonicalizer.normalize(it) != null }
    }
    fun saveLink() {
        val normalized = normalizeInput(url)
        if (normalized == null) {
            showError = true
        } else {
            onAdd(normalized, title)
        }
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.onBackground,
        unfocusedBorderColor = palette.outline,
        cursorColor = palette.onBackground,
        focusedLabelColor = palette.onBackground,
        unfocusedLabelColor = palette.secondary
    )

    ToolsAlertDialog(
        title = "Add a link",
        onDismiss = onDismiss,
        confirmLabel = "Save",
        onConfirm = { saveLink() }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = url,
                onValueChange = { newValue ->
                    url = newValue
                    showError = false
                },
                modifier = Modifier.fillMaxWidth().focusRequester(urlFocus),
                label = { Text("URL") },
                placeholder = { Text("https://example.com") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                isError = showError,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(onNext = { titleFocus.requestFocus() }),
                colors = fieldColors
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
            TextButton(
                onClick = {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val pasted = clipboard?.primaryClip
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)
                        ?.coerceToText(context)
                        ?.toString()
                    val text = pasted?.trim().orEmpty()
                    val candidate = LinkCanonicalizer.extractUrl(text)
                        ?: text.takeIf { it.isNotEmpty() && !it.any { ch -> ch.isWhitespace() } }
                    if (candidate != null) {
                        url = candidate
                        showError = false
                    }
                },
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text(
                    text = "Paste",
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = palette.onBackground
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
                colors = fieldColors
            )
        }
    }
}

@Composable
private fun DeleteLinkDialog(
    link: SavedLink,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalToolsPalette.current
    ToolsAlertDialog(
        title = "Delete this link?",
        onDismiss = onDismiss,
        confirmLabel = "Delete",
        onConfirm = onConfirm,
        confirmDestructive = true
    ) {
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
                text = "The link will be removed.",
                modifier = Modifier.padding(top = 10.dp),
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
private fun DeleteAllDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalToolsPalette.current
    ToolsAlertDialog(
        title = "Delete all links?",
        onDismiss = onDismiss,
        confirmLabel = "Delete all",
        onConfirm = onConfirm,
        confirmDestructive = true
    ) {
        Text(
            "Every saved link will be removed.",
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 14.sp,
                color = palette.secondary
            )
        )
    }
}
