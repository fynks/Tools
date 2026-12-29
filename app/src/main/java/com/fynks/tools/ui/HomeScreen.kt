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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fynks.tools.core.RecentEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    recents: List<RecentEntry>,
    onOpenFile: () -> Unit,
    onOpenWelcome: () -> Unit,
    onOpenRecent: (RecentEntry) -> Unit,
    onRemoveRecent: (RecentEntry) -> Unit,
    onClearRecents: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 30.dp, bottom = 30.dp)
    ) {
        item {
            Text(
                text = "Read Markdown files.",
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
                text = "Open a .md file, or share one to Tools from another app.",
                modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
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
                    text = "Open a Markdown file",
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
                        text = "Read the welcome guide",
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
                    TextButton(onClick = onClearRecents) {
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
            items(recents, key = { it.path }) { entry ->
                RecentRow(
                    entry = entry,
                    onOpen = { onOpenRecent(entry) },
                    onRemove = { onRemoveRecent(entry) }
                )
                HorizontalDivider(color = palette.outline, thickness = 0.75.dp)
            }
        } else {
            item {
                Text(
                    text = "No recent files yet. Files you open will appear here.",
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

        item {
            Text(
                text = "Files stay on your device · No account needed",
                modifier = Modifier.fillMaxWidth().padding(top = 34.dp),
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
                text = "${formatSize(entry.sizeBytes)} · ${formatOpenedDate(entry.lastOpened)}",
                modifier = Modifier.padding(top = 3.dp),
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = palette.secondary
                )
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
            AppIcon(
                AppIconKind.CLOSE,
                tint = palette.secondary,
                size = 16.dp,
                contentDescription = "Remove from recent"
            )
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

private fun formatOpenedDate(millis: Long): String {
    if (millis <= 0L) return "Recently"
    val opened = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    if (sameDay(opened, today)) return "Today"
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    if (sameDay(opened, yesterday)) return "Yesterday"
    return SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(millis))
}
