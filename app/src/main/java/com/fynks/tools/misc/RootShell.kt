package com.fynks.tools.misc

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * The one place that talks to `su`.
 *
 * Everything root-flavoured in Misc (the keyboard flip, Private DNS, the
 * debugging switches) goes through here so the failure rules stay in one
 * spot: try the `su` most devices ship first, fall back to a PATH lookup,
 * never hang a thread forever on a root prompt nobody answers, and only
 * treat a candidate as tried once its process actually started — a denied
 * prompt must not be asked twice by falling through to the second path,
 * which on most devices is the same binary.
 *
 * Blocking by design (it waits on a child process): callers run it on a
 * background dispatcher or their own worker thread, never the main thread.
 */
object RootShell {

    data class Result(val exitCode: Int, val output: String) {
        val success: Boolean get() = exitCode == 0
    }

    // KernelSU/Magisk install `su` at /system/bin/su; fall back to PATH
    // lookup when that exact path does not answer.
    private val SU_CANDIDATES = listOf("/system/bin/su", "su")

    /**
     * Runs [command] through su and returns its result, or null when no su
     * process could start or the timeout expired. The default timeout is
     * generous because the first run usually waits on the user answering
     * the root manager's prompt; later runs return at once.
     */
    fun run(command: String, timeoutSeconds: Long = 10): Result? {
        for (suPath in SU_CANDIDATES) {
            val process = try {
                ProcessBuilder(suPath, "-c", command)
                    .redirectErrorStream(true)
                    .start()
            } catch (_: Exception) {
                // No binary at this candidate: try the next one.
                continue
            }
            // A process started, so this candidate is authoritative,
            // success or denied prompt alike.
            return await(process, timeoutSeconds)
        }
        return null
    }

    /**
     * True when su answers `id` with uid 0. This is the check behind
     * Misc's root gating, so it pays the one-time manager prompt instead
     * of guessing from the mere presence of an su binary (which says
     * nothing about whether Tools was granted root).
     */
    fun isRootAvailable(timeoutSeconds: Long = 15): Boolean {
        val result = run("id", timeoutSeconds) ?: return false
        return result.success && "uid=0" in result.output
    }

    /**
     * Reads a system property with the plain (unprivileged) `getprop`
     * binary, or null when that could not run. Used for the HyperOS
     * security switch, whose value is a persist property any app may
     * read but only root may write; callers that hold root can fall back
     * to [run] with a getprop command when this returns null.
     */
    fun readProperty(name: String): String? {
        val process = try {
            ProcessBuilder("/system/bin/getprop", name)
                .redirectErrorStream(true)
                .start()
        } catch (_: Exception) {
            return null
        }
        val result = await(process, timeoutSeconds = 3) ?: return null
        return if (result.success) result.output.trim() else null
    }

    private fun await(process: Process, timeoutSeconds: Long): Result? {
        val captured = AtomicReference<ByteArray?>()
        val drainThread = Thread {
            runCatching { captured.set(process.inputStream.use { it.readBytes() }) }
        }.apply {
            isDaemon = true
            start()
        }
        try {
            process.outputStream.close()
        } catch (_: Exception) {
            // Already closed by the child exiting; nothing to do.
        }
        val finished = try {
            process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        } catch (_: InterruptedException) {
            process.destroyForcibly()
            drainThread.interrupt()
            return null
        }
        if (!finished) {
            process.destroyForcibly()
            drainThread.interrupt()
            return null
        }
        drainThread.join(250)
        val output = captured.get()?.toString(Charsets.UTF_8).orEmpty()
        return Result(process.exitValue(), output)
    }
}
