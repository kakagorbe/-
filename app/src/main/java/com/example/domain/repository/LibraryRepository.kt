package com.example.domain.repository

import com.example.domain.model.Anime
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.TitleMapping
import com.example.domain.model.WatchlistAnime
import kotlinx.coroutines.flow.Flow

interface LibraryRepository {

  // Watchlist
  fun observeWatchlist(): Flow<List<WatchlistAnime>>

  fun observeIsInWatchlist(animeId: Int): Flow<Boolean>

  suspend fun toggleWatchlist(anime: Anime): Boolean

  suspend fun removeFromWatchlist(animeId: Int)

  suspend fun setEpisodeNotifications(animeId: Int, enabled: Boolean)

  suspend fun updateLastKnownEpisode(animeId: Int, episode: Int)

  // Continue Watching
  fun observeContinueWatching(limit: Int = 20): Flow<List<ContinueWatchingProgress>>

  fun observeAnimeProgress(animeId: Int): Flow<ContinueWatchingProgress?>

  suspend fun saveWatchProgress(progress: ContinueWatchingProgress)

  suspend fun removeContinueWatching(animeId: Int)

  suspend fun clearContinueWatching()

  // Title Mapping (Persian <-> English/Romaji for streaming source matching)
  fun observeAllTitleMappings(): Flow<List<TitleMapping>>

  fun observeMappingsForAnime(animeId: Int): Flow<List<TitleMapping>>

  fun searchMappingsByPersianTitle(query: String): Flow<List<TitleMapping>>

  suspend fun saveTitleMapping(mapping: TitleMapping): Long

  suspend fun deleteTitleMapping(id: Long)

  suspend fun getCombinedTitleCandidates(anime: Anime): List<String>
}
