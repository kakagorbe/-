package com.example.data.repository

import com.example.data.local.db.dao.BrokenLinkReportDao
import com.example.data.local.db.dao.ContinueWatchingDao
import com.example.data.local.db.dao.TitleMappingDao
import com.example.data.local.db.dao.WatchlistDao
import com.example.data.local.db.entity.BrokenLinkReportEntity
import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.streaming.AnimexApiClient
import com.example.data.remote.streaming.AnimexHome
import com.example.data.remote.streaming.AnimexHomeItem
import com.example.data.remote.streaming.AnimexItemsPage
import com.example.data.remote.streaming.AnimexAiring
import com.example.data.remote.streaming.AnimexItemsSort
import com.example.data.remote.streaming.BolbolJanClient
import com.example.data.remote.streaming.FilmjooApiClient
import com.example.data.remote.streaming.FilmjooSearchResult
import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.SourceIds
import com.example.data.remote.streaming.StreamAudioType
import com.example.data.remote.streaming.StreamingFallbackResolver
import com.example.data.remote.streaming.StreamingSource
import com.example.data.remote.streaming.TitleNormalizer
import com.example.data.remote.streaming.toDomainAnime
import com.example.domain.model.Anime
import com.example.domain.model.AnimeTrailer
import com.example.domain.model.Episode
import com.example.domain.model.PagedAnimeResult
import com.example.domain.repository.AnimeRepository
import com.example.domain.repository.AnimeRepository.SourceHomeFeeds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

