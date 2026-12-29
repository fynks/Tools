package com.fynks.tools.core

/**
 * Identities of the two keyboards this device actually switches between.
 * Ported from HyperOS-Keyboard-Picker: the one-tap flip targets these ids
 * by design, while the chooser path works on any device.
 */
object ImeIds {

    const val SWIFTKEY_ID = "com.touchtype.swiftkey.beta/com.touchtype.KeyboardService"
    const val GBOARD_ID = "com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME"
    const val SWIFTKEY_LABEL = "SwiftKey"
    const val GBOARD_LABEL = "Gboard"

    /** The keyboard to flip to, or null when [currentId] is neither target. */
    fun flip(currentId: String?): String? = when (currentId) {
        SWIFTKEY_ID -> GBOARD_ID
        GBOARD_ID -> SWIFTKEY_ID
        else -> null
    }

    fun labelFor(id: String?): String? = when (id) {
        SWIFTKEY_ID -> SWIFTKEY_LABEL
        GBOARD_ID -> GBOARD_LABEL
        else -> null
    }

    fun otherLabel(currentId: String?): String? = labelFor(flip(currentId))

    /** True when [installedIds] contains either flip target. */
    fun isFlipTarget(id: String?): Boolean = labelFor(id) != null
}
