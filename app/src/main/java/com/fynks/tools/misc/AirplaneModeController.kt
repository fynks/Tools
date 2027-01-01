package com.fynks.tools.misc

import android.bluetooth.BluetoothManager
import android.content.Context
import android.provider.Settings
import com.fynks.tools.core.AirplaneModeConfig
import com.fynks.tools.core.DebuggingConfig

/**
 * Toggles airplane mode through root — with Bluetooth deliberately left
 * out of it.
 *
 * Stock behaviour, which the user explicitly does not want: turning
 * airplane mode on kills Bluetooth (and the connection to headphones).
 * So before flipping the setting, this removes `bluetooth` from
 * `airplane_mode_radios` (see [AirplaneModeConfig]); the system then
 * skips Bluetooth entirely, in both directions. The original list is
 * restored immediately after, so nothing about stock behaviour is
 * permanently changed.
 *
 * Belt and braces: some ROMs cache the radios list at boot and ignore
 * the temporary change. Turning airplane mode *on* therefore also
 * checks the adapter afterwards and, if Bluetooth was on before and
 * the system turned it off anyway, switches it back on via shell
 * fallbacks. Verification is by reading the setting (and the adapter)
 * back, never by exit code alone.
 *
 * Blocking: shell and adapter polling — call off the main thread.
 */
class AirplaneModeController(context: Context) {

    private val appContext: Context = context.applicationContext

    fun readAirplaneOn(): Boolean =
        runCatching {
            Settings.Global.getInt(
                appContext.contentResolver, AirplaneModeConfig.KEY_AIRPLANE_MODE_ON, 0
            )
        }.getOrDefault(0) == 1

    fun isBluetoothOn(): Boolean = try {
        val manager = appContext.getSystemService(BluetoothManager::class.java)
        manager?.adapter?.isEnabled == true
    } catch (_: Exception) {
        // No adapter, or the permission answer changed under us: treat
        // as off so the restore pass simply never triggers.
        false
    }

    /**
     * Switches airplane mode to [enabled], preserving the Bluetooth
     * state from before the toggle, and verifies both by reading back.
     */
    fun setEnabled(enabled: Boolean): Boolean {
        val bluetoothWasOn = isBluetoothOn()
        val radios = runCatching {
            Settings.Global.getString(
                appContext.contentResolver, AirplaneModeConfig.KEY_AIRPLANE_MODE_RADIOS
            )
        }.getOrNull()
        val withoutBluetooth = AirplaneModeConfig.withoutBluetooth(radios)

        var radiosModified = false
        try {
            if (withoutBluetooth != null) {
                radiosModified =
                    RootShell.run(AirplaneModeConfig.putRadiosCommand(withoutBluetooth))
                        ?.success == true
            }
            val put = DebuggingConfig.putCommand(
                AirplaneModeConfig.KEY_AIRPLANE_MODE_ON, enabled
            )
            if (RootShell.run(put)?.success != true) return false
            // Best effort: ConnectivityService also observes the setting
            // directly, but the broadcast is what the system tile sends.
            RootShell.run(AirplaneModeConfig.broadcastCommand(enabled), timeoutSeconds = 5)
            if (readAirplaneOn() != enabled) return false

            if (enabled && bluetoothWasOn && !isBluetoothOn()) {
                restoreBluetooth()
            }
            return readAirplaneOn() == enabled &&
                (!enabled || !bluetoothWasOn || isBluetoothOn())
        } finally {
            if (radiosModified && radios != null) {
                RootShell.run(AirplaneModeConfig.putRadiosCommand(radios), timeoutSeconds = 5)
            }
        }
    }

    private fun restoreBluetooth() {
        for (command in AirplaneModeConfig.BLUETOOTH_ENABLE_COMMANDS) {
            RootShell.run(command, timeoutSeconds = 5)
            // The adapter takes a moment to come up after the command.
            var waitedMs = 0L
            while (!isBluetoothOn() && waitedMs < 2_000) {
                Thread.sleep(250)
                waitedMs += 250
            }
            if (isBluetoothOn()) return
        }
    }
}
