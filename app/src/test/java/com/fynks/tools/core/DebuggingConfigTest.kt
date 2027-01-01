package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebuggingConfigTest {

    @Test
    fun `put commands write 1 and 0 to the global table`() {
        assertEquals(
            "settings put global adb_enabled 1",
            DebuggingConfig.putCommand(DebuggingConfig.KEY_USB_DEBUGGING, enabled = true)
        )
        assertEquals(
            "settings put global adb_wifi_enabled 0",
            DebuggingConfig.putCommand(DebuggingConfig.KEY_WIRELESS_DEBUGGING, enabled = false)
        )
    }

    @Test
    fun `security property commands try setprop then resetprop`() {
        assertEquals(
            listOf(
                "setprop persist.security.adbinput 1",
                "resetprop persist.security.adbinput 1"
            ),
            DebuggingConfig.securityPropertyCommands(enabled = true)
        )
        assertEquals(
            listOf(
                "setprop persist.security.adbinput 0",
                "resetprop persist.security.adbinput 0"
            ),
            DebuggingConfig.securityPropertyCommands(enabled = false)
        )
    }

    @Test
    fun `security toggle also mirrors into the global setting`() {
        assertEquals(
            "settings put global usb_debugging_security_setting 1",
            DebuggingConfig.securitySettingCommand(enabled = true)
        )
    }

    @Test
    fun `parseEnabled accepts only exactly 1`() {
        assertTrue(DebuggingConfig.parseEnabled(1))
        assertFalse(DebuggingConfig.parseEnabled(0))
        assertFalse(DebuggingConfig.parseEnabled(null as Int?))
        assertFalse(DebuggingConfig.parseEnabled(null as String?))
        assertTrue(DebuggingConfig.parseEnabled("1"))
        assertTrue(DebuggingConfig.parseEnabled(" 1 "))
        assertFalse(DebuggingConfig.parseEnabled(""))
        assertFalse(DebuggingConfig.parseEnabled("true"))
    }

    @Test
    fun `hyperos detection is case-insensitive across build fields`() {
        assertTrue(DebuggingConfig.isHyperOs("Xiaomi", null, null))
        assertTrue(DebuggingConfig.isHyperOs(null, "Redmi", null))
        assertTrue(DebuggingConfig.isHyperOs(null, null, "POCO/fuxi"))
        assertTrue(DebuggingConfig.isHyperOs("samsung", null, "xiaomi/miui"))
        assertTrue(DebuggingConfig.isHyperOs(null, null, "HyperOS/1.0"))
    }

    @Test
    fun `other manufacturers are not hyperos`() {
        assertFalse(DebuggingConfig.isHyperOs("samsung", "samsung", "a54"))
        assertFalse(DebuggingConfig.isHyperOs("Google", "google", "husky"))
        assertFalse(DebuggingConfig.isHyperOs(null, null, null))
        assertFalse(DebuggingConfig.isHyperOs("", "", ""))
    }
}
