package com.example.domain.model

import androidx.annotation.StringRes
import com.example.R
import com.example.data.remote.streaming.StreamAudioType

/**
 * 1.0.5: library status of a watchlist row (AniList-style, local only —
 * there is no AniList login, so nothing syncs anywhere). Stored as
 * [raw] in `watchlist_items.libraryStatus`; unknown stored values fall
 * back to [PLANNING] so an old or mistyped row can never break the
 * mapper. New rows are added as [PLANNING].
 */
enum class WatchlistStatus(val raw: String, @StringRes val labelRes: Int) {
  WATCHING("WATCHING", R.string.library_status_watching),
  COMPLETED("COMPLETED", R.string.library_status_completed),
  PAUSED("PAUSED", R.string.library_status_paused),
  PLANNING("PLANNING", R.string.library_status_planning),
  REWATCHING("REWATCHING", R.string.library_status_rewatching);

  companion object {
    fun fromRaw(value: String?): WatchlistStatus =
      entries.firstOrNull { it.raw.equals(value, ignoreCase = true) } ?: PLANNING
  }
}

data class WatchlistAnime(
  val animeId: Int,
  val title: String,
  val romajiTitle: String,
  val englishTitle: String? = null,
  val coverImageUrl: String? = null,
  val bannerImageUrl: String? = null,
  val averageScore: Int? = null,
  val episodesCount: Int? = null,
  val format: AnimeFormat = AnimeFormat.UNKNOWN,
  val status: AnimeStatus = AnimeStatus.UNKNOWN,
  val genres: List<String> = emptyList(),
  val notifyNewEpisodes: Boolean = true,
  val lastKnownAiredEpisode: Int = 0,
  // 1.0.5: library status — NOT the AniList airing [status] above.
  val libraryStatus: WatchlistStatus = WatchlistStatus.PLANNING,
  val addedAtEpochMs: Long = System.currentTimeMillis(),
)

data class ContinueWatchingProgress(
  val animeId: Int,
  val animeTitle: String,
  val coverImageUrl: String? = null,
  val episodeNumber: Int,
  val episodeTitle: String,
  val positionMs: Long,
  val durationMs: Long,
  val lastAudioType: StreamAudioType = StreamAudioType.PERSIAN_SUB,
  val lastSourceName: String? = null,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
) {
  val progressFraction: Float
    get() =
      if (durationMs <= 0L) 0f
      else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

data class TitleMapping(
  val id: Long = 0L,
  val animeId: Int,
  val persianTitle: String,
  val englishTitle: String? = null,
  val romajiTitle: String? = null,
  val preferredSourceQuery: String? = null,
  // 1.0.11: the Filmjoo page slug for this anime, persisted at search
  // time (see TitleMappingEntity.filmjooSlug). Null for manual mappings
  // and for non-Filmjoo titles.
  val filmjooSlug: String? = null,
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