class AnimeRepositoryImpl(
  private val titleMappingDao: TitleMappingDao,
  private val streamingFallbackResolver: StreamingFallbackResolver = StreamingFallbackResolver(),
  // 1.0.2: new — "broken link" reports. Wiring (MainShell.kt,
  // PlayerActivity.kt) must pass database.brokenLinkReportDao(); see NOTES.md.
  private val brokenLinkReportDao: BrokenLinkReportDao,
  // 1.0.3: Filmjoo knows Persian titles. Null when the caller does not
  // provide one; search/details then degrade (search returns an error
  // when no source client is wired at all).
  private val filmjooApiClient: FilmjooApiClient? = null,
  // 1.0.5 (group F): multi-source search. Same nullable-optional pattern
  // as filmjooApiClient above: MainShell passes the real clients and
  // search merges them; without them search is source-less.
  private val animexApiClient: AnimexApiClient? = null,
  private val bolbolJanClient: BolbolJanClient? = null,
  // 1.0.10: legacy (positive-id) details look up the title from the
  // watchlist / history row (see [legacyDetails]). Null when the caller
  // does not provide one; legacy details then fall back to title
  // mappings only, and to NotFound when there is no title anywhere.
  private val watchlistDao: WatchlistDao? = null,
  private val continueWatchingDao: ContinueWatchingDao? = null,
) : AnimeRepository {

  // 1.0.10: in-memory cache of the last successful home feeds (5 min).
  // Only full results are cached — a failed section stays empty until a
  // forceRefresh (pull-to-refresh / section retry) re-fetches.
  private var cachedHomeFeeds: SourceHomeFeeds? = null
  private var cachedHomeFeedsAtMs: Long = 0L

  // 1.0.10: Filmjoo search hits by mediaId, so [filmjooDetails] can build
  // metadata for a Filmjoo id without re-searching. The episodes API
  // carries no title and the media page needs the slug, so without a
  // cached hit (or a saved title mapping) a Filmjoo title cannot be
  // recovered from the mediaId alone — see [filmjooDetails]. Bounded:
  // the cache is cleared once it grows past the cap.
  private val filmjooHitCache = mutableMapOf<Int, FilmjooSearchResult>()

  override suspend fun getSourceHomeFeeds(
    forceRefresh: Boolean,
  ): NetworkResult<SourceHomeFeeds> {
    if (!forceRefresh) {
      val cached = cachedHomeFeeds
      if (
        cached != null &&
          System.currentTimeMillis() - cachedHomeFeedsAtMs < HOME_FEEDS_CACHE_TTL_MS
      ) {
        return NetworkResult.Success(cached)
      }
    }
    val client = animexApiClient
      ?: return NetworkResult.Error(
        NetworkFailure.SourceUnavailable("منبع پخش در دسترس نیست.")
      )
    // All five fetches run in parallel and fail independently: one dead
    // section must not fail the home screen. The whole call fails only
    // when ALL sections fail.
    val sections = coroutineScope {
      val homeDeferred = async { safeSection { client.fetchHome() } }
      val topRatedDeferred =
        async {
          safeSection {
            client.fetchItemsPage(
              sort = AnimexItemsSort.RATING,
              airing = null,
              genre = null,
              year = null,
              page = 1,
            )
          }
        }
      val scheduleDeferred = async { safeSection { client.fetchSchedule() } }
      val airingDeferred =
        async {
          safeSection {
            client.fetchItemsPage(
              sort = AnimexItemsSort.LATEST,
              airing = AnimexAiring.AIRING,
              genre = null,
              year = null,
              page = 1,
            )
          }
        }
      val completedDeferred =
        async {
          safeSection {
            client.fetchItemsPage(
              sort = AnimexItemsSort.LATEST,
              airing = AnimexAiring.ENDED,
              genre = null,
              year = null,
              page = 1,
            )
          }
        }
      HomeSectionResults(
        home = homeDeferred.await(),
        topRated = topRatedDeferred.await(),
        schedule = scheduleDeferred.await(),
        airing = airingDeferred.await(),
        completed = completedDeferred.await(),
      )
    }
    val results =
      listOf(
        sections.home,
        sections.topRated,
        sections.schedule,
        sections.airing,
        sections.completed,
      )
    if (results.none { it is NetworkResult.Success }) {
      val firstError = results.firstOrNull { it is NetworkResult.Error } as? NetworkResult.Error
      return firstError
        ?: NetworkResult.Error(
          NetworkFailure.SourceUnavailable("منبع پخش در دسترس نیست.")
        )
    }
    val home =
      when (val result = sections.home) {
        is NetworkResult.Success -> result.data
        is NetworkResult.Error -> null
      }
    val topRatedItems =
      when (val result = sections.topRated) {
        is NetworkResult.Success -> result.data.items
        is NetworkResult.Error -> emptyList()
      }
    val weeklyItems =
      when (val result = sections.schedule) {
        is NetworkResult.Success -> result.data.distinctBy { it.id }
        is NetworkResult.Error -> emptyList()
      }
    val airingItems =
      when (val result = sections.airing) {
        is NetworkResult.Success -> result.data.items
        is NetworkResult.Error -> emptyList()
      }
    val completedItems =
      when (val result = sections.completed) {
        is NetworkResult.Success -> result.data.items
        is NetworkResult.Error -> emptyList()
      }
    val feeds =
      SourceHomeFeeds(
        trending = home?.popularWeek.orEmpty().map { it.toDomainAnime() },
        latest = home?.latestEpisodes.orEmpty().map { it.toDomainAnime() },
        topRated = topRatedItems.map { it.toDomainAnime() },
        weekly = weeklyItems.map { it.toDomainAnime() },
        airing = airingItems.map { it.toDomainAnime() },
        completed = completedItems.map { it.toDomainAnime() },
        featured = home?.featured.orEmpty().map { it.toDomainAnime() },
      )
    cachedHomeFeeds = feeds
    cachedHomeFeedsAtMs = System.currentTimeMillis()
    return NetworkResult.Success(feeds)
  }

  /**
   * One home section, failure-isolated: a rogue throw from a client
   * becomes that section's error (empty list) instead of failing the
   * whole home call. Parent cancellation still propagates.
   */
  private suspend fun <T> safeSection(block: suspend () -> NetworkResult<T>): NetworkResult<T> =
    try {
      block()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(NetworkFailure.Unknown(e))
    }

  /** The five parallel home-section fetches (see [getSourceHomeFeeds]). */
  private data class HomeSectionResults(
    val home: NetworkResult<AnimexHome>,
    val topRated: NetworkResult<AnimexItemsPage>,
    val schedule: NetworkResult<List<AnimexHomeItem>>,
    val airing: NetworkResult<AnimexItemsPage>,
    val completed: NetworkResult<AnimexItemsPage>,
  )

  override suspend fun browseAnime(
    sort: List<String>,
    status: String?,
    format: String?,
    seasonYear: Int?,
    season: String?,
    genre: String?,
    genres: List<String>?,
    genreNotIn: List<String>?,
    page: Int,
    forceRefresh: Boolean,
  ): NetworkResult<PagedAnimeResult> {
    // 1.0.10: Animex `/items`. `format`, `season` and `genreNotIn` have
    // NO source equivalent and are ignored server-side — the Browse UI
    // hides the format + season chips rather than faking them (see
    // DESIGN.md §2). `forceRefresh` is accepted for signature
    // compatibility; browse is fetched fresh on every call (no page
    // cache in the repository).
    val client = animexApiClient
      ?: return NetworkResult.Error(
        NetworkFailure.SourceUnavailable("منبع پخش در دسترس نیست.")
      )
    // Animex has no popularity/trending sort: SCORE_DESC /
    // POPULARITY_DESC -> rating, START_DATE_DESC / TRENDING_DESC ->
    // latest (the closest server sorts). An unknown sort value falls
    // back to latest rather than failing the browse.
    val animexSort =
      when (sort.firstOrNull()) {
        "SCORE_DESC", "POPULARITY_DESC" -> AnimexItemsSort.RATING
        else -> AnimexItemsSort.LATEST
      }
    val airing =
      when (status) {
        "RELEASING" -> AnimexAiring.AIRING
        "FINISHED" -> AnimexAiring.ENDED
        else -> null
      }
    // Only the FIRST genre reaches the server (`genre=` takes one
    // Persian genre); extra genres are ignored server-side.
    val genreFilter =
      genres?.firstOrNull { it.isNotBlank() } ?: genre?.takeIf { it.isNotBlank() }
    return when (
      val result =
        client.fetchItemsPage(
          sort = animexSort,
          airing = airing,
          genre = genreFilter,
          year = seasonYear,
          page = page,
        )
    ) {
      is NetworkResult.Success ->
        NetworkResult.Success(
          PagedAnimeResult(
            items = result.data.items.map { it.toDomainAnime() },
            currentPage = page,
            lastPage = result.data.totalPages,
            hasNextPage = result.data.hasNextPage,
          )
        )
      is NetworkResult.Error -> result
    }
  }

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
    // Sources cannot search without a query text; filter-only browsing
    // is browseAnime's job. An empty query is an empty page, not an
    // error — the caller asked for nothing.
    if (trimmedQuery.isEmpty()) {
      return NetworkResult.Success(
        PagedAnimeResult(
          items = emptyList(),
          currentPage = page,
          lastPage = page,
          hasNextPage = false,
        )
      )
    }
    if (filmjooApiClient == null && animexApiClient == null && bolbolJanClient == null) {
      return NetworkResult.Error(
        NetworkFailure.SourceUnavailable("منبع پخش در دسترس نیست.")
      )
    }
    // 1.0.6: each source is time-boxed — without a cap, a stuck source
    // (Bolbol Jan's first call downloads + parses a 28 MB index) held
    // the whole search up to the client's 60 s call timeout. A timeout
    // counts exactly like any other failure: "that source contributed
    // nothing" (null below).
    val (filmjooHits, animexHits, bolbolHits) = coroutineScope {
      val filmjoo =
        async {
          withTimeoutOrNull(SOURCE_SEARCH_TIMEOUT_MS) { searchFilmjoo(trimmedQuery) }
        }
      val animex =
        async {
          withTimeoutOrNull(SOURCE_SEARCH_TIMEOUT_MS) { searchAnimex(trimmedQuery) }
        }
      val bolbol =
        async {
          // Bolbol Jan's first search downloads the 28 MB index, so it
          // gets the longer cap; later searches hit the disk cache.
          withTimeoutOrNull(BOLBOL_SEARCH_TIMEOUT_MS) { searchBolbol(trimmedQuery) }
        }
      Triple(filmjoo.await(), animex.await(), bolbol.await())
    }
    if (filmjooHits == null && animexHits == null && bolbolHits == null) {
      return NetworkResult.Error(
        NetworkFailure.SourceUnavailable("منبع پخش در دسترس نیست.")
      )
    }
    // Canonical order is the priority order: Filmjoo first, then Animex,
    // then Bolbol Jan (see mergeSearchHits).
    val merged =
      mergeSearchHits(
        filmjooHits.orEmpty(),
        animexHits.orEmpty(),
        bolbolHits.orEmpty(),
      )
    // Client-side filters, applied only where the hit carries the field:
    // search hits carry no genres and no airing status (the search models
    // have neither field), so `genre` and `status` cannot apply here and
    // are ignored; `format` and `sort` have no source equivalent and are
    // ignored too. Only `seasonYear` applies — to Animex hits, which
    // carry a year; Filmjoo/Bolbol hits carry none and pass through.
    val filtered =
      if (seasonYear == null) {
        merged
      } else {
        merged.filter { anime ->
          val kind = SourceIds.kindOf(anime.id)
          kind != SourceIds.SourceKind.ANIMEX || anime.seasonYear == seasonYear
        }
      }
    // Page > 1 repeats the same merge (sources are cheap; dedupe within
    // the page only). hasNextPage stays false: there is no server
    // pagination to advance — a second page would return the same hits.
    return NetworkResult.Success(
      PagedAnimeResult(
        items = filtered,
        currentPage = page,
        lastPage = page,
        hasNextPage = false,
      )
    )
  }

  /**
   * 1.0.10: multi-source search merge. The three sources are searched in
   * parallel by the caller and their hits are merged into ONE list,
   * deduped by normalized title ([TitleNormalizer.isDuplicate]) — never
   * grouped source-by-source and with no source name anywhere in the
   * result. Priority Filmjoo > Animex > Bolbol Jan: the first source's
   * hit is the canonical entry and the losers' titles join its synonyms.
   *
   * Never throws (except parent cancellation, which propagates): every
   * source failure degrades to "that source contributed nothing" (null).
   */
  private fun mergeSearchHits(vararg sourcesInPriorityOrder: List<Anime>): List<Anime> {
    val canonical = mutableListOf<Anime>()
    for (hit in sourcesInPriorityOrder.flatMap { it }) {
      val existingIndex =
        canonical.indexOfFirst { kept ->
          kept.titleCandidates.any { keptTitle ->
            hit.titleCandidates.any { hitTitle ->
              TitleNormalizer.isDuplicate(keptTitle, hitTitle)
            }
          }
        }
      if (existingIndex >= 0) {
        val kept = canonical[existingIndex]
        val mergedSynonyms =
          (kept.synonyms + hit.titleCandidates)
            .distinct()
            .filter { it.isNotBlank() }
            .filter { it != kept.romajiTitle && it != kept.englishTitle && it != kept.displayTitle }
        canonical[existingIndex] = kept.copy(synonyms = mergedSynonyms)
      } else {
        canonical.add(hit)
      }
    }
    return canonical
  }

  /**
   * Filmjoo search: every hit needs its mediaId (details cannot open
   * without it), fetched per hit in parallel with a short timeout; hits
   * without a mediaId are dropped. Null = the source failed (search or
   * every mediaId fetch failed); an empty list = the source answered
   * with no hits.
   */
  private suspend fun searchFilmjoo(query: String): List<Anime>? {
    val client = filmjooApiClient ?: return null
    val hits =
      try {
        client.search(query)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        return null
      }.take(MAX_SEARCH_HITS_PER_SOURCE)
    if (hits.isEmpty()) return emptyList()
    return coroutineScope {
      hits
        .map { hit ->
          async {
            val mediaId =
              withTimeoutOrNull(FILMJO0_MEDIA_ID_TIMEOUT_MS) {
                try {
                  client.fetchMediaId(hit.slug)
                } catch (e: CancellationException) {
                  throw e
                } catch (_: Exception) {
                  null
                }
              } ?: return@async null
            synchronized(filmjooHitCache) {
              if (filmjooHitCache.size >= MAX_FILMJO0_CACHED_HITS) filmjooHitCache.clear()
              filmjooHitCache[mediaId] = hit
            }
            filmjooSearchResultToAnime(hit, mediaId)
          }
        }
        .awaitAll()
        .filterNotNull()
    }
  }

  /** Animex search: hits already carry their item id — no extra fetch. */
  private suspend fun searchAnimex(query: String): List<Anime>? {
    val client = animexApiClient ?: return null
    val hits =
      try {
        client.search(query)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        return null
      }.take(MAX_SEARCH_HITS_PER_SOURCE)
    return hits.map { result ->
      val display = result.titleFa.takeIf { it.isNotBlank() } ?: result.title
      Anime(
        id = SourceIds.animexDomainId(result.id),
        romajiTitle = result.title,
        englishTitle = result.title.takeIf { it.isNotBlank() },
        displayTitle = display,
        synonyms = listOf(result.titleFa).filter { it.isNotBlank() && it != result.title },
        // The search model carries no genres and no airing status
        // (sub_status is the subtitle status, not airing) — both stay
        // unknown rather than guessed.
        episodesCount = result.episodesAired,
        seasonYear = result.year,
        coverImageUrl = result.poster,
      )
    }
  }

  /** Bolbol Jan search over the downloaded index (best-match first). */
  private suspend fun searchBolbol(query: String): List<Anime>? {
    val client = bolbolJanClient ?: return null
    val hits =
      try {
        client.searchIndex(query)
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        return null
      }.take(MAX_SEARCH_HITS_PER_SOURCE)
    return hits.mapNotNull { entry ->
      // postId is a Long in the index; the id scheme only fits post ids
      // below 1_000_000 — anything larger cannot be encoded and is
      // dropped rather than truncated into a colliding id.
      val postId = entry.postId
      if (postId < 1 || postId > 999_999) return@mapNotNull null
      val display = entry.faTitle.takeIf { it.isNotBlank() } ?: entry.title
      Anime(
        id = SourceIds.bolbolDomainId(postId.toInt()),
        romajiTitle = entry.title.takeIf { it.isNotBlank() } ?: display,
        englishTitle = entry.title.takeIf { it.isNotBlank() },
        displayTitle = display,
        synonyms =
          listOf(entry.faTitle, entry.normalizedTitle)
            .filter { it.isNotBlank() && it != entry.title && it != display },
        // The index entry carries no poster and no year (the JSON has
        // them, but BolbolIndexEntry does not parse them) — both stay
        // null rather than guessed.
      )
    }
  }

  /** Maps one Filmjoo search hit to a domain [Anime] with its source id. */
  private fun filmjooSearchResultToAnime(
    hit: FilmjooSearchResult,
    mediaId: Int,
  ): Anime {
    val display = hit.titleFa.takeIf { it.isNotBlank() } ?: hit.titleEn
    return Anime(
      id = SourceIds.filmjooDomainId(mediaId),
      romajiTitle = hit.titleEn.takeIf { it.isNotBlank() } ?: display,
      englishTitle = hit.titleEn.takeIf { it.isNotBlank() },
      displayTitle = display,
      synonyms = listOf(hit.titleFa).filter { it.isNotBlank() && it != hit.titleEn },
      description = hit.synopsis,
      // 1.0.6 (#8): a missing rating_mal stays null (unknown) — the
      // client parses it with a presence check, and this mapping
      // preserves the null instead of turning it into a 0 score.
      averageScore = hit.ratingMal?.let { (it * 10).toInt().coerceIn(0, 100) },
      // The search model carries no year, genres or airing status —
      // all stay unknown rather than guessed.
      coverImageUrl = hit.posterUrl,
    )
  }

  override suspend fun getAnimeDetails(
    animeId: Int,
    forceRefresh: Boolean,
  ): NetworkResult<Anime> {
    // 1.0.10: dispatch on the id's source. `forceRefresh` is accepted
    // for signature compatibility; details are fetched fresh on every
    // call (no per-item cache in the repository).
    return when (SourceIds.kindOf(animeId)) {
      SourceIds.SourceKind.FILMJOO -> filmjooDetails(animeId)
      SourceIds.SourceKind.ANIMEX ->
        animexDetails(
          SourceIds.animexId(animeId)
            ?: return NetworkResult.Error(NetworkFailure.NotFound())
        )
      SourceIds.SourceKind.BOLBOL_JAN -> bolbolDetails(animeId)
      SourceIds.SourceKind.LEGACY_ANILIST -> legacyDetails(animeId)
      null -> NetworkResult.Error(NetworkFailure.NotFound())
    }
  }

  /**
   * 1.0.10: Filmjoo details. Metadata comes from a fresh Filmjoo search
   * hit (title/poster/synopsis/rating) and episodes from the episodes
   * API. The hit is taken from the in-memory search cache when the
   * details call follows a search; otherwise the title is recovered
   * from the user's own title mappings and re-searched (verified by
   * mediaId). When neither yields a hit, NotFound is returned — the
   * episodes API carries no title and the media page needs the slug, so
   * a title cannot be recovered from the mediaId alone and none is
   * invented.
   */
  private suspend fun filmjooDetails(domainId: Int): NetworkResult<Anime> {
    val client = filmjooApiClient
      ?: return NetworkResult.Error(
        NetworkFailure.SourceUnavailable("منبع پخش در دسترس نیست.")
      )
    val mediaId = SourceIds.filmjooMediaId(domainId)
      ?: return NetworkResult.Error(NetworkFailure.NotFound())
    val hit =
      synchronized(filmjooHitCache) { filmjooHitCache[mediaId] }
        ?: findFilmjooHitForMediaId(client, domainId, mediaId)
        ?: return NetworkResult.Error(NetworkFailure.NotFound())
    val anime = filmjooSearchResultToAnime(hit, mediaId)
    val episodes = fetchFilmjooAllEpisodes(client, mediaId, domainId)
    return NetworkResult.Success(
      anime.copy(
        episodes = episodes,
        episodesCount = episodes.size.takeIf { it > 0 },
      )
    )
  }

  /**
   * Recovers a Filmjoo search hit for [mediaId] by searching the user's
   * saved titles for this anime and keeping the first hit whose mediaId
   * matches. Null when there is no saved title or no hit matches. The
   * whole recovery is time-boxed — it is best-effort, and a slow source
   * must not hold the details screen.
   */
  private suspend fun findFilmjooHitForMediaId(
    client: FilmjooApiClient,
    domainId: Int,
    mediaId: Int,
  ): FilmjooSearchResult? =
    withTimeoutOrNull(FILMJO0_DETAILS_SEARCH_TIMEOUT_MS) {
      val candidates =
        runCatching { titleMappingDao.getForAnime(domainId) }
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
          .take(MAX_FILMJO0_TITLE_CANDIDATES)
      for (candidate in candidates) {
        val hits =
          try {
            client.search(candidate)
          } catch (e: CancellationException) {
            throw e
          } catch (_: Exception) {
            continue
          }.take(MAX_FILMJO0_HITS_TO_VERIFY)
        for (hit in hits) {
          val hitMediaId =
            withTimeoutOrNull(FILMJO0_MEDIA_ID_TIMEOUT_MS) {
              try {
                client.fetchMediaId(hit.slug)
              } catch (e: CancellationException) {
                throw e
              } catch (_: Exception) {
                null
              }
            }
          if (hitMediaId == mediaId) {
            synchronized(filmjooHitCache) {
              if (filmjooHitCache.size >= MAX_FILMJO0_CACHED_HITS) filmjooHitCache.clear()
              filmjooHitCache[mediaId] = hit
            }
            return@withTimeoutOrNull hit
          }
        }
      }
      null
    }

  /**
   * All Filmjoo episodes for [mediaId]: seasons probed 1..N until a
   * season returns zero episodes (cap 10), all pages per season (the
   * client's per-season call returns the season's full list). The API
   * clamps an out-of-range season to season 1, so a season whose
   * entries carry no entry of the requested season ends the probe —
   * and entries are kept only for their own season, so a clamped
   * response can never duplicate season 1 under a later season number.
   * Best-effort: a failed season ends the probe and the episodes
   * collected so far are returned (metadata stays valid even when the
   * episode list is partial).
   */
  private suspend fun fetchFilmjooAllEpisodes(
    client: FilmjooApiClient,
    mediaId: Int,
    domainId: Int,
  ): List<Episode> {
    val collected = LinkedHashMap<Pair<Int, Int>, Episode>()
    for (season in 1..MAX_FILMJO0_SEASONS) {
      val entries =
        when (
          val result = bestEffort { client.fetchEpisodes(mediaId, season) }
        ) {
          is NetworkResult.Success -> result.data
          else -> break
        }
      if (entries.isEmpty()) break
      if (entries.none { it.seasonNumber == season }) break
      entries
        .filter { it.seasonNumber == season && it.episodeNumber > 0 }
        .forEach { entry ->
          collected[entry.seasonNumber to entry.episodeNumber] =
            Episode(
              animeId = domainId,
              episodeNumber = entry.episodeNumber,
              title = "",
              seasonNumber = entry.seasonNumber,
            )
        }
    }
    return collected.values
      .sortedWith(compareBy({ it.seasonNumber ?: 0 }, { it.episodeNumber }))
  }

  /**
   * 1.0.10: Animex details — `fetchItemDetails` for the metadata plus
   * real episodes from the download groups (`fetchItemAllEpisodes`,
   * sub-only, season derived from the group title); when the groups are
   * absent the aired range (1..aired, from the item mapping) is kept.
   * Trailer/characters come from `/extras` when present (best-effort —
   * a missing extras fetch leaves the Anime exactly as the item mapping
   * built it, and the details UI hides both sections then).
   */
  private suspend fun animexDetails(animexId: Int): NetworkResult<Anime> {
    val client = animexApiClient
      ?: return NetworkResult.Error(
        NetworkFailure.SourceUnavailable("منبع پخش در دسترس نیست.")
      )
    val base =
      when (val result = client.fetchItemDetails(animexId)) {
        is NetworkResult.Success -> result.data.toDomainAnime()
        is NetworkResult.Error -> return result
      }
    val realEpisodes =
      when (val result = bestEffort { client.fetchItemAllEpisodes(animexId) }) {
        is NetworkResult.Success ->
          result.data
            .distinctBy { it.seasonNumber to it.episodeNumber }
            .filter { it.episodeNumber > 0 }
            .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            .map { entry ->
              Episode(
                animeId = base.id,
                episodeNumber = entry.episodeNumber,
                title = "",
                seasonNumber = entry.seasonNumber,
              )
            }
        else -> emptyList()
      }
    val extras =
      when (val result = bestEffort { client.fetchItemExtras(animexId) }) {
        is NetworkResult.Success -> result.data
        else -> null
      }
    val trailer =
      extras?.trailerVideoId?.takeIf { it.isNotBlank() }?.let { videoId ->
        // The extras endpoint sends a YouTube video id; the site is
        // YouTube by definition. No thumbnail is invented — the UI
        // builds its own from the watch URL when it needs one.
        AnimeTrailer(site = "youtube", videoId = videoId)
      }
    return NetworkResult.Success(
      base.copy(
        episodes = realEpisodes.ifEmpty { base.episodes },
        episodesCount =
          base.episodesCount ?: realEpisodes.maxOfOrNull { it.episodeNumber },
        trailer = trailer ?: base.trailer,
        characters = extras?.characters.orEmpty().ifEmpty { base.characters },
      )
    )
  }

  /**
   * 1.0.10: Bolbol Jan details — `fetchPostDetails` (title/thumb/year/
   * imdb/genres + episode list parsed from post-page links). No
   * synopsis: the post details carry none, so the description stays
   * null rather than guessed.
   */
  private suspend fun bolbolDetails(domainId: Int): NetworkResult<Anime> {
    val client = bolbolJanClient
      ?: return NetworkResult.Error(
        NetworkFailure.SourceUnavailable("منبع پخش در دسترس نیست.")
      )
    val postId = SourceIds.bolbolPostId(domainId)
      ?: return NetworkResult.Error(NetworkFailure.NotFound())
    return when (val result = client.fetchPostDetails(postId)) {
      is NetworkResult.Success -> {
        val details = result.data
        val display = details.faTitle.takeIf { it.isNotBlank() } ?: details.title
        val episodes =
          details.episodes
            .distinctBy { it.season to it.number }
            .filter { it.number > 0 }
            .sortedWith(compareBy({ it.season }, { it.number }))
            .map { ref ->
              Episode(
                animeId = domainId,
                episodeNumber = ref.number,
                title = "",
                seasonNumber = ref.season,
              )
            }
        NetworkResult.Success(
          Anime(
            id = domainId,
            romajiTitle = details.title.takeIf { it.isNotBlank() } ?: display,
            englishTitle = details.title.takeIf { it.isNotBlank() },
            displayTitle = display,
            synonyms =
              listOf(details.faTitle, details.title)
                .filter { it.isNotBlank() && it != display },
            seasonYear = details.year,
            averageScore = details.imdbRate?.let { (it * 10).toInt().coerceIn(0, 100) },
            genres = details.genres,
            coverImageUrl = details.thumb,
            episodesCount = episodes.size.takeIf { it > 0 },
            episodes = episodes,
          )
        )
      }
      is NetworkResult.Error -> result
    }
  }

  /**
   * 1.0.10: legacy details (positive id — an old watchlist/history row
   * from the AniList era). The title is looked up from the watchlist
   * row, the history row and the user's title mappings, then
   * source-searched; the matched source Anime (its negative id) is
   * returned. No title anywhere -> Error NotFound (nothing is
   * invented). A source-search error is returned as-is — "sources
   * unreachable" is not "not found".
   */
  private suspend fun legacyDetails(animeId: Int): NetworkResult<Anime> {
    val titles = legacyTitlesFor(animeId)
    if (titles.isEmpty()) return NetworkResult.Error(NetworkFailure.NotFound())
    for (query in titles.take(MAX_LEGACY_TITLE_CANDIDATES)) {
      when (val result = searchAnime(query = query, page = 1)) {
        is NetworkResult.Success -> {
          val first = result.data.items.firstOrNull() ?: continue
          return NetworkResult.Success(first)
        }
        is NetworkResult.Error -> return result
      }
    }
    return NetworkResult.Error(NetworkFailure.NotFound())
  }

  /**
   * Titles known for a legacy anime, best first: the user's own
   * mappings (preferred source query, English, Romaji, Persian), then
   * the watchlist row (English, Romaji, display title), then the
   * history row's title. A DAO failure degrades to "that row has no
   * title" — a dead DAO must not fail the details call.
   */
  private suspend fun legacyTitlesFor(animeId: Int): List<String> {
    val watchlist =
      runCatching { watchlistDao?.getByAnimeId(animeId) }.getOrNull()
    val mappings =
      runCatching { titleMappingDao.getForAnime(animeId) }.getOrNull().orEmpty()
    val historyTitle =
      runCatching {
        continueWatchingDao?.observeForAnime(animeId)?.first()?.animeTitle
      }.getOrNull()
    return buildList {
      mappings.forEach { mapping ->
        mapping.preferredSourceQuery?.takeIf { it.isNotBlank() }?.let(::add)
        mapping.englishTitle?.takeIf { it.isNotBlank() }?.let(::add)
        mapping.romajiTitle?.takeIf { it.isNotBlank() }?.let(::add)
        mapping.persianTitle.takeIf { it.isNotBlank() }?.let(::add)
      }
      watchlist?.englishTitle?.takeIf { it.isNotBlank() }?.let(::add)
      watchlist?.romajiTitle?.takeIf { it.isNotBlank() }?.let(::add)
      watchlist?.title?.takeIf { it.isNotBlank() }?.let(::add)
      historyTitle?.takeIf { it.isNotBlank() }?.let(::add)
    }.distinct()
  }

  /**
   * Best-effort [NetworkResult] call: a failure becomes null, but parent
   * cancellation still propagates (never swallowed as a failure).
   */
  private suspend fun <T> bestEffort(block: suspend () -> NetworkResult<T>): NetworkResult<T>? =
    try {
      block()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }

  override suspend fun resolveEpisodeStreams(
    anime: Anime,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int?,
    excludedSources: Set<StreamingSource>,
  ): NetworkResult<ResolvedStreamsResult> {
    // 1.0.2: dub removed — the audioType argument is accepted for binary
    // compatibility with existing callers and ignored; only Persian-subtitled
    // links are ever resolved (see StreamingFallbackResolver).
    return streamingFallbackResolver.resolveWithFallback(
      titleCandidates = titleCandidatesFor(anime),
      episodeNumber = episodeNumber,
      audioType = StreamAudioType.PERSIAN_SUB,
      seasonNumber = seasonNumber,
      excludedSources = excludedSources,
    )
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
   * (preferred query, Persian, English, Romaji), then the anime's titles
   * (english, romaji, native, synonyms). Used by episode resolve, so
   * resolve and the details paths agree on what "this anime" means to
   * the sources.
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
    // 1.0.10: in-memory cache TTL for the home feeds.
    const val HOME_FEEDS_CACHE_TTL_MS = 5 * 60 * 1000L
    // 1.0.6: per-source caps for the multi-source search merge (see
    // searchAnime). A timeout is "that source contributed nothing",
    // never a search failure.
    const val SOURCE_SEARCH_TIMEOUT_MS = 10_000L
    const val BOLBOL_SEARCH_TIMEOUT_MS = 15_000L
    // 1.0.10: per-hit cap for the Filmjoo mediaId fetch, and the overall
    // cap for recovering a Filmjoo hit from saved titles in details.
    const val FILMJO0_MEDIA_ID_TIMEOUT_MS = 5_000L
    const val FILMJO0_DETAILS_SEARCH_TIMEOUT_MS = 15_000L
    // 1.0.10: at most this many hits per source are kept per search page.
    const val MAX_SEARCH_HITS_PER_SOURCE = 10
    // 1.0.10: Filmjoo details — season probe cap (1..N until a season
    // returns zero episodes), title-candidate cap and hit-verification
    // cap for the mapping recovery, and the in-memory hit-cache cap.
    const val MAX_FILMJO0_SEASONS = 10
    const val MAX_FILMJO0_TITLE_CANDIDATES = 3
    const val MAX_FILMJO0_HITS_TO_VERIFY = 5
    const val MAX_FILMJO0_CACHED_HITS = 64
    // 1.0.10: legacy details — at most this many saved titles are
    // source-searched before giving up with NotFound.
    const val MAX_LEGACY_TITLE_CANDIDATES = 3
  }
}
