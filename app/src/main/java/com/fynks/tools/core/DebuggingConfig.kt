package com.fynks.tools.core

/**
 * Pure rules for the debugging switches: which settings key or system
 * property backs each Developer-options toggle, and the exact shell
 * commands that flip them. Kept free of Android APIs so the command
 * building is unit-testable; the Misc ViewModel and its root shell do the
 * actual reading and writing.
 *
 * - USB debugging is the stock Android global `adb_enabled`.
 * - Wireless debugging (Android 11+) is the stock global
 *   `adb_wifi_enabled`.
 * - "USB debugging (Security settings)" exists only on Xiaomi's MIUI /
 *   HyperOS. There it is not a settings row at all: the Settings app backs
 *   it with the persistent system property `persist.security.adbinput`
 *   (read by system_server whenever it decides whether an ADB session may
 *   inject input or grant permissions), mirrored on some builds into the
 *   global setting below. Writes therefore set the property — trying
 *   `setprop` first and Magisk/KernelSU's `resetprop` second, because the
 *   property service refuses some persist writes from some su contexts —
 *   and also write the mirrored global key, which stock Android simply
 *   ignores. Reading prefers the property and falls back to the setting.
 */
object DebuggingConfig {

    const val KEY_USB_DEBUGGING = "adb_enabled"
    const val KEY_WIRELESS_DEBUGGING = "adb_wifi_enabled"
    const val KEY_USB_DEBUGGING_SECURITY_SETTING = "usb_debugging_security_setting"

    const val PROP_USB_DEBUGGING_SECURITY = "persist.security.adbinput"

    /** First Android version with the Wireless debugging switch (Android 11). */
    const val WIRELESS_DEBUGGING_MIN_API = 30

    fun putCommand(key: String, enabled: Boolean): String =
        "settings put global $key ${if (enabled) 1 else 0}"

    /** Property writes to try, in order, for the HyperOS security switch. */
    fun securityPropertyCommands(enabled: Boolean): List<String> {
        val value = if (enabled) 1 else 0
        return listOf(
            "setprop $PROP_USB_DEBUGGING_SECURITY $value",
            "resetprop $PROP_USB_DEBUGGING_SECURITY $value"
        )
    }

    /** The mirrored global write that accompanies every security toggle. */
    fun securitySettingCommand(enabled: Boolean): String =
        putCommand(KEY_USB_DEBUGGING_SECURITY_SETTING, enabled)

    fun parseEnabled(value: Int?): Boolean = value == 1

    fun parseEnabled(value: String?): Boolean = value?.trim() == "1"

    /**
     * True on Xiaomi-family devices (Xiaomi, Redmi, POCO) running MIUI or
     * HyperOS, judged from the same build fields every device reports.
     * Used only to label the security-settings switch as HyperOS-only
     * elsewhere; the switch itself stays visible (disabled) off-HyperOS.
     */
    fun isHyperOs(manufacturer: String?, brand: String?, fingerprint: String?): Boolean {
        val haystack = listOf(manufacturer, brand, fingerprint)
            .filterNotNull()
            .joinToString(" ")
            .lowercase()
        return "xiaomi" in haystack || "redmi" in haystack || "poco" in haystack ||
            "miui" in haystack || "hyperos" in haystack
    }
}
