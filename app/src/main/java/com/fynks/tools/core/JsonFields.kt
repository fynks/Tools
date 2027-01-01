package com.fynks.tools.core

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Tolerant field reads for the JSON kept in SharedPreferences. Stored data
 * is written by this app only, but older versions wrote some fields as
 * text and some as numbers, so both forms are accepted.
 */

/** A string field, or "" when absent or null. Numbers read as their text. */
fun JsonObject.text(key: String): String =
    (this[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content.orEmpty()

/** A numeric field (also accepted as text), or [default] when absent or not a number. */
fun JsonObject.long(key: String, default: Long = 0L): Long =
    (this[key] as? JsonPrimitive)?.longOrNull ?: default
