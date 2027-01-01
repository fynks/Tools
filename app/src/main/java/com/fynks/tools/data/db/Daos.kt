package com.fynks.tools.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkDao {
    @Query("SELECT * FROM links ORDER BY createdAt DESC")
    suspend fun all(): List<LinkEntity>

    @Query("SELECT * FROM links WHERE id = :id")
    suspend fun byId(id: String): LinkEntity?

    @Query("SELECT canonicalUrl FROM links")
    suspend fun canonicalUrls(): List<String>

    @Query("SELECT COUNT(*) FROM links WHERE id = :id OR canonicalUrl = :canonical")
    suspend fun countClashing(id: String, canonical: String): Int

    /** Returns the new row id per link, or -1 for each one skipped as a duplicate. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoring(links: List<LinkEntity>): List<Long>

    @Update
    suspend fun update(link: LinkEntity): Int

    @Query("DELETE FROM links WHERE id = :id")
    suspend fun delete(id: String): Int

    @Query("DELETE FROM links")
    suspend fun clear(): Int
}

@Dao
interface RecentDao {
    @Query("SELECT * FROM recents ORDER BY lastOpened DESC")
    fun observeAll(): Flow<List<RecentEntity>>

    @Query("SELECT path FROM recents")
    suspend fun paths(): List<String>

    @Upsert
    suspend fun upsert(recent: RecentEntity)

    @Upsert
    suspend fun upsertAll(recents: List<RecentEntity>)

    @Query("DELETE FROM recents WHERE path = :path")
    suspend fun delete(path: String): Int

    /** Keeps only the [keep] most recently opened rows. */
    @Query(
        "DELETE FROM recents WHERE path NOT IN " +
            "(SELECT path FROM recents ORDER BY lastOpened DESC LIMIT :keep)"
    )
    suspend fun trimTo(keep: Int): Int

    @Query("DELETE FROM recents")
    suspend fun clear(): Int
}
