package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.WatchlistItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchlistDao {

  @Query("SELECT * FROM watchlist_items ORDER BY addedAtEpochMs DESC")
  fun observeAll(): Flow<List<WatchlistItemEntity>>

  @Query("SELECT EXISTS(SELECT 1 FROM watchlist_items WHERE animeId = :animeId)")
  fun observeIsInWatchlist(animeId: Int): Flow<Boolean>

  @Query("SELECT * FROM watchlist_items WHERE animeId = :animeId LIMIT 1")
  suspend fun getByAnimeId(animeId: Int): WatchlistItemEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: WatchlistItemEntity)

  @Query("DELETE FROM watchlist_items WHERE animeId = :animeId")
  suspend fun deleteByAnimeId(animeId: Int)

  @Query("UPDATE watchlist_items SET notifyNewEpisodes = :enabled WHERE animeId = :animeId")
  suspend fun updateNotifyEnabled(animeId: Int, enabled: Boolean)

  // 1.0.5: library status of one row. The value is the WatchlistStatus
  // raw name; the repository maps it back, with an unknown value falling
  // back to PLANNING.
  @Query("UPDATE watchlist_items SET libraryStatus = :status WHERE animeId = :animeId")
  suspend fun updateLibraryStatus(animeId: Int, status: String)

  @Query("SELECT libraryStatus FROM watchlist_items WHERE animeId = :animeId LIMIT 1")
  fun observeLibraryStatus(animeId: Int): Flow<String?>

  @Query("UPDATE watchlist_items SET lastKnownAiredEpisode = :episode WHERE animeId = :animeId")
  suspend fun updateLastKnownEpisode(animeId: Int, episode: Int)
}
