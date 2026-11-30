package com.example.data.mapper

import com.example.data.local.db.entity.ContinueWatchingItemEntity
import com.example.data.local.db.entity.TitleMappingEntity
import com.example.data.local.db.entity.WatchlistItemEntity
import com.example.data.remote.streaming.StreamAudioType
import com.example.domain.model.Anime
import com.example.domain.model.AnimeFormat
import com.example.domain.model.AnimeStatus
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.TitleMapping
import com.example.domain.model.WatchlistAnime

object LibraryMapper {

  fun WatchlistItemEntity.toDomain(): WatchlistAnime =
    WatchlistAnime(
      animeId = animeId,
      title = title,
      romajiTitle = romajiTitle,
      englishTitle = englishTitle,
      coverImageUrl = coverImageUrl,
      bannerImageUrl = bannerImageUrl,
      averageScore = averageScore,
      episodesCount = episodesCount,
      format = AnimeFormat.fromRaw(format),
      status = AnimeStatus.fromRaw(status),
      genres = genresCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() },
      notifyNewEpisodes = notifyNewEpisodes,
      lastKnownAiredEpisode = lastKnownAiredEpisode,
      addedAtEpochMs = addedAtEpochMs,
    )

  fun Anime.toWatchlistEntity(notifyNewEpisodes: Boolean = true): WatchlistItemEntity {
    val knownAired =
      nextAiringEpisode?.let { (it.episode - 1).coerceAtLeast(0) }
        ?: episodes.count { it.isAired }
    return WatchlistItemEntity(
      animeId = id,
      title = displayTitle,
      romajiTitle = romajiTitle,
      englishTitle = englishTitle,
      coverImageUrl = coverImageUrl,
      bannerImageUrl = bannerImageUrl,
      averageScore = averageScore,
      episodesCount = episodesCount,
      format = format.raw,
      status = status.raw,
      genresCsv = genres.joinToString(","),
      notifyNewEpisodes = notifyNewEpisodes,
      lastKnownAiredEpisode = knownAired,
    )
  }

  fun ContinueWatchingItemEntity.toDomain(): ContinueWatchingProgress =
    ContinueWatchingProgress(
      animeId = animeId,
      animeTitle = animeTitle,
      coverImageUrl = coverImageUrl,
      episodeNumber = episodeNumber,
      episodeTitle = episodeTitle,
      positionMs = positionMs,
      durationMs = durationMs,
      lastAudioType =
        StreamAudioType.entries.firstOrNull { it.name == lastAudioType }
          ?: StreamAudioType.PERSIAN_SUB,
      lastSourceName = lastSourceName,
      updatedAtEpochMs = updatedAtEpochMs,
    )

  fun ContinueWatchingProgress.toEntity(): ContinueWatchingItemEntity =
    ContinueWatchingItemEntity(
      animeId = animeId,
      animeTitle = animeTitle,
      coverImageUrl = coverImageUrl,
      episodeNumber = episodeNumber,
      episodeTitle = episodeTitle,
      positionMs = positionMs,
      durationMs = durationMs,
      lastAudioType = lastAudioType.name,
      lastSourceName = lastSourceName,
      updatedAtEpochMs = updatedAtEpochMs,
    )

  fun TitleMappingEntity.toDomain(): TitleMapping =
    TitleMapping(
      id = id,
      animeId = animeId,
      persianTitle = persianTitle,
      englishTitle = englishTitle,
      romajiTitle = romajiTitle,
      preferredSourceQuery = preferredSourceQuery,
      updatedAtEpochMs = updatedAtEpochMs,
    )

  fun TitleMapping.toEntity(): TitleMappingEntity =
    TitleMappingEntity(
      id = id,
      animeId = animeId,
      persianTitle = persianTitle,
      englishTitle = englishTitle,
      romajiTitle = romajiTitle,
      preferredSourceQuery = preferredSourceQuery,
      updatedAtEpochMs = updatedAtEpochMs,
    )
}
