package com.fynks.tools.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/** The system clipboard, or null when the service is unavailable. */
private fun Context.clipboard(): ClipboardManager? =
    getSystemService(ClipboardManager::class.java)

/** Puts [text] on the clipboard under [label]. */
fun Context.copyPlainText(text: String, label: String) {
    clipboard()?.setPrimaryClip(ClipData.newPlainText(label, text))
}

/** The first item on the clipboard as text, or null when it holds none. */
fun Context.clipboardText(): String? =
    clipboard()?.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(this)
        ?.toString()
