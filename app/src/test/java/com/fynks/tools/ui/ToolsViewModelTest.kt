package com.fynks.tools.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolsViewModelTest {

    @Test
    fun `tab names map to their tabs`() {
        val viewModel = ToolsViewModel()
        viewModel.openTabByName("links")
        assertEquals(ToolsTab.LINKS, viewModel.tab.value)
        viewModel.openTabByName("READ")
        assertEquals(ToolsTab.READ, viewModel.tab.value)
        viewModel.openTabByName("misc")
        assertEquals(ToolsTab.MISC, viewModel.tab.value)
    }

    @Test
    fun `the legacy keyboard name still lands on misc`() {
        val viewModel = ToolsViewModel()
        viewModel.openTabByName("keyboard")
        assertEquals(ToolsTab.MISC, viewModel.tab.value)
        viewModel.openTabByName("KEYBOARD")
        assertEquals(ToolsTab.MISC, viewModel.tab.value)
    }

    @Test
    fun `unknown and null names land on links`() {
        val viewModel = ToolsViewModel()
        viewModel.openTabByName("nope")
        assertEquals(ToolsTab.LINKS, viewModel.tab.value)
        viewModel.openTabByName(null)
        assertEquals(ToolsTab.LINKS, viewModel.tab.value)
    }
}
