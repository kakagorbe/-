package com.example.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.db.entity.EpisodeProgressEntity
import kotlinx.coroutines.flow.Flow

/**
 * 1.0.2: per-episode playback progress (table `episode_progress`).
 * Separate from [ContinueWatchingDao]: the home screen keeps one row per
 * anime there, while this DAO serves the details screen's per-episode
 * "continue + X%" rows.
 */
@Dao
interface EpisodeProgressDao {

  @Query(
    "SELECT * FROM episode_progress WHERE animeId = :animeId " +
      "ORDER BY seasonNumber ASC, episodeNumber ASC"
  )
  fun observeForAnime(animeId: Int): Flow<List<EpisodeProgressEntity>>

  @Query(
    "SELECT * FROM episode_progress WHERE animeId = :animeId " +
      "AND seasonNumber = :seasonNumber AND episodeNumber = :episodeNumber LIMIT 1"
  )
  fun observeEpisode(
    animeId: Int,
    seasonNumber: Int,
    episodeNumber: Int,
  ): Flow<EpisodeProgressEntity?>

  /**
   * Highest (season, episode) with a saved position > 0 — i.e. up to which
   * episode the user last watched. Season orders before episode number.
   */
  @Query(
    "SELECT * FROM episode_progress WHERE animeId = :animeId AND positionMs > 0 " +
      "ORDER BY seasonNumber DESC, episodeNumber DESC LIMIT 1"
  )
  suspend fun getHighestWatchedEpisode(animeId: Int): EpisodeProgressEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(item: EpisodeProgressEntity)

  @Query("DELETE FROM episode_progress WHERE animeId = :animeId")
  suspend fun deleteByAnimeId(animeId: Int)

  @Query("DELETE FROM episode_progress")
  suspend fun clearAll()
}
