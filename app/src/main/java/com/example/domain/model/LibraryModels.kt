package com.example.domain.model

import com.example.data.remote.streaming.StreamAudioType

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
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
