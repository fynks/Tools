package com.fynks.tools.misc

import android.content.Context
import android.provider.Settings
import com.fynks.tools.core.KeepBluetoothConfig

/**
 * Keep BT: removes `bluetooth` from `airplane_mode_radios` so airplane
 * mode never touches Bluetooth, whoever turns airplane mode on. See
 * [KeepBluetoothConfig] for the rule. The switch only edits that list;
 * it never flips airplane mode itself.
 *
 * Blocking: shell and settings work, call off the main thread.
 */
class KeepBluetoothController(context: Context) {

    private val appContext: Context = context.applicationContext

    private fun readRadios(): String? = runCatching {
        Settings.Global.getString(appContext.contentResolver, KeepBluetoothConfig.KEY_RADIOS)
    }.getOrNull()

    /** True when Bluetooth is currently left out of airplane mode. */
    fun readKept(): Boolean = KeepBluetoothConfig.isKept(readRadios())

    /**
     * Applies [kept] and verifies by reading the list back. Returns
     * false when root was unavailable or the list did not change.
     */
    fun setKept(kept: Boolean): Boolean {
        val current = readRadios()
        val target = if (kept) {
            KeepBluetoothConfig.withoutBluetooth(current)
        } else {
            KeepBluetoothConfig.withBluetooth(current) ?: return true
        }
        if (RootShell.run(KeepBluetoothConfig.putCommand(target))?.success != true) {
            return false
        }
        return KeepBluetoothConfig.isKept(readRadios()) == kept
    }
}
