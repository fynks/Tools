package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImeIdsTest {

    private val otherKeyboard = "com.example.keyboard/.Service"

    @Test
    fun `flip swaps the two configured keyboards`() {
        assertEquals(ImeIds.GBOARD_ID, ImeIds.flip(ImeIds.SWIFTKEY_ID))
        assertEquals(ImeIds.SWIFTKEY_ID, ImeIds.flip(ImeIds.GBOARD_ID))
    }

    @Test
    fun `flip is unavailable for any other keyboard`() {
        assertNull(ImeIds.flip(otherKeyboard))
        assertNull(ImeIds.flip(null))
        assertNull(ImeIds.flip(""))
    }

    @Test
    fun `labels round-trip through flip`() {
        assertEquals("SwiftKey", ImeIds.labelFor(ImeIds.SWIFTKEY_ID))
        assertEquals("Gboard", ImeIds.labelFor(ImeIds.GBOARD_ID))
        assertEquals("Gboard", ImeIds.otherLabel(ImeIds.SWIFTKEY_ID))
        assertEquals("SwiftKey", ImeIds.otherLabel(ImeIds.GBOARD_ID))
        assertNull(ImeIds.otherLabel(otherKeyboard))
    }

    @Test
    fun `only the two targets count as flip targets`() {
        assertTrue(ImeIds.isFlipTarget(ImeIds.SWIFTKEY_ID))
        assertTrue(ImeIds.isFlipTarget(ImeIds.GBOARD_ID))
        assertTrue(!ImeIds.isFlipTarget(otherKeyboard))
    }
}
