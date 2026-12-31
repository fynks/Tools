package com.fynks.tools.ui

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.res.stringResource
import com.fynks.tools.R

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fynks.tools.core.RecentEntry

@Composable
fun HomeScreen(
    recents: List<RecentEntry>,
    onOpenFile: () -> Unit,
    onOpenWelcome: () -> Unit,
    onPasteText: () -> Unit,
    onOpenRecent: (RecentEntry) -> Unit,
    onRemoveRecent: (RecentEntry) -> Unit,
    onClearRecents: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    var confirmClear by remember { mutableStateOf(false) }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier.widthIn(max = ToolsDimens.contentMaxWidth).fillMaxSize(),
        contentPadding = PaddingValues(start = ToolsDimens.screenPadding, end = ToolsDimens.screenPadding, top = ToolsDimens.screenTop, bottom = ToolsDimens.screenBottom)
    ) {
        item {
            ScreenHeadline(stringResource(R.string.read_headline))
        }
        item {
            ScreenSubhead(
                text = stringResource(R.string.read_subhead),
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
            )
        }
        item {
            Button(
                onClick = onOpenFile,
                modifier = Modifier.fillMaxWidth().heightIn(min = ToolsDimens.primaryButtonHeight),
                shape = ToolsDimens.buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.onBackground,
                    contentColor = palette.background
                )
            ) {
                AppIcon(AppIconKind.DOCUMENT, tint = palette.background, size = 20.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.open_file),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
        item {
            Row(Modifier.padding(top = 6.dp)) {
                TextButton(onClick = onOpenWelcome) {
                    Text(
                        text = stringResource(R.string.welcome_guide),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground)
                    )
                }
                TextButton(onClick = onPasteText) {
                    Text(
                        text = stringResource(R.string.paste_text),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground)
                    )
                }
            }
        }

        if (recents.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("RECENT")
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { confirmClear = true }) {
                        Text(
                            text = stringResource(R.string.clear),
                            style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
                        )
                    }
                }
            }
            items(recents, key = { it.path }, contentType = { "recent" }) { entry ->
                Column(modifier = Modifier.animateItem()) {
                    RecentRow(
                        entry = entry,
                        onOpen = { onOpenRecent(entry) },
                        onRemove = { onRemoveRecent(entry) }
                    )
                    HorizontalDivider(color = palette.outline, thickness = 0.75.dp)
                }
            }
        } else {
            item {
                EmptyState(text = stringResource(R.string.no_recent_files), icon = AppIconKind.DOCUMENT)
            }
        }

    }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = palette.background,
        shape = ToolsDimens.dialogShape,
            title = {
                Text(
                    text = stringResource(R.string.clear_recents_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = palette.onBackground)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.clear_recents_text),
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearRecents()
                    }
                ) {
                    Text(stringResource(R.string.clear), color = palette.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.cancel), color = palette.secondary)
                }
            }
        )
    }
}


@Composable
private fun RecentRow(
    entry: RecentEntry,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalToolsPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceVariant)
                .border(1.dp, palette.outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(AppIconKind.DOCUMENT, tint = palette.onBackground, size = 20.dp)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatBytes(entry.sizeBytes)} · ${formatOpenedDate(entry.lastOpened)}",
                modifier = Modifier.padding(top = 3.dp),
                style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
            )
        }
        IconButton(onClick = onRemove) {
            AppIcon(
                AppIconKind.CLOSE,
                tint = palette.secondary,
                size = 16.dp,
                contentDescription = stringResource(R.string.cd_remove_recent)
            )
        }
    }
}


@Composable
private fun formatOpenedDate(millis: Long): String =
    if (millis <= 0L) stringResource(R.string.date_recently) else relativeDayLabel(millis, includeYear = false)
