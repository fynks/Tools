package com.fynks.tools.core

/**
 * Rules for Misc's HyperOS warnings switch.
 *
 * The 10-second "Danger" countdown screens live in
 * com.miui.securitycenter and have no settings key to disable the timer.
 * Skipping the timer itself needs a Zygisk/LSPosed hook (HyperCeiler,
 * HyperOS UI Skipper). Root alone can pre-seed the state those screens
 * gate, so they never open for ADB installs:
 * `security_adb_install_enable=true` and
 * `permcenter_install_intercept_enabled=false` in SecurityCenter's
 * remote_provider_preferences, plus `persist.security.adbinstall=1`.
 * USB debugging security settings are already handled by
 * `persist.security.adbinput` in DebuggingConfig.
 */
enum class SecurityWarningStatus {
    /** Install via USB seeded on and the install intercept removed. */
    SEEDED,

    /** Stock state: warnings intact. */
    NOT_SEEDED,

    /** Some but not all of the seeded state is present. */
    PARTIAL,

    /** Could not be read (no root yet, or not HyperOS). */
    UNKNOWN
}

data class SecurityWarningState(
    val installEnabled: Boolean?,
    val interceptEnabled: Boolean?,
    val adbInstallProp: Boolean?
) {
    val status: SecurityWarningStatus
        get() {
            if (installEnabled == null && interceptEnabled == null) {
                return SecurityWarningStatus.UNKNOWN
            }
            val seededPrefs = installEnabled == true && interceptEnabled == false
            val stockPrefs = installEnabled != true && interceptEnabled != false
            return when {
                seededPrefs -> SecurityWarningStatus.SEEDED
                stockPrefs -> SecurityWarningStatus.NOT_SEEDED
                else -> SecurityWarningStatus.PARTIAL
            }
        }
}

object SecurityWarningConfig {

    const val PREFS_PATH =
        "/data/data/com.miui.securitycenter/shared_prefs/remote_provider_preferences.xml"

    const val KEY_INSTALL_ENABLE = "security_adb_install_enable"
    const val KEY_INSTALL_INTERCEPT = "permcenter_install_intercept_enabled"
    const val PROP_INSTALL = "persist.security.adbinstall"

    fun catCommand(): String = "cat $PREFS_PATH"

    fun getPropCommand(): String = "getprop $PROP_INSTALL"

    /** Replaces the file in place via a quoted heredoc, keeping owner and SELinux label. */
    fun writeCommand(xmlContent: String): String =
        "cat > $PREFS_PATH <<'TOOLS_EOF'\n$xmlContent\nTOOLS_EOF"

    /** Best effort permissions fix when the file had to be created. */
    fun fixPermissionsCommand(): String =
        "chown 1000:1000 $PREFS_PATH; chmod 660 $PREFS_PATH; restorecon $PREFS_PATH"

    /** Stops Security Center so it reloads the file and cannot overwrite it from memory. */
    fun forceStopCommand(): String = "am force-stop com.miui.securitycenter"

    /** Property writes to try, in order (same setprop/resetprop pair as adbinput). */
    fun installPropWriteCommands(enabled: Boolean): List<String> {
        val value = if (enabled) 1 else 0
        return listOf(
            "setprop $PROP_INSTALL $value",
            "resetprop $PROP_INSTALL $value"
        )
    }

    fun parseBooleanPref(xml: String, key: String): Boolean? =
        Regex("""name="${Regex.escape(key)}"\s+value="(true|false)"""")
            .find(xml)
            ?.groupValues
            ?.get(1)
            ?.let { it == "true" }

    /**
     * [xml] with both prefs set, inserting either key before `</map>`
     * when absent (a fresh SecurityCenter may not have written them yet).
     * Null when the file has no map to write into.
     */
    fun withPrefs(
        xml: String,
        installEnable: Boolean,
        interceptEnabled: Boolean
    ): String? {
        var out = setPref(xml, KEY_INSTALL_ENABLE, installEnable) ?: return null
        out = setPref(out, KEY_INSTALL_INTERCEPT, interceptEnabled) ?: return null
        return out
    }

    private fun setPref(xml: String, key: String, value: Boolean): String? {
        val replacement = "name=\"$key\" value=\"$value\""
        val existing = Regex("""name="${Regex.escape(key)}"\s+value="(true|false)"""")
        if (existing.containsMatchIn(xml)) {
            // String overload: the replacement holds no $ or \ group
            // references, so it is inserted verbatim.
            return existing.replaceFirst(xml, replacement)
        }
        val close = xml.lastIndexOf("</map>")
        if (close < 0) return null
        val insertion = "    <boolean $replacement />\n"
        return xml.substring(0, close) + insertion + xml.substring(close)
    }
}
