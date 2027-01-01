package com.fynks.tools.core

/**
 * Pure rules for Misc's Keep BT switch.
 *
 * Stock Android turns off every radio listed in the global
 * `airplane_mode_radios` setting (typically `cell,bluetooth,wifi,nfc`)
 * whenever airplane mode goes on, no matter who turned it on: the
 * Quick Settings tile, the power menu, or this app. Removing
 * `bluetooth` from that list makes the system skip Bluetooth entirely,
 * so it stays connected through every airplane mode toggle. The list
 * is edited once and left that way; nothing here flips airplane mode
 * itself.
 *
 * When no list is stored the ROM default applies, which includes
 * Bluetooth. Turning Keep BT on then writes the standard default
 * without it. Tokens are normalised to plain `a-z0-9_` so the result
 * is always safe to embed in a shell command.
 */
object KeepBluetoothConfig {

    const val KEY_RADIOS = "airplane_mode_radios"

    /** Standard default list without Bluetooth, for when none is stored. */
    const val DEFAULT_RADIOS = "cell,wifi,nfc"

    private val TOKEN = Regex("[a-z0-9_]+")

    private fun tokens(radios: String): List<String> =
        radios.split(',', ';')
            .map { it.trim().lowercase() }
            .filter { it.matches(TOKEN) }

    /** True when a stored list exists and leaves Bluetooth out of it. */
    fun isKept(radios: String?): Boolean =
        !radios.isNullOrBlank() && "bluetooth" !in tokens(radios)

    /**
     * The list to write when Keep BT is turned on: the current list
     * without Bluetooth, or the standard default when none is stored.
     */
    fun withoutBluetooth(radios: String?): String {
        if (radios.isNullOrBlank()) return DEFAULT_RADIOS
        val kept = tokens(radios).filterNot { it == "bluetooth" }
        return kept.ifEmpty { DEFAULT_RADIOS.split(',') }.joinToString(",")
    }

    /**
     * The list to write when Keep BT is turned off, or null when there
     * is nothing to write: no list stored (the default already includes
     * Bluetooth) or Bluetooth is already in it. Bluetooth goes back
     * after `cell`, where the stock list has it.
     */
    fun withBluetooth(radios: String?): String? {
        if (radios.isNullOrBlank()) return null
        val current = tokens(radios)
        if ("bluetooth" in current) return null
        val at = current.indexOf("cell") + 1
        return (current.take(at) + "bluetooth" + current.drop(at)).joinToString(",")
    }

    fun putCommand(radios: String): String =
        "settings put global $KEY_RADIOS $radios"
}
