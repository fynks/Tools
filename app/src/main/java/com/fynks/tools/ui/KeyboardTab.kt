package com.fynks.tools.ui

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.fynks.tools.core.AppSettings
import com.fynks.tools.core.ThemeMode
import com.fynks.tools.keyboard.PickerActivity
import com.fynks.tools.keyboard.PickerTileService
import kotlinx.coroutines.flow.collectLatest

/**
 * The Keyboard tab: HyperOS-Keyboard-Picker, inside Tools.
 *
 * Opening the chooser needs nothing (Android's own picker dialog); flipping
 * between SwiftKey and Gboard in one tap needs root and is opt-in — grant
 * Tools su access in KernelSU/Magisk and the flip uses it, nothing else.
 * Without root the same buttons fall back to the chooser.
 */
@Composable
fun KeyboardTab(
    viewModel: KeyboardViewModel,
    state: KeyboardUiState,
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

    fun openChooser() {
        try {
            context.startActivity(Intent(context, PickerActivity::class.java))
        } catch (_: Exception) {
            showMessage("Couldn't open the keyboard picker")
        }
    }

    // Keyboard state changes in Settings while this screen is away: re-read
    // on every resume so the current keyboard is never stale.
    val activity = context as? androidx.activity.ComponentActivity
    DisposableEffect(activity, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { showMessage(it) }
    }

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        BrandTopBar(onSettings = { showSettings = true })

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 30.dp)
        ) {
            item {
                Text(
                    text = "Your keyboard, one tap away.",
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
                    text = "Open Android's keyboard chooser from here, or flip between SwiftKey and Gboard with the Quick Settings tile.",
                    modifier = Modifier.padding(top = 10.dp, bottom = 22.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = palette.secondary
                    )
                )
            }

            item {
                SectionLabel("CURRENT KEYBOARD")
                Spacer(Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.outline),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = state.currentLabel?.takeIf { it.isNotBlank() } ?: "Unknown",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Medium,
                                fontSize = 19.sp,
                                lineHeight = 24.sp,
                                color = palette.onBackground
                            )
                        )
                        val id = state.currentId
                        if (!id.isNullOrBlank()) {
                            Text(
                                text = id.substringBefore('/'),
                                modifier = Modifier.padding(top = 4.dp),
                                style = TextStyle(
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = 13.sp,
                                    color = palette.secondary
                                )
                            )
                        }
                        HorizontalDivider(
                            color = palette.outline,
                            thickness = 0.75.dp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                        KeyboardAvailabilityRow("SwiftKey", state.swiftKeyEnabled, palette)
                        Spacer(Modifier.height(8.dp))
                        KeyboardAvailabilityRow("Gboard", state.gboardEnabled, palette)
                    }
                }
            }

            item {
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = { openChooser() },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.onBackground,
                        contentColor = palette.background
                    )
                ) {
                    AppIcon(AppIconKind.KEYBOARD, tint = palette.background, size = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Open keyboard chooser",
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    )
                }
            }

            item {
                Spacer(Modifier.height(26.dp))
                SectionLabel("QUICK FLIP · OPTIONAL ROOT")
                Text(
                    text = "Flip straight between SwiftKey and Gboard — no chooser — when Tools has root (KernelSU/Magisk). Without root this still opens the chooser.",
                    modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = palette.secondary
                    )
                )
                val target = state.flipTargetLabel
                OutlinedButton(
                    onClick = { viewModel.flip(onFallback = { openChooser() }) },
                    enabled = !state.flipInProgress,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.onBackground.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.onBackground,
                        disabledContentColor = palette.secondary
                    )
                ) {
                    Text(
                        text = when {
                            state.flipInProgress -> "Switching…"
                            target != null -> "Flip to $target"
                            else -> "Flip keyboard"
                        },
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    )
                }
                Text(
                    text = "Root is used only for the flip. The chooser path never touches it.",
                    modifier = Modifier.padding(top = 10.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        fontSize = 13.sp,
                        color = palette.secondary
                    )
                )
            }

            item {
                Spacer(Modifier.height(26.dp))
                SectionLabel("QUICK SETTINGS TILE")
                Text(
                    text = "Add the Keyboard tile: pull the shade down, tap edit, and drag it in. Tap flips (with root) or opens the chooser; long-press opens the chooser.",
                    modifier = Modifier.padding(top = 10.dp, bottom = 16.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = palette.secondary
                    )
                )
                if (Build.VERSION.SDK_INT >= 33) {
                    OutlinedButton(
                        onClick = { requestAddTile(context, showMessage) },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = palette.onBackground
                        )
                    ) {
                        Text(
                            text = "Add tile",
                            style = TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Nothing appears in the chooser? Enable at least two keyboards in Settings first.",
                    modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 12.sp,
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
}

@Composable
private fun KeyboardAvailabilityRow(label: String, available: Boolean, palette: ToolsPalette) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(
            kind = AppIconKind.CHECK,
            tint = if (available) palette.onBackground else palette.secondary.copy(alpha = 0.35f),
            size = 16.dp
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 14.sp,
                color = palette.onBackground
            )
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (available) "Enabled" else "Not enabled",
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                color = palette.secondary
            )
        )
    }
}

private fun requestAddTile(context: android.content.Context, showMessage: (String) -> Unit) {
    if (Build.VERSION.SDK_INT < 33) return
    try {
        val statusBar = context.getSystemService(android.app.StatusBarManager::class.java) ?: return
        statusBar.requestAddTileService(
            ComponentName(context, PickerTileService::class.java),
            context.getString(com.fynks.tools.R.string.tile_label),
            android.graphics.drawable.Icon.createWithResource(context, com.fynks.tools.R.drawable.ic_tile_keyboard),
            context.mainExecutor,
            java.util.function.Consumer { result ->
                // TILE_ADD_REQUEST_RESULT_* codes: 0 added, 1 already added,
                // 2 unsupported (StatusBarManager, API 33).
                val message = when (result) {
                    android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        "Keyboard tile added — find it in Quick Settings"
                    android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        "Keyboard tile is already in Quick Settings"
                    2 -> "Tiles aren't supported on this device"
                    else -> "Couldn't add the tile — add it from the shade's edit mode"
                }
                showMessage(message)
            }
        )
    } catch (_: Exception) {
        showMessage("Couldn't request the tile — add it from the shade's edit mode")
    }
}
