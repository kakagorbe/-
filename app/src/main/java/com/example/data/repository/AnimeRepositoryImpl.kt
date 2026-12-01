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
import kotlinx.coroutines.flow.first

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
    season: String?,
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
        season = season,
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
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    remoteDataSource
      .searchAnime(
        query = resolvePersianQuery(query),
        genre = genre,
        format = format,
        status = status,
        seasonYear = seasonYear,
        sort = sort,
        page = page,
        forceRefresh = forceRefresh,
      )
      .map(AniListMapper::toPagedDomain)

  /**
   * M-D6: AniList cannot search Persian titles, so a query containing Persian
   * characters (U+0600–U+06FF) is first resolved through the user's own title
   * mappings to its English/Romaji title. No DAO change: searchByPersianTitle
   * returns a Flow, so the first emission is collected here. Any DAO failure or
   * no match falls back to the raw query.
   */
  private suspend fun resolvePersianQuery(query: String): String {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || trimmed.none { it in '\u0600'..'\u06FF' }) return query
    val mappings =
      runCatching { titleMappingDao.searchByPersianTitle(trimmed).first() }.getOrNull()
        .orEmpty()
    val resolved =
      mappings.firstNotNullOfOrNull { mapping ->
        mapping.englishTitle?.takeIf { it.isNotBlank() }
          ?: mapping.romajiTitle?.takeIf { it.isNotBlank() }
      }
    return resolved ?: query
  }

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
    seasonNumber: Int? = null,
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
      seasonNumber = seasonNumber,
    )
  }
}
