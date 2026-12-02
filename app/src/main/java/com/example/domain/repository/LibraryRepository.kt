package com.example.domain.repository

import com.example.domain.model.Anime
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.TitleMapping
import com.example.domain.model.WatchlistAnime
import com.example.domain.model.WatchlistStatus
import kotlinx.coroutines.flow.Flow

/**
 * Playback progress of a single episode of an anime.
 *
 * 1.0.2: per-episode progress is stored separately from the home screen's
 * "continue watching" row (one row per anime). The details screen reads
 * [LibraryRepository.observeEpisodeProgress] to show "ادامه پخش + X٪" next
 * to each episode and to know up to which episode was last watched, while
 * the home screen keeps showing one row per anime from
 * [ContinueWatchingProgress]. [seasonNumber] is 1-based; it comes from the
 * streaming source at resolve time (or the season-tab position) — episode
 * numbers repeat across seasons, so the (anime, season, episode) triple is
 * the identity, never the episode number alone.
 */
data class EpisodeProgress(
  val animeId: Int,
  val seasonNumber: Int,
  val episodeNumber: Int,
  val positionMs: Long,
  val durationMs: Long,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
) {
  val progressFraction: Float
    get() =
      if (durationMs <= 0L) 0f
      else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

  /**
   * "Watched" means at least [WATCHED_THRESHOLD_PERCENT]% viewed — the
   * same cut-off the UI uses to decide whether an episode counts as
   * finished (episode tick in details, "next episode" row on home).
   * Read-time only: the stored position is never rewritten, so the
   * threshold can change without a migration. Kept here (not in the
   * DAO) for exactly that reason.
   */
  val isCompleted: Boolean
    get() =
      durationMs > 0L &&
        positionMs >= (durationMs * WATCHED_THRESHOLD_PERCENT / 100).toLong()

  companion object {
    /**
     * 1.0.5: an episode counts as "watched" once this much of it was
     * viewed, in percent. Every read-time mapping (details tick,
     * library history tick, home "next episode") must use this constant,
     * never its own literal — the player save path does not know it.
     */
    const val WATCHED_THRESHOLD_PERCENT = 85
  }
}

interface LibraryRepository {

  // Watchlist
  fun observeWatchlist(): Flow<List<WatchlistAnime>>

  fun observeIsInWatchlist(animeId: Int): Flow<Boolean>

  suspend fun toggleWatchlist(anime: Anime): Boolean

  suspend fun removeFromWatchlist(animeId: Int)

  /**
   * 1.0.5: the library status of one watchlist row (watching /
   * completed / paused / planning / rewatching). Null when the anime
   * is not in the watchlist at all.
   */
  fun observeWatchlistStatus(animeId: Int): Flow<WatchlistStatus?>

  /** 1.0.5: changes the library status of one watchlist row. No-op when the row does not exist. */
  suspend fun setWatchlistStatus(animeId: Int, status: WatchlistStatus)

  suspend fun setEpisodeNotifications(animeId: Int, enabled: Boolean)

  suspend fun updateLastKnownEpisode(animeId: Int, episode: Int)

  // Continue Watching
  fun observeContinueWatching(limit: Int = 20): Flow<List<ContinueWatchingProgress>>

  fun observeAnimeProgress(animeId: Int): Flow<ContinueWatchingProgress?>

  suspend fun saveWatchProgress(progress: ContinueWatchingProgress)

  suspend fun removeContinueWatching(animeId: Int)

  suspend fun clearContinueWatching()

  // Episode Progress (1.0.2: per-episode, shown inside the details screen)
  /** Saves (upserts) the playback position of one episode. */
  suspend fun saveEpisodeProgress(progress: EpisodeProgress)

  /** All episode progress rows of one anime, ordered by season then episode. */
  fun observeEpisodeProgress(animeId: Int): Flow<List<EpisodeProgress>>

  /** Progress of a single episode, or null when it was never played. */
  fun observeEpisodeProgress(
    animeId: Int,
    seasonNumber: Int,
    episodeNumber: Int,
  ): Flow<EpisodeProgress?>

  /**
   * The highest (season, episode) with a saved position > 0 — i.e. up to
   * which episode the user last watched. Null when nothing was watched yet.
   * "Highest" is by season first, then episode number.
   */
  suspend fun getHighestWatchedEpisode(animeId: Int): EpisodeProgress?

  /** Deletes all episode progress rows of one anime. */
  suspend fun removeEpisodeProgress(animeId: Int)

  /** Deletes every episode progress row (used by "clear history"). */
  suspend fun clearAllEpisodeProgress()

  // Title Mapping (Persian <-> English/Romaji for streaming source matching)
  fun observeAllTitleMappings(): Flow<List<TitleMapping>>

  fun observeMappingsForAnime(animeId: Int): Flow<List<TitleMapping>>

  fun searchMappingsByPersianTitle(query: String): Flow<List<TitleMapping>>

  suspend fun saveTitleMapping(mapping: TitleMapping): Long

  suspend fun deleteTitleMapping(id: Long)

  suspend fun getCombinedTitleCandidates(anime: Anime): List<String>
}
