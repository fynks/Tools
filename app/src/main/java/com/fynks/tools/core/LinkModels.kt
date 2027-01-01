package com.fynks.tools.core

import androidx.compose.runtime.Immutable

/** Metadata read from a saved page: its title, and nothing else. */
data class LinkMetadata(
    val title: String? = null
)

/** A link as it is shown in the library and written to the HTML export. */
@Immutable
data class SavedLink(
    val id: String,
    val url: String,
    val title: String,
    val canonicalUrl: String,
    val createdAt: Long,
    val metadataFetchedAt: Long = 0L
)

/** The parts collected from a share intent or the add-link dialog. */
data class LinkDraft(
    val url: String,
    val title: String
)

enum class SaveResult {
    SAVED,
    DUPLICATE,
    INVALID,
    ERROR
}
