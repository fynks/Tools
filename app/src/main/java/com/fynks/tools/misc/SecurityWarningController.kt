package com.fynks.tools.misc

import android.content.Context
import com.fynks.tools.core.DebuggingConfig
import com.fynks.tools.core.SecurityWarningConfig
import com.fynks.tools.core.SecurityWarningState

/**
 * Reads and seeds the SecurityCenter prefs that gate HyperOS's USB
 * install warnings. See [SecurityWarningConfig].
 *
 * All shell work is blocking; call off the main thread.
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
        // Stop Security Center first: a running copy rewrites the file
        // from memory and would clobber the edit.
        RootShell.run(SecurityWarningConfig.forceStopCommand(), timeoutSeconds = 5)
        if (RootShell.run(SecurityWarningConfig.writeCommand(updated))?.success != true) {
            return false
        }
        RootShell.run(SecurityWarningConfig.fixPermissionsCommand(), timeoutSeconds = 5)
        for (command in SecurityWarningConfig.installPropWriteCommands(enabled)) {
            if (RootShell.run(command)?.success == true) break
        }
        // Stop it again so whatever restarted in between re-reads the file.
        RootShell.run(SecurityWarningConfig.forceStopCommand(), timeoutSeconds = 5)

        val after = readState() ?: return false
        return after.installEnabled == enabled && after.interceptEnabled == !enabled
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
         * also ticks the consent checkbox and presses OK. the same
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
