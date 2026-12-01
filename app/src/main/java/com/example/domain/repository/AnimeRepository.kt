package com.example.domain.repository

import com.example.data.remote.common.NetworkResult
import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.StreamAudioType
import com.example.domain.model.Anime
import com.example.domain.model.PagedAnimeResult

interface AnimeRepository {

  suspend fun getTrendingAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getLatestUpdatingAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getTopRatedAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getAnimeByGenre(
    genre: String,
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getWeeklyReleaseAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getAiringAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getCompletedAnime(
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun browseAnime(
    sort: List<String> = listOf("POPULARITY_DESC"),
    status: String? = null,
    format: String? = null,
    seasonYear: Int? = null,
    season: String? = null,
    genre: String? = null,
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun searchAnime(
    query: String,
    genre: String? = null,
    format: String? = null,
    status: String? = null,
    seasonYear: Int? = null,
    sort: List<String>? = null,
    page: Int = 1,
    forceRefresh: Boolean = false,
  ): NetworkResult<PagedAnimeResult>

  suspend fun getAnimeDetails(
    animeId: Int,
    forceRefresh: Boolean = false,
  ): NetworkResult<Anime>

  suspend fun resolveEpisodeStreams(
    anime: Anime,
    episodeNumber: Int,
    audioType: StreamAudioType,
    // 1-based position of this anime among its season chain (AniList
    // relations), when the caller knows it — sources with per-season
    // catalogues (Bolbol Jan) filter on it. Null means "unknown".
    seasonNumber: Int? = null,
  ): NetworkResult<ResolvedStreamsResult>
}
