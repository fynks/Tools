package com.fynks.tools.ui

import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import com.fynks.tools.R

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
    val openFailedText = stringResource(R.string.links_open_failed)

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
            showMessage(openFailedText)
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
                        contentDescription = if (state.searchVisible) stringResource(R.string.cd_close_search) else stringResource(R.string.cd_search_links)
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
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = ToolsDimens.contentMaxWidth).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = ToolsDimens.screenPadding, end = ToolsDimens.screenPadding, top = ToolsDimens.screenTop, bottom = ToolsDimens.screenBottom),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenHeadline(stringResource(R.string.links_headline))
            }
            item {
                ScreenSubhead(
                    text = if (state.links.isEmpty()) {
                        stringResource(R.string.links_empty_subhead)
                    } else {
                        "${savedLinkCountLabel(state.links.size)} · Tap to open, long-press to delete."
                    },
                    modifier = Modifier.padding(top = 10.dp, bottom = 20.dp)
                )
            }
            item {
                Button(
                    onClick = { viewModel.setAddDialogVisible(true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = ToolsDimens.primaryButtonHeight),
                    shape = ToolsDimens.buttonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.onBackground,
                        contentColor = palette.background
                    )
                ) {
                    AppIcon(AppIconKind.ADD, tint = palette.background, size = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.links_add),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            if (state.links.isEmpty()) {
                item {
                    EmptyState(text = stringResource(R.string.links_empty), icon = AppIconKind.LINK)
                }
            } else if (visibleLinks.isEmpty()) {
                item {
                    Column {
                        EmptyState(text = stringResource(R.string.links_no_match), icon = AppIconKind.SEARCH)
                        TextButton(
                            onClick = { viewModel.setQuery("") },
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.links_clear_search),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground)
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
                            title = stringResource(R.string.import_html),
                            subtitle = if (state.importInProgress) {
                                stringResource(R.string.import_html_reading)
                            } else {
                                stringResource(R.string.import_html_help)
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
                            title = stringResource(R.string.export_html),
                            subtitle = if (state.exportInProgress) {
                                stringResource(R.string.export_html_saving)
                            } else {
                                stringResource(R.string.export_html_help)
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
                            title = stringResource(R.string.delete_all_links),
                            subtitle = stringResource(R.string.delete_all_links_help),
                            enabled = state.links.isNotEmpty(),
                            destructive = true,
                            onClick = { viewModel.setDeleteDialogVisible(true) }
                        )
                    }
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
                .clip(ToolsDimens.fieldShape)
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
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onBackground),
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
                                        text = stringResource(R.string.links_search_hint),
                                        style = MaterialTheme.typography.bodyMedium.copy(color = palette.secondary)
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
                            contentDescription = stringResource(R.string.links_clear_search)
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
                contentDescription = stringResource(R.string.cd_close_search)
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
            onClickLabel = stringResource(R.string.cd_open_link),
            onLongClickLabel = stringResource(R.string.cd_delete_link),
            onClick = onOpen,
            onLongClick = onDelete
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val host = remember(link.url) { linkHost(link.url) }
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceVariant)
                    .border(1.dp, palette.outline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = host.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        color = palette.onBackground
                    )
                )
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    text = link.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (link.description.isNotBlank()) {
                    Text(
                        text = link.description,
                        modifier = Modifier.padding(top = 3.dp),
                        style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = host.ifBlank { link.url },
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, color = tint)
            )
            Text(
                text = subtitle,
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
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
        shape = ToolsDimens.dialogShape,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = palette.onBackground)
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
                Text(stringResource(R.string.cancel), color = palette.secondary)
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
        title = stringResource(R.string.links_add),
        onDismiss = onDismiss,
        confirmLabel = stringResource(R.string.save),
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
                label = { Text(stringResource(R.string.url_label)) },
                placeholder = { Text(stringResource(R.string.url_placeholder)) },
                singleLine = true,
                shape = ToolsDimens.fieldShape,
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
                    text = stringResource(R.string.invalid_link),
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall.copy(color = palette.error)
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
                    text = stringResource(R.string.paste),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground)
                )
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(titleFocus)
                    .padding(top = 12.dp),
                label = { Text(stringResource(R.string.title_label)) },
                placeholder = { Text(stringResource(R.string.optional)) },
                singleLine = true,
                shape = ToolsDimens.fieldShape,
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
        title = stringResource(R.string.delete_link_title),
        onDismiss = onDismiss,
        confirmLabel = stringResource(R.string.delete),
        onConfirm = onConfirm,
        confirmDestructive = true
    ) {
        Column {
            Text(
                link.title,
                style = MaterialTheme.typography.bodyMedium.copy(color = palette.onBackground)
            )
            Text(
                text = link.url,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
            )
            Text(
                text = stringResource(R.string.delete_link_text),
                modifier = Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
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
        title = stringResource(R.string.delete_all_title),
        onDismiss = onDismiss,
        confirmLabel = stringResource(R.string.delete_all),
        onConfirm = onConfirm,
        confirmDestructive = true
    ) {
        Text(
            stringResource(R.string.delete_all_text),
            style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
        )
    }
}

/** Host of a saved link without "www.", for the monogram and the secondary line. */
internal fun linkHost(url: String): String {
    val host = runCatching { url.trim().toUri().host }.getOrNull().orEmpty()
    return host.removePrefix("www.")
}
