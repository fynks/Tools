package com.fynks.tools.misc

import android.content.Context
import android.provider.Settings
import com.fynks.tools.core.PrivateDnsConfig
import com.fynks.tools.core.PrivateDnsState

/**
 * Reads and toggles Private DNS for both the Misc tab and the Quick
 * Settings tile, so the two surfaces can never disagree about what
 * "back on" restores.
 *
 * Reading the mode and specifier needs no permission. Writing them is a
 * global setting, so writes go through [RootShell] (`settings put global
 * private_dns_mode …`) and are verified by re-reading: the exit code
 * alone is not proof the setting changed, the same rule the keyboard
 * flip has always followed.
 *
 * When this controller switches Private DNS off, it first remembers the
 * mode that was active in private preferences. Switching back on
 * restores that mode (see [PrivateDnsConfig.enabledMode]) instead of
 * forcing a particular one; the provider hostname specifier is never
 * touched, so a strict-mode setup survives an off/on round trip. If
 * Private DNS was switched off in system Settings instead, nothing is
 * remembered and "on" falls back to the specifier: hostname when one is
 * stored, opportunistic otherwise.
 *
 * Blocking: every method here does shell or settings work and must be
 * called off the main thread.
 */
class PrivateDnsController(context: Context) {

    private val appContext: Context = context.applicationContext

    fun readState(): PrivateDnsState = PrivateDnsState(
        mode = Settings.Global.getString(appContext.contentResolver, PrivateDnsConfig.KEY_MODE),
        specifier = Settings.Global.getString(appContext.contentResolver, PrivateDnsConfig.KEY_SPECIFIER)
    )

    /**
     * Switches Private DNS on or off and verifies the result. Returns
     * false when root was unavailable or the setting did not change.
     */
    fun setEnabled(enabled: Boolean): Boolean {
        val current = readState()
        if (current.isOn == enabled) return true

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!enabled) {
            // Remember what "on" looked like before turning it off.
            prefs.edit()
                .putString(KEY_LAST_ENABLED_MODE, current.mode)
                .apply()
        }
        val lastEnabledMode = prefs.getString(KEY_LAST_ENABLED_MODE, null)
        val commands = PrivateDnsConfig.commandsToSet(
            enabled = enabled,
            specifier = current.specifier,
            lastEnabledMode = lastEnabledMode
        )
        for (command in commands) {
            if (RootShell.run(command)?.success != true) return false
        }
        return readState().isOn == enabled
    }

    private companion object {
        const val PREFS_NAME = "private_dns"
        const val KEY_LAST_ENABLED_MODE = "last_enabled_mode"
    }
}
