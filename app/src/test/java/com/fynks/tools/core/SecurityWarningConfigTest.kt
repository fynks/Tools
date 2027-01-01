package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityWarningConfigTest {

    private fun xml(install: Boolean?, intercept: Boolean?): String {
        val entries = listOfNotNull(
            install?.let { """<boolean name="security_adb_install_enable" value="$it" />""" },
            intercept?.let { """<boolean name="permcenter_install_intercept_enabled" value="$it" />""" }
        )
        return "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" +
            entries.joinToString("\n") + "\n</map>\n"
    }

    @Test
    fun `seeded state reports SEEDED only when all three layers agree`() {
        val xml = xml(install = true, intercept = false)
        val state = SecurityWarningState(
            installEnabled = SecurityWarningConfig.parseBooleanPref(
                xml, SecurityWarningConfig.KEY_INSTALL_ENABLE
            ),
            interceptEnabled = SecurityWarningConfig.parseBooleanPref(
                xml, SecurityWarningConfig.KEY_INSTALL_INTERCEPT
            ),
            adbInstallProp = true
        )
        assertEquals(SecurityWarningStatus.SEEDED, state.status)
    }

    @Test
    fun `stock state reports NOT_SEEDED`() {
        val state = SecurityWarningState(
            installEnabled = false, interceptEnabled = true, adbInstallProp = false
        )
        assertEquals(SecurityWarningStatus.NOT_SEEDED, state.status)
    }

    @Test
    fun `absent keys read as the stock defaults`() {
        val state = SecurityWarningState(
            installEnabled = null, interceptEnabled = null, adbInstallProp = null
        )
        // Everything absent is indistinguishable from unreadable.
        assertEquals(SecurityWarningStatus.UNKNOWN, state.status)
    }

    @Test
    fun `install on but intercept still on is PARTIAL`() {
        val state = SecurityWarningState(
            installEnabled = true, interceptEnabled = true, adbInstallProp = true
        )
        assertEquals(SecurityWarningStatus.PARTIAL, state.status)
    }

    @Test
    fun `withPrefs flips both values in place`() {
        val updated = SecurityWarningConfig.withPrefs(
            xml(install = false, intercept = true),
            installEnable = true,
            interceptEnabled = false
        )!!
        assertTrue(updated.contains("name=\"security_adb_install_enable\" value=\"true\""))
        assertTrue(updated.contains("name=\"permcenter_install_intercept_enabled\" value=\"false\""))
    }

    @Test
    fun `withPrefs inserts missing keys before close map`() {
        val updated = SecurityWarningConfig.withPrefs(
            xml(install = null, intercept = null),
            installEnable = true,
            interceptEnabled = false
        )!!
        assertTrue(updated.contains("name=\"security_adb_install_enable\" value=\"true\""))
        assertTrue(updated.contains("name=\"permcenter_install_intercept_enabled\" value=\"false\""))
        assertEquals(
            true,
            SecurityWarningConfig.parseBooleanPref(updated, SecurityWarningConfig.KEY_INSTALL_ENABLE)
        )
    }

    @Test
    fun `withPrefs refuses xml without a map`() {
        assertNull(
            SecurityWarningConfig.withPrefs("<other/>", installEnable = true, interceptEnabled = false)
        )
    }

    @Test
    fun `commands point at the securitycenter prefs and prop`() {
        assertTrue(SecurityWarningConfig.catCommand()
            .contains("com.miui.securitycenter/shared_prefs/remote_provider_preferences.xml"))
        assertEquals(
            "getprop persist.security.adbinstall",
            SecurityWarningConfig.getPropCommand()
        )
        assertTrue(SecurityWarningConfig.writeCommand("QUJD")
            .contains("base64 -d > /data/data/com.miui.securitycenter"))
        assertTrue(SecurityWarningConfig.installPropWriteCommands(true).first()
            .startsWith("setprop persist.security.adbinstall 1"))
    }
}
