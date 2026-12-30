package com.fynks.tools.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 30.dp)
    ) {
        item {
            ScreenHeadline("Read Markdown files.")
        }
        item {
            ScreenSubhead(
                text = "Open a .md file, or share one here from any app.",
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
            )
        }
        item {
            Button(
                onClick = onOpenFile,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.onBackground,
                    contentColor = palette.background
                )
            ) {
                AppIcon(AppIconKind.DOCUMENT, tint = palette.background, size = 20.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Open file",
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                )
            }
        }
        item {
            Row(Modifier.padding(top = 6.dp)) {
                TextButton(onClick = onOpenWelcome) {
                    Text(
                        text = "Welcome guide",
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = palette.onBackground
                        )
                    )
                }
                TextButton(onClick = onPasteText) {
                    Text(
                        text = "Paste text",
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
                            text = "Clear",
                            style = TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                color = palette.secondary
                            )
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
                Text(
                    text = "No recent files yet.",
                    modifier = Modifier.padding(top = 30.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = palette.secondary
                    )
                )
            }
        }

    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = palette.background,
            title = {
                Text(
                    text = "Clear recents?",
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
                    text = "Imported copies will be deleted.",
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = palette.secondary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearRecents()
                    }
                ) {
                    Text("Clear", color = palette.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel", color = palette.secondary)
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
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Medium,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    color = palette.onBackground
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatBytes(entry.sizeBytes)} · ${formatOpenedDate(entry.lastOpened)}",
                modifier = Modifier.padding(top = 3.dp),
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = palette.secondary
                )
            )
        }
        IconButton(onClick = onRemove) {
            AppIcon(
                AppIconKind.CLOSE,
                tint = palette.secondary,
                size = 16.dp,
                contentDescription = "Remove from recent"
            )
        }
    }
}


private fun formatOpenedDate(millis: Long): String =
    if (millis <= 0L) "Recently" else relativeDayLabel(millis, includeYear = false)
