package com.fynks.tools.ui

import androidx.compose.ui.res.stringResource

import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

/**
 * App shell: one scaffold, the Tools bottom bar, one snackbar host, and the
 * three tabs. Md's rule still holds, no navigation library, one activity,
 * state in ViewModels, extended from two screens to three tabs.
 *
 * The bottom bar hides while a document is open: reading is full-screen,
 * and back returns to the library (Md behaviour).
 */
@Composable
fun ToolsApp(
    readerViewModel: ReaderViewModel,
    linksViewModel: LinksViewModel,
    keyboardViewModel: KeyboardViewModel,
    toolsViewModel: ToolsViewModel
) {
    val readerUi by readerViewModel.ui.collectAsStateWithLifecycle()
    val linksUi by linksViewModel.uiState.collectAsStateWithLifecycle()
    val keyboardUi by keyboardViewModel.uiState.collectAsStateWithLifecycle()
    val tab by toolsViewModel.tab.collectAsStateWithLifecycle()

    ToolsTheme(readerUi.settings.themeMode) {
        val palette = LocalToolsPalette.current
        var showSettings by remember { mutableStateOf(false) }
        val openSettings: () -> Unit = remember { { showSettings = true } }
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val saveableStateHolder = rememberSaveableStateHolder()
        val showMessage: (String) -> Unit = remember(scope, snackbarHostState) {
            { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
        }

        LaunchedEffect(readerUi.error) {
            val message = readerUi.error
            if (message != null) {
                snackbarHostState.showSnackbar(message)
                readerViewModel.clearError()
            }
        }

        LaunchedEffect(linksViewModel) {
            linksViewModel.messages.collect { message ->
                val result = snackbarHostState.showSnackbar(
                    message = message.text,
                    actionLabel = message.actionLabel,
                    duration = if (message.actionLabel == null) {
                        SnackbarDuration.Short
                    } else {
                        SnackbarDuration.Long
                    }
                )
                if (result == SnackbarResult.ActionPerformed) message.action?.invoke()
            }
        }

        val reading = tab == ToolsTab.READ && readerUi.showDocument && readerUi.document != null

        Scaffold(
            containerColor = palette.background,
            // Each tab bar handles its own status/navigation bar insets.
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                AnimatedVisibility(
                    visible = !reading,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(ToolsMotion.fast()),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(ToolsMotion.fast())
                ) {
                    ToolsBottomBar(selected = tab, onSelect = toolsViewModel::openTab)
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(palette.background)
            ) {
                Crossfade(
                    targetState = tab,
                    animationSpec = ToolsMotion.fast(),
                    label = "tab"
                ) { currentTab ->
                    saveableStateHolder.SaveableStateProvider(currentTab.name) {
                        when (currentTab) {
                            ToolsTab.READ -> ReaderTab(
                                viewModel = readerViewModel,
                                ui = readerUi,
                                onSettings = openSettings,
                                showMessage = showMessage
                            )
                            ToolsTab.LINKS -> LinksTab(
                                viewModel = linksViewModel,
                                state = linksUi,
                                onSettings = openSettings,
                                showMessage = showMessage
                            )
                            ToolsTab.KEYBOARD -> KeyboardTab(
                                viewModel = keyboardViewModel,
                                state = keyboardUi,
                                onSettings = openSettings,
                                showMessage = showMessage
                            )
                        }
                    }
                }
            }
        }

        // One settings sheet for every tab. ModalBottomSheet handles its own
        // back press, so the sheet animates away instead of popping abruptly.
        if (showSettings) {
            SettingsSheet(
                settings = readerUi.settings,
                onThemeMode = readerViewModel::setThemeMode,
                onFontSize = readerViewModel::setFontSize,
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
private fun ToolsBottomBar(
    selected: ToolsTab,
    onSelect: (ToolsTab) -> Unit
) {
    val palette = LocalToolsPalette.current
    Column {
        HorizontalDivider(color = palette.outline, thickness = 0.75.dp)
        Surface(color = palette.background) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToolsTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) palette.onBackground else palette.secondary,
                        animationSpec = ToolsMotion.fast(),
                        label = "tabTint"
                    )
                    val pill by animateColorAsState(
                        targetValue = if (isSelected) palette.surfaceVariant else androidx.compose.ui.graphics.Color.Transparent,
                        animationSpec = ToolsMotion.fast(),
                        label = "tabPill"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                            .clip(ToolsDimens.pillShape)
                            .background(pill)
                            .selectable(selected = isSelected, role = Role.Tab) { onSelect(tab) }
                            .semantics {
                                this.selected = isSelected
                            }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppIcon(tab.icon, tint = tint, size = 22.dp)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium, color = tint)
                        )
                    }
                }
            }
        }

    }
}
