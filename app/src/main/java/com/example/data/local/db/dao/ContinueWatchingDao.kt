package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.ContinueWatchingItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContinueWatchingDao {

  @Query("SELECT * FROM continue_watching_items ORDER BY updatedAtEpochMs DESC LIMIT :limit")
  fun observeRecent(limit: Int = 20): Flow<List<ContinueWatchingItemEntity>>

  @Query("SELECT * FROM continue_watching_items WHERE animeId = :animeId LIMIT 1")
  fun observeForAnime(animeId: Int): Flow<ContinueWatchingItemEntity?>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: ContinueWatchingItemEntity)

  @Query("DELETE FROM continue_watching_items WHERE animeId = :animeId")
  suspend fun deleteByAnimeId(animeId: Int)

  @Query("DELETE FROM continue_watching_items")
  suspend fun clearAll()
}
