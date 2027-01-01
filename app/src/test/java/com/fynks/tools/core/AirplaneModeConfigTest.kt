package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AirplaneModeConfigTest {

    @Test
    fun `bluetooth token is removed from the radios list`() {
        assertEquals(
            "cell,wifi,nfc",
            AirplaneModeConfig.withoutBluetooth("cell,bluetooth,wifi,nfc")
        )
    }

    @Test
    fun `spaces and case are normalised`() {
        assertEquals(
            "cell,wifi",
            AirplaneModeConfig.withoutBluetooth(" CELL , Bluetooth ,wifi")
        )
    }

    @Test
    fun `absent or blank list writes nothing`() {
        assertNull(AirplaneModeConfig.withoutBluetooth(null))
        assertNull(AirplaneModeConfig.withoutBluetooth("  "))
    }

    @Test
    fun `list without bluetooth is left alone`() {
        assertNull(AirplaneModeConfig.withoutBluetooth("cell,wifi"))
    }

    @Test
    fun `bluetooth alone leaves nothing to write`() {
        assertNull(AirplaneModeConfig.withoutBluetooth("bluetooth"))
    }

    @Test
    fun `junk tokens are dropped before writing`() {
        assertEquals(
            "cell,wifi",
            AirplaneModeConfig.withoutBluetooth("cell,bluetooth,wifi; rm -rf /,nfc!")
        )
    }

    @Test
    fun `commands address the right keys`() {
        assertTrue(AirplaneModeConfig.putRadiosCommand("cell,wifi")
            .startsWith("settings put global airplane_mode_radios "))
        assertEquals(
            "am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true",
            AirplaneModeConfig.broadcastCommand(true)
        )
        assertEquals(
            "am broadcast -a android.intent.action.AIRPLANE_MODE --ez state false",
            AirplaneModeConfig.broadcastCommand(false)
        )
    }
}
