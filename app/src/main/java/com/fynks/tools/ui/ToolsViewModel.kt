package com.fynks.tools.ui

import com.fynks.tools.R

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The three top-level tools, in bottom-bar order. Links is the default tab. */
enum class ToolsTab(@androidx.annotation.StringRes val labelRes: Int, val icon: AppIconKind) {
    LINKS(R.string.tab_links, AppIconKind.LINK),
    READ(R.string.tab_read, AppIconKind.DOCUMENT),
    KEYBOARD(R.string.tab_keyboard, AppIconKind.KEYBOARD)
}

/**
 * Owns only the selected tab, so intent routing (MainActivity) and the
 * bottom bar (ToolsApp) agree on where the user is. Each tab's own
 * ViewModel owns its content state.
 */
class ToolsViewModel : ViewModel() {

    private val _tab = MutableStateFlow(ToolsTab.LINKS)
    val tab: StateFlow<ToolsTab> = _tab.asStateFlow()

    fun openTab(tab: ToolsTab) {
        _tab.value = tab
    }

    /** Deep-link tab name (links|read|keyboard); unknown names land on Links. */
    fun openTabByName(name: String?) {
        _tab.value = ToolsTab.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: ToolsTab.LINKS
    }
}
