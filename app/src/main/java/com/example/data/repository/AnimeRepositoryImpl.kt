package com.example.data.repository

import com.example.data.local.db.dao.TitleMappingDao
import com.example.data.mapper.AniListMapper
import com.example.data.remote.anilist.AniListRemoteDataSource
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.map
import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.StreamAudioType
import com.example.data.remote.streaming.StreamingFallbackResolver
import com.example.domain.model.Anime
import com.example.domain.model.PagedAnimeResult
import com.example.domain.repository.AnimeRepository

class AnimeRepositoryImpl(
  private val remoteDataSource: AniListRemoteDataSource,
  private val titleMappingDao: TitleMappingDao,
  private val streamingFallbackResolver: StreamingFallbackResolver = StreamingFallbackResolver(),
) : AnimeRepository {

  override suspend fun getTrendingAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .fetchTrendingAnime(page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun getLatestUpdatingAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .fetchLatestUpdatingAnime(page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun getTopRatedAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .fetchTopRatedAnime(page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun getAnimeByGenre(
    genre: String,
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .fetchAnimeByGenre(genre = genre, page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun getWeeklyReleaseAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .fetchWeeklyReleaseAnime(page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun getAiringAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .fetchAiringAnime(page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun getCompletedAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .fetchCompletedAnime(page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun browseAnime(
    sort: List<String>,
    status: String?,
    format: String?,
    seasonYear: Int?,
    genre: String?,
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .browseAnime(
        sort = sort,
        status = status,
        format = format,
        seasonYear = seasonYear,
        genre = genre,
        page = page,
        forceRefresh = forceRefresh,
      )
      .map(AniListMapper::toPagedDomain)

  override suspend fun searchAnime(
    query: String,
    genre: String?,
    format: String?,
    status: String?,
    seasonYear: Int?,
    sort: List<String>?,
    page: Int,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .searchAnime(
        query = query,
        genre = genre,
        format = format,
        status = status,
        seasonYear = seasonYear,
        sort = sort,
        page = page,
      )
      .map(AniListMapper::toPagedDomain)

  override suspend fun getAnimeDetails(
    animeId: Int,
    forceRefresh: Boolean,
  ): NetworkResult<Anime> =
    remoteDataSource
      .fetchAnimeDetails(animeId = animeId, forceRefresh = forceRefresh)
      .map(AniListMapper::toDomain)

  override suspend fun resolveEpisodeStreams(
    anime: Anime,
    episodeNumber: Int,
    audioType: StreamAudioType,
  ): NetworkResult<ResolvedStreamsResult> {
    val customMappings = titleMappingDao.getForAnime(anime.id)
    val candidates =
      buildList {
        customMappings.forEach { mapping ->
          mapping.preferredSourceQuery?.takeIf { it.isNotBlank() }?.let(::add)
          mapping.persianTitle.takeIf { it.isNotBlank() }?.let(::add)
          mapping.englishTitle?.takeIf { it.isNotBlank() }?.let(::add)
          mapping.romajiTitle?.takeIf { it.isNotBlank() }?.let(::add)
        }
        addAll(anime.titleCandidates)
      }.distinct()

    return streamingFallbackResolver.resolveWithFallback(
      titleCandidates = candidates,
      episodeNumber = episodeNumber,
      audioType = audioType,
    )
  }
}
