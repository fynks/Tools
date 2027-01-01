package com.fynks.tools.keyboard

import android.content.Context
import android.provider.Settings
import com.fynks.tools.core.ImeIds
import com.fynks.tools.misc.RootShell

/**
 * Switches between the two keyboards configured in [ImeIds], using root.
 * Ported from HyperOS-Keyboard-Picker, including its failure rule: the
 * `su` exit code is not enough, the setting itself must have changed.
 * The su plumbing now lives in [RootShell], shared with Misc's other
 * root tools.
 */
class KeyboardFlip(context: Context) {

    enum class Result { SWITCHED, UNAVAILABLE, FAILED }

    private val appContext: Context = context.applicationContext

    fun currentId(): String? =
        Settings.Secure.getString(appContext.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)

    /**
     * Attempts the flip. Blocking (waits for `su`, and on first use for
     * the user to answer the root manager's prompt): call from a
     * background dispatcher, never the main thread.
     */
    fun flip(): Result {
        val target = ImeIds.flip(currentId()) ?: return Result.UNAVAILABLE

        val switched = RootShell.run("ime set $target")?.success == true
        // The command's exit code is not enough: verify the setting changed.
        return if (switched && target == currentId()) Result.SWITCHED else Result.FAILED
    }
}
