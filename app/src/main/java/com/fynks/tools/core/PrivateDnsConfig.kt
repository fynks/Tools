package com.fynks.tools.core

/**
 * Pure rules for the Private DNS toggle.
 *
 * Android stores Private DNS in two global settings: `private_dns_mode`
 * (`off` | `opportunistic` | `hostname`) and `private_dns_specifier` (the
 * provider hostname used in strict `hostname` mode). Turning Private DNS
 * off only changes the mode; the specifier stays put, so turning it back on
 * can restore exactly what was there before. The controller remembers the
 * mode that was active when it was switched off (see
 * [com.fynks.tools.misc.PrivateDnsController]) and this object decides what
 * "back on" means; every command string is built here so the rule is
 * unit-testable without a device.
 */
data class PrivateDnsState(
    val mode: String?,
    val specifier: String?
) {
    /** Any mode other than `off` (or an unset key) counts as on. */
    val isOn: Boolean get() = PrivateDnsConfig.isOn(mode)
}

object PrivateDnsConfig {

    const val KEY_MODE = "private_dns_mode"
    const val KEY_SPECIFIER = "private_dns_specifier"

    const val MODE_OFF = "off"
    const val MODE_OPPORTUNISTIC = "opportunistic"
    const val MODE_HOSTNAME = "hostname"

    fun isOn(mode: String?): Boolean =
        !mode.isNullOrEmpty() && mode != MODE_OFF

    /**
     * The mode to restore when switching back on: the remembered mode when
     * it is still usable, otherwise `hostname` when a specifier is stored,
     * otherwise Android's default, `opportunistic`. Strict `hostname` mode
     * without a specifier would leave the device with no DNS at all, so it
     * always falls back to `opportunistic`.
     */
    fun enabledMode(specifier: String?, lastEnabledMode: String?): String {
        val remembered = lastEnabledMode?.takeIf {
            it == MODE_OPPORTUNISTIC || it == MODE_HOSTNAME
        }
        val restored = remembered
            ?: if (!specifier.isNullOrBlank()) MODE_HOSTNAME else MODE_OPPORTUNISTIC
        return if (restored == MODE_HOSTNAME && specifier.isNullOrBlank()) {
            MODE_OPPORTUNISTIC
        } else {
            restored
        }
    }

    fun commandForMode(mode: String): String =
        "settings put global $KEY_MODE $mode"

    /** Commands that switch Private DNS on or off, preserving the specifier. */
    fun commandsToSet(
        enabled: Boolean,
        specifier: String?,
        lastEnabledMode: String?
    ): List<String> = listOf(
        commandForMode(
            if (enabled) enabledMode(specifier, lastEnabledMode) else MODE_OFF
        )
    )
}
