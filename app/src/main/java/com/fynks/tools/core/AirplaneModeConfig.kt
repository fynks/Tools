package com.fynks.tools.core

/**
 * Pure rules for Misc's airplane-mode toggle, whose one special behaviour
 * is that Bluetooth is left exactly as it is.
 *
 * Stock Android turns off every radio listed in the global
 * `airplane_mode_radios` setting (typically `cell,bluetooth,wifi,nfc,...`)
 * when airplane mode goes on. Removing `bluetooth` from that list for the
 * duration of the toggle makes the system skip Bluetooth entirely — no
 * disconnect, no reconnect — and the original list is restored straight
 * afterwards so no stock behaviour changes persist. If a ROM ignores the
 * list change, the controller falls back to re-enabling Bluetooth itself.
 * Every command string is built here so the rule is unit-testable.
 */
object AirplaneModeConfig {

    const val KEY_AIRPLANE_MODE_ON = "airplane_mode_on"
    const val KEY_AIRPLANE_MODE_RADIOS = "airplane_mode_radios"

    private val RADIO_TOKEN = Regex("[a-z0-9_]+")

    /**
     * [radios] with the bluetooth token removed, or null when there is
     * nothing usable to write: no list stored (the ROM default applies,
     * which the controller must not fight), or bluetooth was the only
     * entry. Tokens are split on both separators, lower-cased and kept
     * only when they are plain `a-z0-9_`, so junk and anything a shell
     * could read as syntax never reach the command. A list that needs no
     * change (already without bluetooth) is returned as null too.
     */
    fun withoutBluetooth(radios: String?): String? {
        if (radios.isNullOrBlank()) return null
        val tokens = radios.split(',', ';')
            .map { it.trim().lowercase() }
            .filter { it.matches(RADIO_TOKEN) }
            .filterNot { it == "bluetooth" }
        if (tokens.isEmpty()) return null
        val joined = tokens.joinToString(",")
        return joined.takeIf { it != radios.trim().lowercase() }
    }

    fun putRadiosCommand(radios: String): String =
        "settings put global $KEY_AIRPLANE_MODE_RADIOS $radios"

    /** Mirrors what the system QS tile sends so radios react at once. */
    fun broadcastCommand(enabled: Boolean): String =
        "am broadcast -a android.intent.action.AIRPLANE_MODE --ez state $enabled"

    /**
     * Shell fallbacks that switch Bluetooth back on, tried only if the
     * radios-list trick was ignored and Bluetooth actually went off.
     * Different ROMs expose different ones; the controller verifies with
     * the adapter after each, so a missing command is harmless.
     */
    val BLUETOOTH_ENABLE_COMMANDS: List<String> = listOf(
        "cmd bluetooth_manager enable",
        "svc bluetooth enable",
        "cmd bluetooth enable"
    )
}
