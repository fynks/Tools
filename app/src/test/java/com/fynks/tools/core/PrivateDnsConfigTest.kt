package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateDnsConfigTest {

    @Test
    fun `set commands never lose the provider hostname`() {
        assertEquals(
            listOf("settings put global private_dns_mode off"),
            PrivateDnsConfig.commandsToSet(
                enabled = false,
                specifier = "dns.google",
                lastEnabledMode = PrivateDnsConfig.MODE_HOSTNAME
            )
        )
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
    fun `enabled mode falls back safely`() {
        assertEquals(
            PrivateDnsConfig.MODE_OPPORTUNISTIC,
            PrivateDnsConfig.enabledMode("bogus", null)
        )
        assertEquals(
            PrivateDnsConfig.MODE_OPPORTUNISTIC,
            PrivateDnsConfig.enabledMode(null, PrivateDnsConfig.MODE_HOSTNAME)
        )
        assertEquals(
            PrivateDnsConfig.MODE_HOSTNAME,
            PrivateDnsConfig.enabledMode("dns.google", PrivateDnsConfig.MODE_HOSTNAME)
        )
        assertTrue(PrivateDnsState(PrivateDnsConfig.MODE_HOSTNAME, "dns.google").isOn)
        assertFalse(PrivateDnsState(null, null).isOn)
    }
}
