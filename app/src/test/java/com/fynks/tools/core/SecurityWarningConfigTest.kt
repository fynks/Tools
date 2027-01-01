package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityWarningConfigTest {

    @Test
    fun `status comes from both prefs`() {
        val seeded = SecurityWarningState(true, false, null)
        assertEquals(SecurityWarningStatus.SEEDED, seeded.status)
        assertEquals(
            SecurityWarningStatus.NOT_SEEDED,
            SecurityWarningState(false, true, false).status
        )
        assertEquals(
            SecurityWarningStatus.PARTIAL,
            SecurityWarningState(true, true, false).status
        )
        assertEquals(
            SecurityWarningStatus.UNKNOWN,
            SecurityWarningState(null, null, null).status
        )
    }

    @Test
    fun `withPrefs updates or inserts both keys`() {
        val seeded = SecurityWarningConfig.withPrefs(
            "<map><boolean name=\"security_adb_install_enable\" value=\"false\" /></map>",
            installEnable = true,
            interceptEnabled = false
        )!!
        assertEquals(true, SecurityWarningConfig.parseBooleanPref(seeded, "security_adb_install_enable"))
        assertEquals(false, SecurityWarningConfig.parseBooleanPref(seeded, "permcenter_install_intercept_enabled"))
        assertNull(SecurityWarningConfig.withPrefs("<other/>", true, false))
    }

    @Test
    fun `write uses a quoted heredoc and stops security center`() {
        val xml = "<map><boolean name=\"a\" value=\"true\" /></map>"
        val command = SecurityWarningConfig.writeCommand(xml)
        assertTrue(command.startsWith("cat > /data/data/com.miui.securitycenter/shared_prefs/"))
        assertTrue(command.contains("<<'TOOLS_EOF'\n$xml\nTOOLS_EOF"))
        assertEquals(
            "am force-stop com.miui.securitycenter",
            SecurityWarningConfig.forceStopCommand()
        )
    }
}
