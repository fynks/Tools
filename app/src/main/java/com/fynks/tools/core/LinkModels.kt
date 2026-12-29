package com.fynks.tools.core

/** Metadata read from a saved page: title, description, and favicon URL only. */
data class LinkMetadata(
    val title: String? = null,
    val description: String? = null,
    val faviconUrl: String? = null
)

/** A link as it is shown in the library and written to the HTML export. */
data class SavedLink(
    val id: String,
    val url: String,
    val title: String,
    val canonicalUrl: String,
    val createdAt: Long,
    val description: String = "",
    val faviconUrl: String? = null,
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
