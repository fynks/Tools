package com.fynks.tools.keyboard

import android.app.Activity
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import com.fynks.tools.R

/**
 * Opens Android's own keyboard chooser via
 * [InputMethodManager.showInputMethodPicker] and gets out of the way.
 *
 * Ported from HyperOS-Keyboard-Picker with its behaviour unchanged:
 * the chooser is a system dialog attached to this activity's window, so the
 * activity has to stay alive while that dialog is up, and the window itself
 * has to be a real, opaque, focused one or the request is dropped silently.
 *
 * The timing below is not decorative. Requesting the chooser as soon as the
 * activity is created, or from the first focus callback, was measured to fail
 * on Android 15 / HyperOS: the window has not been registered with the window
 * manager yet, so the dialog has nothing to attach to. A delayed first request
 * plus one retry is what reliably opens it.
 *
 * Focus is the signal for when the chooser opened and closed, but only after a
 * request has actually been made. Losing focus before then, to the notification
 * shade, a system dialog, or the screen turning off, says nothing about the
 * chooser, so [State.IDLE] is tracked separately from [State.PENDING].
 *
 * Do not add `noHistory`/`finishOnTaskLaunch`, and do not make the root view
 * translucent or empty: both silently break the chooser.
 */
class PickerActivity : Activity() {

    private enum class State { IDLE, PENDING, SHOWN, CLOSED }

    private var imm: InputMethodManager? = null
    private var state: State = State.IDLE
    private var retried: Boolean = false
    private var failureToastShown: Boolean = false
    private val firstRequestRunnable = Runnable { requestChooserSafely() }
    private val retryRequestRunnable = Runnable { retryChooserSafely() }
    private val giveUpRunnable = Runnable { giveUp() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // An opaque view: a translucent or content-less window gets ignored.
        setContentView(R.layout.activity_picker)

        val manager = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
        if (manager == null) {
            finishAndRemoveTask()
            return
        }
        imm = manager
        window.decorView.postDelayed(firstRequestRunnable, FIRST_REQUEST_AFTER_MS)
    }

    override fun onDestroy() {
        window.decorView.removeCallbacks(firstRequestRunnable)
        window.decorView.removeCallbacks(retryRequestRunnable)
        window.decorView.removeCallbacks(giveUpRunnable)
        super.onDestroy()
    }

    private fun requestChooserSafely() {
        try {
            requestChooser()
        } catch (_: Exception) {
            // The picker threw before requestChooser could schedule its timers.
            // Allow the same delayed retry rather than reporting the first failure.
            window.decorView.postDelayed(retryRequestRunnable, RETRY_REQUEST_AFTER_MS)
            window.decorView.postDelayed(giveUpRunnable, GIVE_UP_AFTER_MS)
        }
    }

    private fun retryChooserSafely() {
        try {
            retryChooser()
        } catch (_: Exception) {
            // Includes ActivityNotFoundException. This was the final attempt.
            state = State.CLOSED
            if (!failureToastShown) {
                failureToastShown = true
                Toast.makeText(
                    this,
                    "Couldn't open keyboard picker. Enable at least two keyboards in Settings.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            finishAndRemoveTask()
        }
    }

    private fun requestChooser() {
        if (isFinishing || isDestroyed) return
        state = State.PENDING
        imm?.showInputMethodPicker()
        window.decorView.postDelayed(retryRequestRunnable, RETRY_REQUEST_AFTER_MS)
        window.decorView.postDelayed(giveUpRunnable, GIVE_UP_AFTER_MS)
    }

    private fun retryChooser() {
        if (isFinishing || isDestroyed || retried || state != State.PENDING) return
        retried = true
        imm?.showInputMethodPicker()
    }

    private fun giveUp() {
        // Still PENDING means the chooser never took focus: the request was
        // refused, so close instead of leaving a window that does nothing.
        if (!isFinishing && !isDestroyed && state == State.PENDING) {
            finishAndRemoveTask()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (state == State.PENDING && !hasFocus) {
            // The chooser opened: pending callbacks now do nothing because state is SHOWN.
            state = State.SHOWN
        } else if (state == State.SHOWN && hasFocus) {
            state = State.CLOSED
            finishAndRemoveTask()
        }
    }

    private companion object {
        /** Delay before the first request, once the window has settled. */
        const val FIRST_REQUEST_AFTER_MS = 500L

        /** The first request is not always enough; ask once more. */
        const val RETRY_REQUEST_AFTER_MS = 1_500L

        /** If the chooser never opened, close instead of stranding an idle window. */
        const val GIVE_UP_AFTER_MS = 10_000L
    }
}
