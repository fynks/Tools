package com.fynks.tools.ui

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The three top-level tools. The reader is a destination inside [READ]. */
enum class ToolsTab { READ, LINKS, KEYBOARD }

/**
 * Owns only the selected tab, so intent routing (MainActivity) and the
 * bottom bar (ToolsApp) agree on where the user is. Each tab's own
 * ViewModel owns its content state.
 */
class ToolsViewModel : ViewModel() {

    private val _tab = MutableStateFlow(ToolsTab.READ)
    val tab: StateFlow<ToolsTab> = _tab.asStateFlow()

    fun openTab(tab: ToolsTab) {
        _tab.value = tab
    }

    /** Deep-link value used by shortcuts and the screenshot workflow. */
    fun openTabByName(name: String?) {
        _tab.value = when (name?.lowercase()) {
            "links" -> ToolsTab.LINKS
            "keyboard" -> ToolsTab.KEYBOARD
            else -> ToolsTab.READ
        }
    }
}
