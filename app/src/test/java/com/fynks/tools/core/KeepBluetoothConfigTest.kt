package com.fynks.tools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepBluetoothConfigTest {

    @Test
    fun `keeping bluetooth removes it from the radios list`() {
        assertTrue(KeepBluetoothConfig.isKept("cell,wifi,nfc"))
        assertFalse(KeepBluetoothConfig.isKept("cell,bluetooth,wifi,nfc"))
        assertFalse(KeepBluetoothConfig.isKept(null))
        assertEquals("cell,wifi,nfc", KeepBluetoothConfig.withoutBluetooth(null))
        assertEquals(
            "cell,wifi",
            KeepBluetoothConfig.withoutBluetooth(" CELL , Bluetooth , wifi; rm -rf /")
        )
    }

    @Test
    fun `restoring bluetooth puts it back after cell`() {
        assertEquals("cell,bluetooth,wifi,nfc", KeepBluetoothConfig.withBluetooth("cell,wifi,nfc"))
        assertEquals("bluetooth,wifi", KeepBluetoothConfig.withBluetooth("wifi"))
        assertNull(KeepBluetoothConfig.withBluetooth("cell,bluetooth,wifi"))
        assertNull(KeepBluetoothConfig.withBluetooth(null))
    }
}
