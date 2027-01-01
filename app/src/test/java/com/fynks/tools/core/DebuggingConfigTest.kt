package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebuggingConfigTest {

    @Test
    fun `commands target the right settings and properties`() {
        assertEquals(
            "settings put global adb_enabled 1",
            DebuggingConfig.putCommand(DebuggingConfig.KEY_USB_DEBUGGING, enabled = true)
        )
        assertEquals(
            listOf("setprop persist.security.adbinput 1", "resetprop persist.security.adbinput 1"),
            DebuggingConfig.securityPropertyCommands(enabled = true)
        )
        assertEquals(
            "settings put global usb_debugging_security_setting 0",
            DebuggingConfig.securitySettingCommand(enabled = false)
        )
    }

    @Test
    fun `parseEnabled and HyperOS detection`() {
        assertTrue(DebuggingConfig.parseEnabled(" 1 "))
        assertFalse(DebuggingConfig.parseEnabled("true"))
        assertFalse(DebuggingConfig.parseEnabled(null as String?))
        assertTrue(DebuggingConfig.isHyperOs("Xiaomi", null, null))
        assertTrue(DebuggingConfig.isHyperOs(null, null, "POCO/fuxi"))
        assertFalse(DebuggingConfig.isHyperOs("Google", "google", "husky"))
    }
}
