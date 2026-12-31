package com.fynks.tools.ui

import androidx.core.net.toUri
import androidx.compose.ui.res.stringResource
import com.fynks.tools.R

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.fynks.tools.core.LoadedDocument
import com.fynks.tools.core.containsQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The Read tab: Md's library and reader, unchanged in behaviour. Sandboxed
 * inside the Tools scaffold: the app-level shell owns the bottom bar and
 * snackbar, this tab owns document state (search, contents, source mode).
 */
@Composable
fun ReaderTab(
    viewModel: ReaderViewModel,
    ui: ReaderViewModel.UiState,
    onSettings: () -> Unit,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    val context = LocalContext.current
    val shareChooserText = stringResource(R.string.share_file_chooser)
    val shareFailedText = stringResource(R.string.reader_share_failed)
    val anchorLinkText = stringResource(R.string.reader_anchor_link)
    val openLinkFailedText = stringResource(R.string.reader_open_link_failed)
    val clipboardEmptyText = stringResource(R.string.clipboard_empty)
    val markdownCopiedText = stringResource(R.string.markdown_copied)
    val scope = rememberCoroutineScope()

    val document = ui.document
    val showDocument = ui.showDocument && document != null

    var showToc by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var currentMatch by rememberSaveable { mutableIntStateOf(-1) }
    var pendingScrollBlock by remember { mutableStateOf<Int?>(null) }

    val previewState = rememberLazyListState()
    val sourceState = rememberLazyListState()

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.openUri(uri)
    }

    // New document: start at the top with a clean search. Resets come first:
    // scrollToItem suspends until its list is composed, which for the hidden
    // mode (source while reading) may be a long time.
    LaunchedEffect(document?.path) {
        searchOpen = false
        query = ""
        showToc = false
        previewState.scrollToItem(0)
        sourceState.scrollToItem(0)
    }
    LaunchedEffect(query, document?.path, ui.sourceMode) {
        currentMatch = -1
    }
    LaunchedEffect(showDocument) {
        if (!showDocument) {
            searchOpen = false
            query = ""
            currentMatch = -1
            showToc = false
            menuOpen = false
            pendingScrollBlock = null
        }
    }
    // When the contents sheet jumps from Source mode to Read mode, wait for
    // the preview list to be composed before scrolling to the heading.
    LaunchedEffect(ui.sourceMode) {
        if (!ui.sourceMode) {
            pendingScrollBlock?.let { blockIndex ->
                pendingScrollBlock = null
                previewState.animateScrollToItem(blockIndex + 1, -24)
            }
        }
    }

    val sourceLines = remember(document?.source) {
        document?.source?.split("\n") ?: emptyList()
    }
    val matches = remember(document, query, ui.sourceMode, sourceLines) {
        when {
            document == null || query.isBlank() -> emptyList()
            ui.sourceMode -> sourceLines.indices.filter {
                sourceLines[it].contains(query, ignoreCase = true)
            }
            else -> document.blocks.indices.filter { document.blocks[it].containsQuery(query) }
        }
    }

    fun scrollToMatch(position: Int) {
        val target = matches.getOrNull(position) ?: return
        scope.launch {
            if (ui.sourceMode) {
                sourceState.animateScrollToItem(target, -24)
            } else {
                previewState.animateScrollToItem(target + 1, -24)
            }
        }
    }

    fun goToMatch(delta: Int) {
        if (matches.isEmpty()) return
        currentMatch = if (currentMatch < 0) {
            if (delta >= 0) 0 else matches.lastIndex
        } else {
            (currentMatch + delta + matches.size) % matches.size
        }
        scrollToMatch(currentMatch)
    }

    fun shareDocument() {
        val current = ui.document ?: return
        scope.launch {
            try {
                val uri = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                    val safeName = current.name
                        .replace(Regex("[^A-Za-z0-9._-]+"), "_")
                        .ifBlank { "document.md" }
                    val target = File(dir, if (safeName.endsWith(".md", ignoreCase = true)) safeName else "$safeName.md")
                    target.writeText(current.source)
                    FileProvider.getUriForFile(context, "${context.packageName}.files", target)
                }
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/markdown"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, current.name)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(sendIntent, shareChooserText))
            } catch (_: Exception) {
                showMessage(shareFailedText)
            }
        }
    }

    fun openLink(raw: String) {
        val uri = runCatching { raw.trim().toUri() }.getOrNull() ?: return
        if (uri.scheme == null) {
            showMessage(anchorLinkText)
            return
        }
        if (!openInBrowser(context, raw)) {
            showMessage(openLinkFailedText)
        }
    }

    fun pasteClipboardText() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = clipboard?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
        if (text.isNullOrBlank()) {
            showMessage(clipboardEmptyText)
        } else {
            viewModel.openSharedText(text)
        }
    }

    BackHandler(enabled = searchOpen || (showDocument && !showToc)) {
        if (searchOpen) {
            searchOpen = false
            query = ""
        } else {
            viewModel.backToLibrary()
        }
    }

    val activeListState = if (ui.sourceMode) sourceState else previewState
    val progress by remember(activeListState, document?.blocks?.size, ui.sourceMode, sourceLines.size) {
        derivedStateOf {
            val total = activeListState.layoutInfo.totalItemsCount
            if (total <= 1) {
                0f
            } else {
                (activeListState.firstVisibleItemIndex.toFloat() / (total - 1).toFloat())
                    .coerceIn(0f, 1f)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        if (showDocument && document != null) {
            ReaderTopBar(
                title = document.name,
                showTocButton = document.headings.isNotEmpty(),
                menuExpanded = menuOpen,
                onBack = { viewModel.backToLibrary() },
                onToc = { showToc = true },
                onSearch = { searchOpen = true },
                onShare = { shareDocument() },
                onMoreClick = { menuOpen = true },
                onDismissMenu = { menuOpen = false },
                menuContent = {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_open_file)) },
                        onClick = {
                            menuOpen = false
                            filePicker.launch(arrayOf("*/*"))
                        }
                    )
                    if (document.name != "Welcome to Tools.md") {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.welcome_guide)) },
                            onClick = {
                                menuOpen = false
                                viewModel.openWelcome()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings)) },
                        onClick = {
                            menuOpen = false
                            onSettings()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_copy_markdown)) },
                        onClick = {
                            menuOpen = false
                            copyPlainText(context, document.source, "Markdown")
                            showMessage(markdownCopiedText)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_share)) },
                        onClick = {
                            menuOpen = false
                            shareDocument()
                        }
                    )
                },
                bottom = {
                    Column(Modifier.fillMaxWidth()) {
                        if (searchOpen) {
                            SearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                matchCount = matches.size,
                                currentMatch = currentMatch.coerceAtLeast(0),
                                onNext = { goToMatch(1) },
                                onPrevious = { goToMatch(-1) },
                                onClose = {
                                    searchOpen = false
                                    query = ""
                                }
                            )
                        } else {
                            SegmentedControl(
                                labels = listOf(stringResource(R.string.mode_read), stringResource(R.string.mode_source)),
                                selectedIndex = if (ui.sourceMode) 1 else 0,
                                onSelect = { viewModel.setSourceMode(it == 1) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 48.dp, vertical = 8.dp)
                            )
                        }
                        Box(Modifier.fillMaxWidth().height(2.dp)) {
                            if (progress > 0f) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(progress)
                                        .fillMaxHeight()
                                        .background(palette.onBackground.copy(alpha = 0.7f))
                                )
                            }
                        }
                    }
                }
            )
        } else {
            BrandTopBar(onSettings = onSettings)
        }

        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (showDocument && document != null) {
                // Keying by path drops per-document UI state (task ticks,
                // code/table scroll positions) when the file changes; the
                // list states themselves live above this and are reset
                // explicitly in the LaunchedEffect on document.path.
                key(document.path ?: document.name) {
                    DocumentScreen(
                        document = document,
                        sourceMode = ui.sourceMode,
                        fontSizeSp = ui.settings.fontSize,
                        query = query,
                        previewState = previewState,
                        sourceState = sourceState,
                        onOpenLink = { openLink(it) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                HomeScreen(
                    recents = ui.recents,
                    onOpenFile = { filePicker.launch(arrayOf("*/*")) },
                    onOpenWelcome = { viewModel.openWelcome() },
                    onPasteText = { pasteClipboardText() },
                    onOpenRecent = { entry -> viewModel.openPath(entry.path, entry.originalUri, entry.name) },
                    onRemoveRecent = { entry -> viewModel.removeRecent(entry) },
                    onClearRecents = { viewModel.clearRecents() },
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (ui.loading) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(palette.onBackground.copy(alpha = 0.55f))
                )
            }
        }
    }

    if (showToc && document != null) {
        TocSheet(
            headings = document.headings,
            onPick = { heading ->
                showToc = false
                if (ui.sourceMode) {
                    pendingScrollBlock = heading.blockIndex
                    viewModel.setSourceMode(false)
                } else {
                    scope.launch {
                        previewState.animateScrollToItem(heading.blockIndex + 1, -24)
                    }
                }
            },
            onDismiss = { showToc = false }
        )
    }
}

