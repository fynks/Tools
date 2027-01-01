package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateDnsConfigTest {

    @Test
    fun `only off or unset count as off`() {
        assertFalse(PrivateDnsConfig.isOn(PrivateDnsConfig.MODE_OFF))
        assertFalse(PrivateDnsConfig.isOn(null))
        assertFalse(PrivateDnsConfig.isOn(""))
        assertTrue(PrivateDnsConfig.isOn(PrivateDnsConfig.MODE_OPPORTUNISTIC))
        assertTrue(PrivateDnsConfig.isOn(PrivateDnsConfig.MODE_HOSTNAME))
    }

    @Test
    fun `turning off writes only the off mode`() {
        assertEquals(
            listOf("settings put global private_dns_mode off"),
            PrivateDnsConfig.commandsToSet(
                enabled = false,
                specifier = "dns.google",
                lastEnabledMode = PrivateDnsConfig.MODE_HOSTNAME
            )
        )
    }

    @Test
    fun `turning on restores the remembered hostname mode`() {
        assertEquals(
            PrivateDnsConfig.MODE_HOSTNAME,
            PrivateDnsConfig.enabledMode(
                specifier = "dns.google",
                lastEnabledMode = PrivateDnsConfig.MODE_HOSTNAME
            )
        )
    }

    @Test
    fun `turning on restores the remembered opportunistic mode`() {
        // A leftover specifier must not promote automatic mode to strict.
        assertEquals(
            PrivateDnsConfig.MODE_OPPORTUNISTIC,
            PrivateDnsConfig.enabledMode(
                specifier = "dns.google",
                lastEnabledMode = PrivateDnsConfig.MODE_OPPORTUNISTIC
            )
        )
    }

    @Test
    fun `without a remembered mode a stored specifier means hostname`() {
        assertEquals(
            PrivateDnsConfig.MODE_HOSTNAME,
            PrivateDnsConfig.enabledMode(specifier = "dns.google", lastEnabledMode = null)
        )
    }

    @Test
    fun `without specifier or memory automatic mode is the default`() {
        assertEquals(
            PrivateDnsConfig.MODE_OPPORTUNISTIC,
            PrivateDnsConfig.enabledMode(specifier = null, lastEnabledMode = null)
        )
        assertEquals(
            PrivateDnsConfig.MODE_OPPORTUNISTIC,
            PrivateDnsConfig.enabledMode(specifier = "", lastEnabledMode = "bogus")
        )
    }

    @Test
    fun `hostname mode without a specifier falls back to automatic`() {
        // Strict mode with no provider would leave the device with no DNS.
        assertEquals(
            PrivateDnsConfig.MODE_OPPORTUNISTIC,
            PrivateDnsConfig.enabledMode(
                specifier = null,
                lastEnabledMode = PrivateDnsConfig.MODE_HOSTNAME
            )
        )
    }

    @Test
    fun `turning on writes the restored mode`() {
        assertEquals(
            listOf("settings put global private_dns_mode hostname"),
            PrivateDnsConfig.commandsToSet(
                enabled = true,
                specifier = "dns.google",
                lastEnabledMode = null
            )
        )
    }

    @Test
    fun `state reports on for any non-off mode`() {
        assertTrue(PrivateDnsState(PrivateDnsConfig.MODE_HOSTNAME, "dns.google").isOn)
        assertFalse(PrivateDnsState(PrivateDnsConfig.MODE_OFF, "dns.google").isOn)
        assertFalse(PrivateDnsState(null, null).isOn)
    }
}
