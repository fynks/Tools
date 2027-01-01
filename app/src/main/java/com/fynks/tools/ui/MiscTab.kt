package com.fynks.tools.ui

import androidx.compose.ui.res.stringResource
import com.fynks.tools.R

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.fynks.tools.core.DebuggingConfig
import com.fynks.tools.core.PrivateDnsConfig
import com.fynks.tools.core.SecurityWarningStatus
import com.fynks.tools.keyboard.PickerActivity
import com.fynks.tools.keyboard.PickerTileService
import com.fynks.tools.misc.PrivateDnsTileService
import kotlinx.coroutines.flow.collectLatest
import java.util.function.Consumer

/**
 * The Misc tab: the small system switches that used to be the Keyboard
 * tab's whole screen, now one card per tool in the same visual language
 * as Read and Links (headline, section labels, PaperCards, hairline
 * rules, ink buttons).
 *
 * Root decides what is offered: the keyboard chooser and adding tiles
 * work without it, while the flip, Private DNS and the debugging
 * switches are disabled until the ViewModel's root check passes. Every
 * tool keeps its own honest fallback where one exists — the chooser
 * button next to the disabled flip is exactly that.
 */
@Composable
fun MiscTab(
    viewModel: MiscViewModel,
    state: MiscUiState,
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

    // Settings change in the system while this screen is away: re-read
    // on every resume so no switch is ever stale.
    val activity = context as? ComponentActivity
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

    // First entry runs the one-time root check; later entries just
    // refresh. The check must not happen at app start (this ViewModel
    // is created with the other tabs), or a root prompt would ambush
    // people who never open Misc.
    LaunchedEffect(Unit) {
        viewModel.onShown()
    }

    Column(modifier = modifier.fillMaxSize().background(palette.background)) {
        BrandTopBar(onSettings = onSettings)

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = ToolsDimens.contentMaxWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = ToolsDimens.screenPadding, end = ToolsDimens.screenPadding, top = ToolsDimens.screenTop, bottom = ToolsDimens.screenBottom)
        ) {
            item {
                ScreenHeadline(stringResource(R.string.misc_headline))
            }
            item {
                ScreenSubhead(
                    text = stringResource(R.string.misc_subhead),
                    modifier = Modifier.padding(top = 10.dp, bottom = 22.dp)
                )
            }

            item {
                SectionLabel("ROOT")
                Spacer(Modifier.height(10.dp))
                PaperCard {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(
                            kind = AppIconKind.CHECK,
                            tint = if (state.rootAvailable) {
                                palette.onBackground
                            } else {
                                palette.secondary.copy(alpha = 0.35f)
                            },
                            size = 16.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = when (state.root) {
                                    RootAvailability.CHECKING -> stringResource(R.string.root_checking)
                                    RootAvailability.AVAILABLE -> stringResource(R.string.root_available)
                                    RootAvailability.UNAVAILABLE -> stringResource(R.string.root_unavailable)
                                },
                                style = MaterialTheme.typography.titleSmall.copy(color = palette.onBackground)
                            )
                            Text(
                                text = when (state.root) {
                                    RootAvailability.CHECKING -> stringResource(R.string.root_checking_note)
                                    RootAvailability.AVAILABLE -> stringResource(R.string.root_available_note)
                                    RootAvailability.UNAVAILABLE -> stringResource(R.string.root_unavailable_note)
                                },
                                modifier = Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
                            )
                        }
                        if (state.root != RootAvailability.CHECKING) {
                            TextButton(onClick = { viewModel.checkRoot(force = true) }) {
                                Text(
                                    text = stringResource(R.string.root_check_again),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(26.dp))
                SectionLabel("KEYBOARD")
                Spacer(Modifier.height(10.dp))
                PaperCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = state.currentKeyboardLabel?.takeIf { it.isNotBlank() } ?: stringResource(R.string.keyboard_unknown),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, color = palette.onBackground)
                        )
                        val id = state.currentKeyboardId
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

                        Button(
                            onClick = { openChooser() },
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = ToolsDimens.primaryButtonHeight),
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

                        val target = state.flipTargetLabel
                        OutlinedButton(
                            onClick = { viewModel.flip(onFallback = { openChooser() }) },
                            enabled = state.rootAvailable && !state.flipInProgress,
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = ToolsDimens.secondaryButtonHeight),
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
                        if (state.root == RootAvailability.UNAVAILABLE) {
                            Text(
                                text = stringResource(R.string.keyboard_flip_needs_root),
                                modifier = Modifier.padding(top = 10.dp),
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                            )
                        }

                        HorizontalDivider(
                            color = palette.outline,
                            thickness = 0.75.dp,
                            modifier = Modifier.padding(vertical = 14.dp)
                        )
                        Text(
                            text = stringResource(R.string.keyboard_tile_help),
                            modifier = Modifier.padding(bottom = 12.dp),
                            style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
                        )
                        if (Build.VERSION.SDK_INT >= 33) {
                            OutlinedButton(
                                onClick = {
                                    requestAddTile(
                                        context, PickerTileService::class.java,
                                        R.string.tile_label, R.drawable.ic_tile_keyboard, showMessage
                                    )
                                },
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
                Spacer(Modifier.height(26.dp))
                SectionLabel("PRIVATE DNS")
                Spacer(Modifier.height(10.dp))
                PaperCard {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.private_dns_title),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = if (state.rootAvailable) palette.onBackground else palette.secondary
                                    )
                                )
                                Text(
                                    text = when {
                                        state.privateDnsBusy -> stringResource(R.string.misc_applying)
                                        !state.privateDnsOn -> stringResource(R.string.misc_off)
                                        state.privateDnsMode == PrivateDnsConfig.MODE_HOSTNAME &&
                                            !state.privateDnsSpecifier.isNullOrBlank() ->
                                            stringResource(R.string.private_dns_mode_hostname, state.privateDnsSpecifier.orEmpty())
                                        else -> stringResource(R.string.private_dns_mode_opportunistic)
                                    },
                                    modifier = Modifier.padding(top = 2.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
                                )
                            }
                            val dnsTitle = stringResource(R.string.private_dns_title)
                            Switch(
                                checked = state.privateDnsOn,
                                onCheckedChange = { viewModel.setPrivateDns(it) },
                                enabled = state.rootAvailable && !state.privateDnsBusy,
                                colors = miscSwitchColors(),
                                modifier = Modifier.semantics { contentDescription = dnsTitle }
                            )
                        }
                        Text(
                            text = stringResource(R.string.private_dns_help),
                            modifier = Modifier.padding(top = 10.dp),
                            style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
                        )
                        if (state.root == RootAvailability.UNAVAILABLE) {
                            Text(
                                text = stringResource(R.string.private_dns_root_note),
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                            )
                        }

                        HorizontalDivider(
                            color = palette.outline,
                            thickness = 0.75.dp,
                            modifier = Modifier.padding(vertical = 14.dp)
                        )
                        Text(
                            text = stringResource(R.string.private_dns_tile_help),
                            modifier = Modifier.padding(bottom = 12.dp),
                            style = MaterialTheme.typography.labelMedium.copy(color = palette.secondary)
                        )
                        if (Build.VERSION.SDK_INT >= 33) {
                            OutlinedButton(
                                onClick = {
                                    requestAddTile(
                                        context, PrivateDnsTileService::class.java,
                                        R.string.tile_private_dns_label, R.drawable.ic_tile_private_dns, showMessage
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = ToolsDimens.secondaryButtonHeight),
                                shape = ToolsDimens.buttonShape,
                                border = BorderStroke(1.dp, palette.outline),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = palette.onBackground
                                )
                            ) {
                                Text(
                                    text = stringResource(R.string.private_dns_add_tile),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(26.dp))
                SectionLabel("DEBUGGING")
                Spacer(Modifier.height(10.dp))
                PaperCard {
                    Column(Modifier.padding(16.dp)) {
                        val debuggingEnabled = state.rootAvailable && state.debuggingBusyKey == null
                        DebuggingSwitchRow(
                            title = stringResource(R.string.usb_debugging),
                            detail = if (state.debuggingBusyKey == DebuggingConfig.KEY_USB_DEBUGGING) {
                                stringResource(R.string.misc_applying)
                            } else {
                                stringResource(R.string.usb_debugging_subtitle)
                            },
                            checked = state.usbDebugging,
                            enabled = debuggingEnabled,
                            onCheckedChange = { viewModel.setUsbDebugging(it) },
                            palette = palette
                        )
                        HorizontalDivider(
                            color = palette.outline,
                            thickness = 0.75.dp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                        DebuggingSwitchRow(
                            title = stringResource(R.string.wireless_debugging),
                            detail = when {
                                state.debuggingBusyKey == DebuggingConfig.KEY_WIRELESS_DEBUGGING ->
                                    stringResource(R.string.misc_applying)
                                !state.wirelessDebuggingSupported ->
                                    stringResource(R.string.wireless_debugging_requires_android11)
                                else -> stringResource(R.string.wireless_debugging_subtitle)
                            },
                            checked = state.wirelessDebugging,
                            enabled = debuggingEnabled && state.wirelessDebuggingSupported,
                            onCheckedChange = { viewModel.setWirelessDebugging(it) },
                            palette = palette
                        )
                        HorizontalDivider(
                            color = palette.outline,
                            thickness = 0.75.dp,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                        DebuggingSwitchRow(
                            title = stringResource(R.string.usb_debugging_security),
                            detail = when {
                                state.debuggingBusyKey ==
                                    DebuggingConfig.KEY_USB_DEBUGGING_SECURITY_SETTING ->
                                    stringResource(R.string.misc_applying)
                                !state.hyperOs -> stringResource(R.string.hyperos_only)
                                else -> stringResource(R.string.usb_debugging_security_subtitle)
                            },
                            checked = state.usbDebuggingSecurity,
                            enabled = debuggingEnabled && state.hyperOs,
                            onCheckedChange = { viewModel.setUsbDebuggingSecurity(it) },
                            palette = palette
                        )
                        if (state.root == RootAvailability.UNAVAILABLE) {
                            Text(
                                text = stringResource(R.string.debugging_root_note),
                                modifier = Modifier.padding(top = 12.dp),
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(26.dp))
                SectionLabel("AIRPLANE MODE")
                Spacer(Modifier.height(10.dp))
                PaperCard {
                    Column(Modifier.padding(16.dp)) {
                        DebuggingSwitchRow(
                            title = stringResource(R.string.misc_airplane_mode),
                            detail = if (state.airplaneBusy) {
                                stringResource(R.string.misc_applying)
                            } else {
                                stringResource(R.string.airplane_bluetooth_subtitle)
                            },
                            checked = state.airplaneMode,
                            enabled = state.rootAvailable && !state.airplaneBusy,
                            onCheckedChange = { viewModel.setAirplaneMode(it) },
                            palette = palette
                        )
                        if (state.root == RootAvailability.UNAVAILABLE) {
                            Text(
                                text = stringResource(R.string.airplane_root_note),
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                            )
                        }
                    }
                }
            }

            if (state.hyperOs) {
                item {
                    Spacer(Modifier.height(26.dp))
                    SectionLabel("HYPEROS WARNINGS")
                    Spacer(Modifier.height(10.dp))
                    PaperCard {
                        Column(Modifier.padding(16.dp)) {
                            val skipped = state.securityWarningStatus ==
                                SecurityWarningStatus.SEEDED
                            DebuggingSwitchRow(
                                title = stringResource(R.string.misc_hyperos_warnings),
                                detail = when {
                                    state.securityWarningBusy ->
                                        stringResource(R.string.misc_applying)
                                    skipped -> stringResource(
                                        R.string.hyperos_warnings_skipped_status
                                    )
                                    state.securityWarningStatus ==
                                        SecurityWarningStatus.PARTIAL ->
                                        stringResource(
                                            R.string.hyperos_warnings_partial_status
                                        )
                                    !state.rootAvailable ->
                                        stringResource(R.string.hyperos_warnings_needs_root)
                                    else -> stringResource(
                                        R.string.hyperos_warnings_active_status
                                    )
                                },
                                checked = skipped,
                                enabled = state.rootAvailable && !state.securityWarningBusy,
                                onCheckedChange = { viewModel.setSecurityWarningsSkipped(it) },
                                palette = palette
                            )
                            Text(
                                text = stringResource(R.string.hyperos_warnings_help),
                                modifier = Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
                            )
                            if (state.hyperCeilerDetected) {
                                Text(
                                    text = stringResource(R.string.hyperos_warnings_hyperceiler),
                                    modifier = Modifier.padding(top = 8.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                                )
                            }
                            if (state.uiSkipperDetected) {
                                Text(
                                    text = stringResource(
                                        R.string.hyperos_warnings_uiskipper
                                    ),
                                    modifier = Modifier.padding(top = 8.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                                )
                                if (state.uiSkipperFullAuto) {
                                    Text(
                                        text = stringResource(
                                            R.string.hyperos_warnings_uiskipper_auto
                                        ),
                                        modifier = Modifier.padding(top = 4.dp),
                                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                                    )
                                }
                            }
                            if (state.root == RootAvailability.UNAVAILABLE) {
                                Text(
                                    text = stringResource(R.string.debugging_root_note),
                                    modifier = Modifier.padding(top = 8.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, color = palette.secondary)
                                )
                            }
                        }
                    }
                }
            }

        }
        }
    }

}

/**
 * Switch colours from the palette rather than the Material defaults: the
 * default off thumb (outlineVariant) is near-black on the dark surface
 * and almost disappears in dark mode. Checked stays ink-on-paper, the
 * app's one accent pairing; off is secondary-on-surfaceVariant.
 */
@Composable
private fun miscSwitchColors(): SwitchColors {
    val palette = LocalToolsPalette.current
    return SwitchDefaults.colors(
        checkedThumbColor = palette.background,
        checkedTrackColor = palette.onBackground,
        checkedBorderColor = palette.onBackground,
        uncheckedThumbColor = palette.secondary,
        uncheckedTrackColor = palette.surfaceVariant,
        uncheckedBorderColor = palette.outline
    )
}

@Composable
private fun DebuggingSwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: ToolsPalette
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = if (enabled) palette.onBackground else palette.secondary
                )
            )
            Text(
                text = detail,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodySmall.copy(color = palette.secondary)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = miscSwitchColors(),
            modifier = Modifier.semantics { contentDescription = title }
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
            style = MaterialTheme.typography.labelMedium.copy(color = palette.onBackground)
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (available) stringResource(R.string.keyboard_enabled) else stringResource(R.string.keyboard_not_enabled),
            style = MaterialTheme.typography.labelSmall.copy(color = palette.secondary)
        )
    }
}

/**
 * Android 13+'s one-tap "add this tile" flow. [labelRes] and [iconRes]
 * are the tile's own, so every Misc tile asks the same way and lands on
 * the same result messages.
 */
private fun requestAddTile(
    context: Context,
    serviceClass: Class<*>,
    labelRes: Int,
    iconRes: Int,
    showMessage: (String) -> Unit
) {
    if (Build.VERSION.SDK_INT < 33) return
    try {
        val statusBar = context.getSystemService(StatusBarManager::class.java) ?: return
        statusBar.requestAddTileService(
            ComponentName(context, serviceClass),
            context.getString(labelRes),
            Icon.createWithResource(context, iconRes),
            context.mainExecutor,
            Consumer { result ->
                // TILE_ADD_REQUEST_RESULT_* codes: 0 added, 1 already added,
                // 2 unsupported (StatusBarManager, API 33).
                val message = when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                        context.getString(R.string.tile_added)
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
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
