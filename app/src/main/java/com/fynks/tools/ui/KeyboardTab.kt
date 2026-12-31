package com.fynks.tools.ui

import androidx.compose.ui.res.stringResource
import com.fynks.tools.R

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.fynks.tools.keyboard.PickerActivity
import com.fynks.tools.keyboard.PickerTileService
import kotlinx.coroutines.flow.collectLatest

/**
 * The Keyboard tab: HyperOS-Keyboard-Picker, inside Tools.
 *
 * Opening the chooser needs nothing (Android's own picker dialog); flipping
 * between SwiftKey and Gboard in one tap needs root and is opt-in, grant
 * Tools su access in KernelSU/Magisk and the flip uses it, nothing else.
 * Without root the same buttons fall back to the chooser.
 */
@Composable
fun KeyboardTab(
    viewModel: KeyboardViewModel,
    state: KeyboardUiState,
    onSettings: () -> Unit,
    showMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalToolsPalette.current
    val context = LocalContext.current
    val pickerFailedText = stringResource(R.string.keyboard_picker_failed)

    fun openChooser() {
        try {
            context.startActivity(Intent(context, PickerActivity::class.java))
        } catch (_: Exception) {
            showMessage(pickerFailedText)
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
        BrandTopBar(onSettings = onSettings)

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = ToolsDimens.contentMaxWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = ToolsDimens.screenPadding, end = ToolsDimens.screenPadding, top = ToolsDimens.screenTop, bottom = ToolsDimens.screenBottom)
        ) {
            item {
                ScreenHeadline(stringResource(R.string.keyboard_headline))
            }
            item {
                ScreenSubhead(
                    text = stringResource(R.string.keyboard_subhead),
                    modifier = Modifier.padding(top = 10.dp, bottom = 22.dp)
                )
            }

            item {
                SectionLabel("CURRENT KEYBOARD")
                Spacer(Modifier.height(10.dp))
                PaperCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = state.currentLabel?.takeIf { it.isNotBlank() } ?: stringResource(R.string.keyboard_unknown),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground)
                        )
                        val id = state.currentId
                        if (!id.isNullOrBlank()) {
                            Text(
                                text = id.substringBefore('/'),
                                modifier = Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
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
                    modifier = Modifier.fillMaxWidth().heightIn(min = ToolsDimens.primaryButtonHeight),
                    shape = ToolsDimens.buttonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.onBackground,
                        contentColor = palette.background
                    )
                ) {
                    AppIcon(AppIconKind.KEYBOARD, tint = palette.background, size = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.keyboard_open_chooser),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }

            item {
                Spacer(Modifier.height(26.dp))
                SectionLabel("QUICK FLIP · OPTIONAL ROOT")
                Spacer(Modifier.height(10.dp))
                PaperCard {
                Column(Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.keyboard_flip_help),
                    modifier = Modifier.padding(bottom = 14.dp),
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
                )
                val target = state.flipTargetLabel
                OutlinedButton(
                    onClick = { viewModel.flip(onFallback = { openChooser() }) },
                    enabled = !state.flipInProgress,
                    modifier = Modifier.fillMaxWidth().heightIn(min = ToolsDimens.secondaryButtonHeight),
                    shape = ToolsDimens.buttonShape,
                    border = BorderStroke(1.dp, palette.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.onBackground,
                        disabledContentColor = palette.secondary
                    )
                ) {
                    Text(
                        text = when {
                            state.flipInProgress -> stringResource(R.string.keyboard_switching)
                            target != null -> stringResource(R.string.keyboard_flip_to, target)
                            else -> stringResource(R.string.keyboard_flip)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Text(
                    text = stringResource(R.string.keyboard_root_note),
                    modifier = Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = palette.secondary)
                )
                }
                }
            }

            item {
                Spacer(Modifier.height(26.dp))
                SectionLabel("QUICK SETTINGS TILE")
                Spacer(Modifier.height(10.dp))
                PaperCard {
                Column(Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.keyboard_tile_help),
                    modifier = Modifier.padding(bottom = 14.dp),
                    style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
                )
                if (Build.VERSION.SDK_INT >= 33) {
                    OutlinedButton(
                        onClick = { requestAddTile(context, showMessage) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = ToolsDimens.secondaryButtonHeight),
                        shape = ToolsDimens.buttonShape,
                        border = BorderStroke(1.dp, palette.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = palette.onBackground
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.keyboard_add_tile),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
                }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.keyboard_enable_two),
                    modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
                    style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary),
                    textAlign = TextAlign.Center
                )
            }
        }
        }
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
            style = MaterialTheme.typography.labelMedium.copy(color = palette.onBackground)
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (available) stringResource(R.string.keyboard_enabled) else stringResource(R.string.keyboard_not_enabled),
            style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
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
                        context.getString(R.string.tile_added)
                    android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                        context.getString(R.string.tile_already_added)
                    2 -> context.getString(R.string.tile_unsupported)
                    else -> context.getString(R.string.tile_add_failed)
                }
                showMessage(message)
            }
        )
    } catch (_: Exception) {
        showMessage(context.getString(R.string.tile_add_failed))
    }
}
