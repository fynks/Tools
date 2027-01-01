package com.fynks.tools.core

/**
 * Pure rules for Misc's HyperOS security-warning bypass.
 *
 * The research, in short: the 10-second "Danger" countdown screens live
 * in com.miui.securitycenter (AdbInputApplyActivity for USB debugging
 * security settings, AdbInstallVerifyActivity for enabling Install via
 * USB, AdbInstallActivity for the per-install confirmation). Every
 * known skipper — HyperCeiler, HyperOS UI Skipper, NoWait10s — is an
 * in-process hook injected with Zygisk/LSPosed that makes the countdown
 * finish instantly; there is no settings key that turns the timer off
 * (the candidate keys are simply absent on HyperOS).
 *
 * What root *can* do without any injection is pre-seed the state those
 * screens gate, so they never launch for the ADB flows at all:
 * `security_adb_install_enable=true` in SecurityCenter's
 * remote_provider_preferences (Install via USB shows on, no wizard),
 * `permcenter_install_intercept_enabled=false` in the same file (no
 * per-install confirmation countdown), and
 * `persist.security.adbinstall=1`. This is exactly what the existing
 * root modules do, minus their boot-time re-application. It is
 * stronger than skipping a timer — the features themselves end up
 * enabled — so Misc labels it as bypassing the warnings, shows the
 * live seeded state, and warns when HyperCeiler (which does the same
 * job by hooking) is also present. Accessibility grants via the
 * Settings UI have no equivalent root-only bypass and are out of scope.
 *
 * The USB-debugging security-settings wizard needs no seeding here:
 * Misc's existing debugging toggle writes `persist.security.adbinput`
 * directly, so that wizard is already bypassed.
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
            // Nothing readable at all is indistinguishable from the file
            // being absent: report unknown rather than guessing stock.
            if (installEnabled == null && interceptEnabled == null &&
                adbInstallProp == null
            ) {
                return SecurityWarningStatus.UNKNOWN
            }
            // Absent keys mean the stock defaults: install off, intercept on.
            val install = installEnabled ?: false
            val seededPrefs = install && interceptEnabled == false
            val stockPrefs = !install && interceptEnabled != false
            return when {
                seededPrefs && adbInstallProp == true -> SecurityWarningStatus.SEEDED
                stockPrefs && adbInstallProp != true -> SecurityWarningStatus.NOT_SEEDED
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

    /**
     * The write that replaces the whole prefs file. Base64 keeps the
     * content safe from shell quoting, and `>` truncates the existing
     * file in place, preserving its owner, mode and SELinux context.
     */
    fun writeCommand(base64Content: String): String =
        "echo $base64Content | base64 -d > $PREFS_PATH"

    /** Kills the SecurityCenter process that caches these prefs in memory. */
    fun reloadCommand(): String =
        "pkill -9 -f com.miui.securitycenter.remote"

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
