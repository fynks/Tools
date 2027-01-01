package com.fynks.tools.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.fynks.tools.core.RecentEntry
import com.fynks.tools.core.SavedLink

/** One saved link. The canonical URL is unique: the same page is never saved twice. */
@Entity(
    tableName = "links",
    indices = [Index(value = ["canonicalUrl"], unique = true)]
)
data class LinkEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val canonicalUrl: String,
    val createdAt: Long,
    val metadataFetchedAt: Long
)

/** One recently opened file. The path is the identity; re-opening updates the row. */
@Entity(tableName = "recents")
data class RecentEntity(
    @PrimaryKey val path: String,
    val name: String,
    val originalUri: String?,
    val sizeBytes: Long,
    val lastOpened: Long
)

fun SavedLink.toEntity(): LinkEntity = LinkEntity(
    id = id,
    url = url,
    title = title,
    canonicalUrl = canonicalUrl,
    createdAt = createdAt,
    metadataFetchedAt = metadataFetchedAt
)

fun LinkEntity.toModel(): SavedLink = SavedLink(
    id = id,
    url = url,
    title = title,
    canonicalUrl = canonicalUrl,
    createdAt = createdAt,
    metadataFetchedAt = metadataFetchedAt
)

fun RecentEntry.toEntity(): RecentEntity = RecentEntity(
    path = path,
    name = name,
    originalUri = originalUri,
    sizeBytes = sizeBytes,
    lastOpened = lastOpened
)

fun RecentEntity.toModel(): RecentEntry = RecentEntry(
    name = name,
    path = path,
    originalUri = originalUri,
    sizeBytes = sizeBytes,
    lastOpened = lastOpened
)
