package com.example.data.repository

import com.example.data.local.db.dao.BrokenLinkReportDao
import com.example.data.local.db.dao.TitleMappingDao
import com.example.data.local.db.entity.BrokenLinkReportEntity
import com.example.data.mapper.AniListMapper
import com.example.data.remote.anilist.AniListRemoteDataSource
import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.map
import com.example.data.remote.streaming.FilmjooApiClient
import com.example.data.remote.streaming.FilmjooSearchResult
import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.StreamAudioType
import com.example.data.remote.streaming.StreamingFallbackResolver
import com.example.data.remote.streaming.TitleMatcher
import com.example.domain.model.Anime
import com.example.domain.model.PagedAnimeResult
import com.example.domain.repository.AnimeRepository
import kotlinx.coroutines.flow.first

class AnimeRepositoryImpl(
  private val remoteDataSource: AniListRemoteDataSource,
  private val titleMappingDao: TitleMappingDao,
  private val streamingFallbackResolver: StreamingFallbackResolver = StreamingFallbackResolver(),
  // 1.0.2: new — "broken link" reports. Wiring (MainShell.kt,
  // PlayerActivity.kt) must pass database.brokenLinkReportDao(); see NOTES.md.
  private val brokenLinkReportDao: BrokenLinkReportDao,
  // 1.0.3: Persian search fallback — Filmjoo knows Persian titles, AniList
  // does not. Null when the caller does not provide one (PlayerActivity
  // never searches); search then behaves exactly as before.
  private val filmjooApiClient: FilmjooApiClient? = null,
) : AnimeRepository {

  // 1.0.4: ids whose details were served from the Filmjoo fallback (see
  // buildFallbackDetails). Internal only — the Anime model has no fallback
  // flag yet (that needs a field on Anime itself, in domain/model/Anime.kt);
  // until that field exists this set is the record of which details came
  // from the fallback, so a later UI badge can read it via
  // isFallbackDetails(). Memory-only: nothing is persisted to disk.
  private val fallbackDetailIds = mutableSetOf<Int>()

  /** Internal only: true when this anime's details last came from the fallback. */
  internal fun isFallbackDetails(animeId: Int): Boolean =
    synchronized(fallbackDetailIds) { animeId in fallbackDetailIds }

  override suspend fun getTrendingAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    // 1.0.3: the caller's forceRefresh is honoured now. 1.0.2 hardcoded
    // true here, which also forced every SearchViewModel discover load
    // (its calls use the default false) and made the 5-min page cache
    // dead weight. Freshness on returning home is still enforced by
    // HomeViewModel.refreshOnReturn (re-fetch after 60s); pull-to-refresh
    // and section retry pass forceRefresh = true. Offline, the data
    // source still falls back to its disk cache (max 24 h).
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
    // 1.0.2: the weekly schedule must never go stale. The page cache TTL
    // was already short (5 min in memory), but the home ViewModel loads its
    // feeds once per lifetime, so a list fetched at app start could sit on
    // screen for the whole session. 1.0.3: the weekly section is therefore
    // re-fetched whenever loadHomeFeeds runs with forceRefresh = true —
    // pull-to-refresh, section retry, and returning home (after 60s) all
    // pass true; only the init load and Search discover loads may use the
    // 5-min cache. Offline, the data source still falls back to its disk
    // cache (max 24 h) instead of failing outright.
    remoteDataSource
      .fetchWeeklyReleaseAnime(page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun getAiringAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    // 1.0.3: honours forceRefresh, like the other home feeds above.
    remoteDataSource
      .fetchAiringAnime(page = page, forceRefresh = forceRefresh)
      .map(AniListMapper::toPagedDomain)

  override suspend fun getCompletedAnime(
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    // 1.0.3: honours forceRefresh, like the other home feeds above.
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
    genres: List<String>?,
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> =
    // 1.0.2: `genres` wins when both are given; a lone legacy `genre`
    // becomes a one-element list so old single-genre callers still filter.
    remoteDataSource
      .browseAnime(
        sort = sort,
        status = status,
        format = format,
        seasonYear = seasonYear,
        season = season,
        genres = genres ?: genre?.let { listOf(it) },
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
  ): NetworkResult<PagedAnimeResult> {
    val trimmedQuery = query.trim()
    val serverQuery = resolvePersianQuery(trimmedQuery)
    val result =
      remoteDataSource
        .searchAnime(
          query = serverQuery,
          genre = genre,
          format = format,
          status = status,
          seasonYear = seasonYear,
          sort = sort,
          page = page,
          forceRefresh = forceRefresh,
        )
    // 1.0.2: match against ALL titles, not just what the server's
    // SEARCH_MATCH ranking returns. AniList's `search` already matches
    // romaji / english / native / synonyms server-side (the query asks for
    // all of them), but its ranking can surface weak matches and it cannot
    // search Persian at all — so the page is re-checked client-side against
    // every title the anime has (english, romaji, native, synonyms) plus
    // the Persian titles from the user's own title mappings. A query with
    // no text (filter-only browsing) skips this entirely.
    if (trimmedQuery.isEmpty()) return result.map(AniListMapper::toPagedDomain)
    return result.map { pageData ->
      val paged = AniListMapper.toPagedDomain(pageData)
      val persianTitlesByAnime =
        runCatching { titleMappingDao.observeAll().first() }
          .getOrNull()
          .orEmpty()
          .groupBy({ it.animeId }, { it.persianTitle })
      val filtered =
        paged.items.filter { anime ->
          val persianTitles = persianTitlesByAnime[anime.id].orEmpty()
          matchesAnyTitle(anime, trimmedQuery, persianTitles) ||
            (serverQuery != trimmedQuery &&
              matchesAnyTitle(anime, serverQuery, persianTitles))
        }
      // Never turn a server hit into an empty page because of our own
      // matcher (e.g. AniList fuzzy-matched a title our normalisation
      // cannot reproduce): if everything was filtered out, keep the
      // server's page as-is.
      if (filtered.isEmpty()) paged else paged.copy(items = filtered)
    }
  }

  /**
   * 1.0.2: true when the (normalised) [query] matches any of the anime's
   * titles — english, romaji, native, synonyms (via [Anime.titleCandidates])
   * or its Persian mapping titles. Normalisation ([TitleMatcher.normalize])
   * maps Arabic letter forms to Persian ones, turns ZWNJ into a space and
   * converts Persian/Arabic-Indic digits to Latin, so «نیم‌فاصله»,
   * «ي/ك عربی» and «۱۲۳» differences do not break a match. Three ways to
   * match, strongest first: the normalised title contains the whole
   * normalised query; every query token (>= 2 chars) appears among the
   * title's tokens (word order does not matter); or fuzzy similarity >= 0.8
   * (same threshold the streaming matchers use).
   */
  private fun matchesAnyTitle(
    anime: Anime,
    query: String,
    persianTitles: List<String>,
  ): Boolean {
    val normalizedQuery = TitleMatcher.normalize(query)
    if (normalizedQuery.isBlank()) return true
    val queryTokens = normalizedQuery.split(' ').filter { it.length >= 2 }
    return (anime.titleCandidates + persianTitles).any { candidate ->
      val normalized = TitleMatcher.normalize(candidate)
      if (normalized.isBlank()) return@any false
      when {
        normalized.contains(normalizedQuery) -> true
        queryTokens.isNotEmpty() &&
          queryTokens.all { it in normalized.split(' ').toSet() } -> true
        TitleMatcher.similarity(candidate, query) >= SEARCH_MATCH_SIMILARITY -> true
        else -> false
      }
    }
  }

  /**
   * M-D6: AniList cannot search Persian titles, so a query containing Persian
   * characters (U+0600–U+06FF) is first resolved through the user's own title
   * mappings to its English/Romaji title. No DAO change: searchByPersianTitle
   * returns a Flow, so the first emission is collected here. Any DAO failure or
   * no match asks Filmjoo for the Latin title, then falls back to the raw query.
   *
   * 1.0.2: a normalised fallback was added — SQL LIKE misses matches when
   * the query and the stored title differ only by ZWNJ / Arabic letter
   * forms / Persian digits, so if LIKE finds nothing, all mappings are
   * scanned with [TitleMatcher.normalize] and the first whose normalised
   * Persian title contains the normalised query wins.
   */
  private suspend fun resolvePersianQuery(query: String): String {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || trimmed.none { it in '\u0600'..'\u06FF' }) return query
    val mappings =
      runCatching { titleMappingDao.searchByPersianTitle(trimmed).first() }.getOrNull()
        .orEmpty()
    mappings.firstNotNullOfOrNull { mapping ->
      mapping.englishTitle?.takeIf { it.isNotBlank() }
        ?: mapping.romajiTitle?.takeIf { it.isNotBlank() }
    }?.let { return it }
    val normalizedQuery = TitleMatcher.normalize(trimmed)
    val allMappings =
      runCatching { titleMappingDao.observeAll().first() }.getOrNull().orEmpty()
    return allMappings
      .firstOrNull { TitleMatcher.normalize(it.persianTitle).contains(normalizedQuery) }
      ?.let { mapping ->
        mapping.englishTitle?.takeIf { it.isNotBlank() }
          ?: mapping.romajiTitle?.takeIf { it.isNotBlank() }
      }
      // 1.0.3: no saved mapping — ask Filmjoo (it carries real Persian
      // titles) for the Latin title, then search AniList with that. A raw
      // Persian query sent to AniList always comes back empty, which is why
      // partial Persian search ("ماجراجوی") found nothing.
      ?: filmjooLatinTitle(trimmed)
      ?: query
  }

  /**
   * 1.0.3: Filmjoo search for a Persian title, returning the Latin title of
   * the first hit (or null). Never throws — search must not fail because a
   * source is unreachable.
   */
  private suspend fun filmjooLatinTitle(persianQuery: String): String? =
    runCatching {
      filmjooApiClient
        ?.search(persianQuery)
        ?.firstOrNull { it.titleEn.isNotBlank() }
        ?.titleEn
    }.getOrNull()

  override suspend fun getAnimeDetails(
    animeId: Int,
    forceRefresh: Boolean,
  ): NetworkResult<Anime> {
    val result =
      remoteDataSource
        .fetchAnimeDetails(animeId = animeId, forceRefresh = forceRefresh)
        .map(AniListMapper::toDomain)
    // 1.0.4: metadata fallback. When AniList fails with a network/timeout
    // error, details are rebuilt from the Filmjoo search API instead of
    // failing the whole details screen. The data source already falls back
    // to its stale disk cache for the same failures, so this only runs
    // when there is no cached details either. Any other failure (404,
    // unknown id, GraphQL/parse error, rate limit, server error) is
    // returned as-is — the fallback must never mask "this anime does not
    // exist". The normal path is untouched when AniList answers.
    if (result is NetworkResult.Error && isNetworkFailure(result.failure)) {
      val fallback = buildFallbackDetails(animeId)
      if (fallback != null) return NetworkResult.Success(fallback)
    }
    return result
  }

  /**
   * 1.0.4: builds fallback details for [animeId] from the Filmjoo search
   * API (titleFa/titleEn/poster/rating/synopsis — the API's own fields).
   * Only the user's own saved title mappings know this id's titles
   * (AniList just failed, so there is nothing else to search with), so
   * without a mapping for this anime there is no fallback and null is
   * returned. The best-matching search hit wins, scored with the same
   * thresholds the streaming matchers use ([TitleMatcher.findBestMatch]:
   * similarity >= 0.80, token similarity >= 0.5, shared token >= 3
   * chars). The episode list stays empty — episode counts are not in
   * the search response and episode numbers are never invented; the
   * episode list still comes from the streaming resolve path at tap
   * time, and the details screen already shows its empty-episodes card
   * for an empty list. Never throws: any failure here returns null and
   * the caller returns the original AniList error.
   */
  private suspend fun buildFallbackDetails(animeId: Int): Anime? {
    val client = filmjooApiClient ?: return null
    val candidates =
      runCatching { titleMappingDao.getForAnime(animeId) }
        .getOrNull()
        .orEmpty()
        .flatMap { mapping ->
          listOfNotNull(
            mapping.preferredSourceQuery?.takeIf { it.isNotBlank() },
            mapping.persianTitle.takeIf { it.isNotBlank() },
            mapping.englishTitle?.takeIf { it.isNotBlank() },
            mapping.romajiTitle?.takeIf { it.isNotBlank() },
          )
        }
        .distinct()
    if (candidates.isEmpty()) return null
    // Plain mutable list (not buildList): search() is suspend and the
    // buildList builder lambda is not.
    val hits = mutableListOf<FilmjooSearchResult>()
    for (candidate in candidates) {
      val found = runCatching { client.search(candidate) }.getOrNull().orEmpty()
      hits.addAll(found)
    }
    val distinctHits = hits.distinctBy { it.slug }
    var bestHit: FilmjooSearchResult? = null
    var bestScore = 0.0
    for (hit in distinctHits) {
      val scrapedTitles =
        listOf(hit.titleFa, hit.titleEn).filter { it.isNotBlank() }
      if (scrapedTitles.isEmpty()) continue
      val match = TitleMatcher.findBestMatch(candidates, scrapedTitles) ?: continue
      if (match.score > bestScore) {
        bestScore = match.score
        bestHit = hit
      }
    }
    val hit = bestHit ?: return null
    val titleEn = hit.titleEn.takeIf { it.isNotBlank() }
    val titleFa = hit.titleFa.takeIf { it.isNotBlank() }
    val displayTitle = titleEn ?: titleFa ?: return null
    val fallback =
      Anime(
        id = animeId,
        // romajiTitle is non-null, so the best available title stands in
        // when there is no Latin title (Persian-only hit).
        romajiTitle = displayTitle,
        englishTitle = titleEn,
        nativeTitle = null,
        displayTitle = displayTitle,
        // The search API's MAL rating (0-10) on the AniList 0-100 scale.
        averageScore =
          hit.ratingMal?.let { (it * 10).toInt().coerceIn(0, 100) },
        description = hit.synopsis,
        coverImageUrl = hit.posterUrl,
      )
    synchronized(fallbackDetailIds) { fallbackDetailIds += animeId }
    return fallback
  }

  /** 1.0.4: only network/timeout failures may trigger the metadata fallback. */
  private fun isNetworkFailure(failure: NetworkFailure): Boolean =
    failure is NetworkFailure.NoInternet || failure is NetworkFailure.Timeout

  override suspend fun resolveEpisodeStreams(
    anime: Anime,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int?,
  ): NetworkResult<ResolvedStreamsResult> {
    // 1.0.2: dub removed — the audioType argument is accepted for binary
    // compatibility with existing callers and ignored; only Persian-subtitled
    // links are ever resolved (see StreamingFallbackResolver).
    return streamingFallbackResolver.resolveWithFallback(
      titleCandidates = titleCandidatesFor(anime),
      episodeNumber = episodeNumber,
      audioType = StreamAudioType.PERSIAN_SUB,
      seasonNumber = seasonNumber,
    )
  }

  override suspend fun isPlayableInSources(anime: Anime): Boolean {
    // 1.0.4: no-network stub. Home no longer probes playability (see
    // HomeViewModel/HomeScreen): lists show metadata as-is and playability
    // is decided only by resolving at tap time, so this probe — up to 4
    // network calls per anime — has no callers left. The override stays
    // only because AnimeRepository declares it; it always answers `true`
    // (visible) and never touches the network. Delete it together with
    // the interface method when the interface is next touched.
    return true
  }

  override suspend fun reportBrokenLink(
    animeId: Int,
    animeTitle: String,
    seasonNumber: Int?,
    episodeNumber: Int,
    sourceName: String?,
    streamUrl: String?,
  ) {
    // 1.0.2: local-only insert. There is no server receiving these reports
    // (yet) — the row just waits on the device for a future sync/export.
    brokenLinkReportDao.insert(
      BrokenLinkReportEntity(
        animeId = animeId,
        animeTitle = animeTitle,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        sourceName = sourceName,
        streamUrl = streamUrl,
      )
    )
  }

  /**
   * Title candidates for source matching: the user's own mappings first
   * (preferred query, Persian, English, Romaji), then the anime's AniList
   * titles (english, romaji, native, synonyms). Used by episode resolve,
   * so resolve and the details fallback agree on what "this anime" means
   * to the sources.
   */
  private suspend fun titleCandidatesFor(anime: Anime): List<String> {
    val customMappings =
      runCatching { titleMappingDao.getForAnime(anime.id) }.getOrNull().orEmpty()
    return buildList {
      customMappings.forEach { mapping ->
        mapping.preferredSourceQuery?.takeIf { it.isNotBlank() }?.let(::add)
        mapping.persianTitle.takeIf { it.isNotBlank() }?.let(::add)
        mapping.englishTitle?.takeIf { it.isNotBlank() }?.let(::add)
        mapping.romajiTitle?.takeIf { it.isNotBlank() }?.let(::add)
      }
      addAll(anime.titleCandidates)
    }.distinct()
  }

  private companion object {
    const val SEARCH_MATCH_SIMILARITY = 0.80
  }
}
