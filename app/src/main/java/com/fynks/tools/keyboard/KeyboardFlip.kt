package com.fynks.tools.keyboard

import android.content.Context
import android.provider.Settings
import com.fynks.tools.core.ImeIds
import java.util.concurrent.TimeUnit

/**
 * Switches between the two keyboards configured in [ImeIds], using root.
 * Ported from HyperOS-Keyboard-Picker, including its failure rule: the
 * `su` exit code is not enough, the setting itself must have changed.
 */
class KeyboardFlip(context: Context) {

    enum class Result { SWITCHED, UNAVAILABLE, FAILED }

    private val appContext: Context = context.applicationContext

    fun currentId(): String? =
        Settings.Secure.getString(appContext.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)

    /**
     * Attempts the flip. Blocking (waits up to 3 s for `su`): call from a
     * background dispatcher, never the main thread.
     */
    fun flip(): Result {
        val target = ImeIds.flip(currentId()) ?: return Result.UNAVAILABLE

        val switched = runSuCommand("ime set $target")
        // The command's exit code is not enough: verify the setting changed.
        return if (switched && target == currentId()) Result.SWITCHED else Result.FAILED
    }

    private fun runSuCommand(command: String): Boolean {
        // KernelSU/Magisk install `su` at /system/bin/su; fall back to PATH
        // lookup when that exact path does not answer.
        for (suPath in listOf("/system/bin/su", "su")) {
            try {
                val process = ProcessBuilder(suPath, "-c", command)
                    .redirectErrorStream(true)
                    .start()
                process.outputStream.close()
                val drainThread = Thread {
                    runCatching { process.inputStream.use { it.readBytes() } }
                }.apply { isDaemon = true; start() }
                val finished = process.waitFor(3, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    drainThread.interrupt()
                    return false
                }
                drainThread.join(250)
                if (process.exitValue() == 0) return true
            } catch (_: Exception) {
                // Try the next candidate.
            }
        }
        return false
    }
}