@Composable
private fun DocumentScreen(
    document: LoadedDocument,
    sourceMode: Boolean,
    fontSizeSp: Int,
    query: String,
    previewState: LazyListState,
    sourceState: LazyListState,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    if (sourceMode) {
        SourceView(
            source = document.source,
            listState = sourceState,
            fontSizeSp = fontSizeSp,
            query = query,
            modifier = modifier
        )
        return
    }

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        state = previewState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = bottomInset + 44.dp)
    ) {
        item(key = "meta") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = document.name.uppercase(),
                        modifier = Modifier.padding(top = 16.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                            color = palette.secondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val wordLabel = if (document.wordCount == 1) "word" else "words"
                    Text(
                        text = "${formatBytes(document.sizeBytes)} · ${document.wordCount} $wordLabel · ${document.readingMinutes} min read",
                        modifier = Modifier.padding(top = 5.dp, bottom = 14.dp),
                        style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
                    )
                }
            }
        }

        if (document.blocks.isEmpty()) {
            item(key = "empty") {
                Box(
                    Modifier.fillMaxWidth().padding(top = 48.dp, start = 24.dp, end = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.empty_file),
                        style = MaterialTheme.typography.headlineMedium.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = palette.secondary)
                    )
                }
            }
        } else {
            itemsIndexed(document.blocks, key = { index, _ -> index }) { _, block ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    ) {
                        BlockView(
                            block = block,
                            fontSizeSp = fontSizeSp,
                            query = query,
                            onOpenLink = onOpenLink
                        )
                    }
                }
            }
        }
    }
}
