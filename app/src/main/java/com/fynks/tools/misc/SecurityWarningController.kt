package com.fynks.tools.misc

import android.content.Context
import com.fynks.tools.core.DebuggingConfig
import com.fynks.tools.core.SecurityWarningConfig
import com.fynks.tools.core.SecurityWarningState
import java.util.Base64

/**
 * Reads and seeds the SecurityCenter state behind HyperOS's USB-install
 * warning screens. See [SecurityWarningConfig] for the full research:
 * the countdowns themselves only yield to an in-process (Zygisk) hook,
 * but pre-seeding the gated state by root shell means the wizards and
 * the confirmation countdown never launch in the first place.
 *
 * Reading needs root (the prefs file is system-owned); every read here
 * goes through `su` and a failed read is reported as null rather than
 * guessed. Writing replaces the prefs file through a base64 pipe so
 * its owner/mode/label survive, mirrors the property, then kills the
 * cached SecurityCenter remote process so it reloads — the same
 * sequence the existing root modules use, applied on demand instead
 * of at every boot.
 *
 * Blocking: `su` work throughout — call off the main thread.
 */
class SecurityWarningController(private val context: Context) {

    /** Current seeded state, or null when it cannot be read. */
    fun readState(): SecurityWarningState? {
        val xml = RootShell.run(SecurityWarningConfig.catCommand())
            ?.takeIf { it.success }
            ?.output
            ?: return null
        return SecurityWarningState(
            installEnabled = SecurityWarningConfig.parseBooleanPref(
                xml, SecurityWarningConfig.KEY_INSTALL_ENABLE
            ),
            interceptEnabled = SecurityWarningConfig.parseBooleanPref(
                xml, SecurityWarningConfig.KEY_INSTALL_INTERCEPT
            ),
            adbInstallProp = readInstallProp()
        )
    }

    /**
     * Seeds ([enabled] = true) or restores (false) the bypass state and
     * verifies by re-reading both layers.
     */
    fun setSeeded(enabled: Boolean): Boolean {
        val xml = RootShell.run(SecurityWarningConfig.catCommand())
            ?.takeIf { it.success }
            ?.output
            ?: return false
        val updated = SecurityWarningConfig.withPrefs(
            xml,
            installEnable = enabled,
            interceptEnabled = !enabled
        ) ?: return false
        val encoded = Base64.getEncoder()
            .encodeToString(updated.toByteArray(Charsets.UTF_8))
        if (RootShell.run(SecurityWarningConfig.writeCommand(encoded))?.success != true) {
            return false
        }
        for (command in SecurityWarningConfig.installPropWriteCommands(enabled)) {
            if (RootShell.run(command)?.success == true) break
        }
        // Best effort: if the process is not running there is no cache
        // to invalidate, and the next start reads the file fresh anyway.
        RootShell.run(SecurityWarningConfig.reloadCommand(), timeoutSeconds = 5)

        val after = readState() ?: return false
        return after.installEnabled == enabled &&
            after.interceptEnabled == !enabled &&
            after.adbInstallProp == enabled
    }

    private fun readInstallProp(): Boolean? {
        val plain = RootShell.readProperty(SecurityWarningConfig.PROP_INSTALL)
        if (plain != null) return DebuggingConfig.parseEnabled(plain)
        val viaSu = RootShell.run(SecurityWarningConfig.getPropCommand(), 3)
            ?.output?.trim() ?: return null
        return DebuggingConfig.parseEnabled(viaSu)
    }

    companion object {
        /** HyperCeiler's package; its in-process skip overlaps this seeding. */
        const val HYPERCEILER_PACKAGE = "com.sevtinge.hyperceiler"

        /** True when HyperCeiler is installed (its own skip may already be on). */
        fun isHyperCeilerInstalled(context: Context): Boolean =
            isInstalled(context, HYPERCEILER_PACKAGE)

        /**
         * HyperOS UI Skipper's package (Hengen42/hyperos-ui-skipper): a
         * headless Xposed hook (`dev.hengen.uiskipper`) injected into
         * com.miui.securitycenter via Zygisk/LSPosed. It zeroes the
         * InterceptBaseFragment timer and, in its Full Automatic mode,
         * also ticks the consent checkbox and presses OK — the same
         * screens this seeding bypasses for the USB install flows, so
         * the two overlap and the card warns about it.
         */
        const val UI_SKIPPER_PACKAGE = "dev.hengen.uiskipper"

        /** Global setting UI Skipper's WebUI writes its mode to. */
        const val UI_SKIPPER_MODE_KEY = "hyperos_uiskipper_mode"

        /** Mode value meaning Full Automatic (auto-tick + auto-OK). */
        const val UI_SKIPPER_MODE_FULL_AUTO = 2

        /** True when HyperOS UI Skipper's hook APK is installed. */
        fun isUiSkipperInstalled(context: Context): Boolean =
            isInstalled(context, UI_SKIPPER_PACKAGE)

        /** UI Skipper's configured mode, or null when it cannot be read. */
        fun uiSkipperMode(context: Context): Int? = try {
            android.provider.Settings.Global.getInt(
                context.contentResolver, UI_SKIPPER_MODE_KEY, 1
            )
        } catch (_: Exception) {
            null
        }

        private fun isInstalled(context: Context, packageName: String): Boolean = try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: Exception) {
            false
        }
    }
}
