package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BridgeLinkDao {

    @Query("SELECT * FROM bridge_links ORDER BY updatedAt DESC LIMIT 30")
    fun observeRecentLinks(): Flow<List<BridgeLinkEntity>>

    @Query("SELECT * FROM bridge_links WHERE isSaved = 1 ORDER BY updatedAt DESC")
    fun observeSavedLinks(): Flow<List<BridgeLinkEntity>>

    @Query("SELECT * FROM bridge_links WHERE originalUrl = :url LIMIT 1")
    suspend fun findByOriginalUrl(url: String): BridgeLinkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BridgeLinkEntity): Long

    @Query("UPDATE bridge_links SET isSaved = :saved, updatedAt = :updatedAt WHERE originalUrl = :url")
    suspend fun updateSavedState(url: String, saved: Boolean, updatedAt: Long)

    @Query("DELETE FROM bridge_links WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM bridge_links WHERE isSaved = 0")
    suspend fun clearUnsavedRecents()
}
