package com.example.data.remote.anilist

import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.safeNetworkCall
import com.squareup.moshi.Moshi
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AniListRemoteDataSource(
  private val apiService: AniListApiService,
  private val offlineCacheDir: File? = null,
  moshi: Moshi = NetworkModule.provideMoshi(),
) {
  private data class CacheEntry<T>(
    val value: T,
    val expiresAtMs: Long,
  )

  private val pageAdapter = moshi.adapter(AniListPage::class.java)
  private val mediaAdapter = moshi.adapter(AniListMedia::class.java)

  private val cacheMutex = Mutex()

  // In-flight de-duplication (M-D9): one shared Deferred per page cache key, guarded by a
  // plain synchronized lock (never a suspending Mutex) so cleanup in finally/cancellation
  // paths cannot suspend or deadlock. Awaiters share the owner's result; if the owner is
  // cancelled they observe the same CancellationException.
  private val inFlightLock = Any()
  private val inFlightPages =
    mutableMapOf<String, CompletableDeferred<NetworkResult<AniListPage>>>()
  private val pageCache =
    object : LinkedHashMap<String, CacheEntry<AniListPage>>(MAX_PAGE_CACHE_ENTRIES, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, CacheEntry<AniListPage>>?,
      ): Boolean = size > MAX_PAGE_CACHE_ENTRIES
    }
  private val detailsCache =
    object :
      LinkedHashMap<Int, CacheEntry<AniListMedia>>(MAX_DETAILS_CACHE_ENTRIES, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<Int, CacheEntry<AniListMedia>>?,
      ): Boolean = size > MAX_DETAILS_CACHE_ENTRIES
    }

  suspend fun fetchTrendingAnime(
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> =
    executePageQuery(
      cacheKey = "trending:$page:$perPage",
      query = AniListQueries.FEED_QUERY,
      variables =
        mapOf(
          "page" to page,
          "perPage" to perPage,
          "sort" to listOf("TRENDING_DESC"),
        ),
      forceRefresh = forceRefresh,
    )

  suspend fun fetchLatestUpdatingAnime(
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> =
    executePageQuery(
      cacheKey = "latest:$page:$perPage",
      query = AniListQueries.FEED_QUERY,
      variables =
        mapOf(
          "page" to page,
          "perPage" to perPage,
          "status" to "RELEASING",
          "sort" to listOf("UPDATED_AT_DESC"),
        ),
      forceRefresh = forceRefresh,
    )

  suspend fun fetchTopRatedAnime(
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> =
    executePageQuery(
      cacheKey = "top_rated:$page:$perPage",
      query = AniListQueries.FEED_QUERY,
      variables =
        mapOf(
          "page" to page,
          "perPage" to perPage,
          "sort" to listOf("SCORE_DESC"),
        ),
      forceRefresh = forceRefresh,
    )

  suspend fun fetchAnimeByGenre(
    genre: String,
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> {
    val normalisedGenre = normaliseGenre(genre)
    return executePageQuery(
      cacheKey = "genre:${normalisedGenre.orEmpty()}:$page:$perPage",
      query = AniListQueries.FEED_QUERY,
      variables =
        buildMap {
          put("page", page)
          put("perPage", perPage)
          // 1.0.2: FEED_QUERY no longer has a $genre parameter — it takes
          // $genreIn: [String]. A single genre is sent as a one-element
          // list; the server applies it the same way as the old `genre`.
          if (normalisedGenre != null) put("genreIn", listOf(normalisedGenre))
          put("sort", listOf("POPULARITY_DESC"))
        },
      forceRefresh = forceRefresh,
    )
  }

  suspend fun fetchWeeklyReleaseAnime(
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> =
    // M-D2: return the page exactly as fetched. Re-sorting by timeUntilAiring used to
    // destroy the server's pagination order (and the filter dropped unscheduled items).
    executePageQuery(
      cacheKey = "weekly_release:$page:$perPage",
      query = AniListQueries.FEED_QUERY,
      variables =
        mapOf(
          "page" to page,
          "perPage" to perPage,
          "status" to "RELEASING",
          "sort" to listOf("POPULARITY_DESC"),
        ),
      forceRefresh = forceRefresh,
    )

  suspend fun fetchAiringAnime(
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> =
    executePageQuery(
      cacheKey = "airing:$page:$perPage",
      query = AniListQueries.FEED_QUERY,
      variables =
        mapOf(
          "page" to page,
          "perPage" to perPage,
          "status" to "RELEASING",
          "sort" to listOf("TRENDING_DESC", "POPULARITY_DESC"),
        ),
      forceRefresh = forceRefresh,
    )

  suspend fun fetchCompletedAnime(
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> =
    executePageQuery(
      cacheKey = "completed:$page:$perPage",
      query = AniListQueries.FEED_QUERY,
      variables =
        mapOf(
          "page" to page,
          "perPage" to perPage,
          "status" to "FINISHED",
          "sort" to listOf("SCORE_DESC", "POPULARITY_DESC"),
        ),
      forceRefresh = forceRefresh,
    )

  suspend fun browseAnime(
    sort: List<String> = listOf("POPULARITY_DESC"),
    status: String? = null,
    format: String? = null,
    seasonYear: Int? = null,
    season: String? = null,
    genres: List<String>? = null,
    // 1.0.5 (coordinator glue): genres to exclude, server-side via
    // FEED_QUERY $genreNotIn. Normalised exactly like `genres` below.
    excludedGenres: List<String>? = null,
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> {
    // M-D7: $season is a MediaSeason enum on the server; only a canonical value is sent.
    val normalisedSeason =
      season?.trim()?.uppercase(Locale.ROOT)?.takeIf { it in CANONICAL_SEASONS }
    // 1.0.2: every genre is normalised (trim + lowercase + canonical
    // spelling, same as the old single `genre`); blanks drop out and
    // duplicates are removed. The server applies `genre_in` as a real AND
    // across the whole result set — no page-by-page intersection is needed.
    val normalisedGenres =
      genres?.mapNotNull { normaliseGenre(it) }?.distinct()?.takeIf { it.isNotEmpty() }
    // 1.0.5: same normalisation for the exclusion list; the server
    // applies `genre_not_in` the same way.
    val normalisedExcludedGenres =
      excludedGenres?.mapNotNull { normaliseGenre(it) }?.distinct()?.takeIf { it.isNotEmpty() }
    val variables = buildMap<String, Any?> {
      put("page", page)
      put("perPage", perPage)
      put("sort", sort)
      if (!status.isNullOrBlank()) put("status", status)
      if (!format.isNullOrBlank()) put("format", format)
      if (seasonYear != null) put("seasonYear", seasonYear)
      if (normalisedSeason != null) put("season", normalisedSeason)
      if (normalisedGenres != null) put("genreIn", normalisedGenres)
      if (normalisedExcludedGenres != null) put("genreNotIn", normalisedExcludedGenres)
    }
    val key =
      "browse:${sort.joinToString(",")}:${status.orEmpty()}:${format.orEmpty()}:${seasonYear ?: ""}:${normalisedSeason.orEmpty()}:${normalisedGenres?.joinToString(",").orEmpty()}:${normalisedExcludedGenres?.joinToString(",").orEmpty()}:$page:$perPage"
    return executePageQuery(
      cacheKey = key,
      query = AniListQueries.FEED_QUERY,
      variables = variables,
      forceRefresh = forceRefresh,
    )
  }

  suspend fun searchAnime(
    query: String,
    genre: String? = null,
    format: String? = null,
    status: String? = null,
    seasonYear: Int? = null,
    sort: List<String>? = null,
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> {
    val cleanQuery = query.trim()
    val normalisedGenre = normaliseGenre(genre)
    val effectiveSort =
      sort ?: if (cleanQuery.isNotEmpty()) {
        listOf("SEARCH_MATCH", "POPULARITY_DESC")
      } else {
        listOf("POPULARITY_DESC")
      }
    val variables = buildMap<String, Any?> {
      put("page", page)
      put("perPage", perPage)
      if (cleanQuery.isNotEmpty()) {
        put("search", cleanQuery)
      }
      put("sort", effectiveSort)
      if (normalisedGenre != null) put("genre", normalisedGenre)
      if (!format.isNullOrBlank()) put("format", format)
      if (!status.isNullOrBlank()) put("status", status)
      if (seasonYear != null) put("seasonYear", seasonYear)
    }
    val cacheKey =
      "search:${cleanQuery.lowercase()}:${normalisedGenre.orEmpty()}:${format.orEmpty()}:${status.orEmpty()}:${seasonYear ?: ""}:${effectiveSort.joinToString(",")}:$page:$perPage"
    return executePageQuery(
      cacheKey = cacheKey,
      query = AniListQueries.SEARCH_ANIME_QUERY,
      variables = variables,
      forceRefresh = forceRefresh,
    )
  }

  suspend fun fetchAnimeDetails(
    animeId: Int,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListMedia> {
    if (!forceRefresh) {
      val cached =
        cacheMutex.withLock {
          val entry = detailsCache[animeId]
          if (entry != null && entry.expiresAtMs > System.currentTimeMillis()) entry.value else null
        }
      if (cached != null) {
        return NetworkResult.Success(cached, fromCache = true)
      }
    }

    val responseResult = safeNetworkCall {
      apiService.queryMediaDetails(
        AniListGraphQLRequest(
          query = AniListQueries.ANIME_DETAILS_QUERY,
          variables = mapOf("id" to animeId),
        )
      )
    }

    return when (responseResult) {
      is NetworkResult.Error -> {
        // M-D3: stale cache is a fallback only for connectivity failures, never for a
        // server-side rejection (GraphQL error / not found / parse failure).
        if (responseResult.failure is NetworkFailure.NoInternet ||
          responseResult.failure is NetworkFailure.Timeout
        ) {
          val offlineFallback = readDetailsFallback(animeId)
          if (offlineFallback != null) {
            NetworkResult.Success(offlineFallback, fromCache = true)
          } else {
            responseResult
          }
        } else {
          responseResult
        }
      }
      is NetworkResult.Success -> {
        val body = responseResult.data
        val graphQlError = body.errors?.firstOrNull()?.message
        val media = body.data?.media
        // m-D4: partial data wins — return the media even when errors are present.
        // A null media with errors is a GraphQL error; null media without errors is
        // a parsing problem, never a NotFound.
        when {
          media != null -> {
            cacheMutex.withLock {
              detailsCache[animeId] =
                CacheEntry(media, System.currentTimeMillis() + DETAILS_CACHE_TTL_MS)
            }
            writeMediaToDisk(animeId, media)
            NetworkResult.Success(media, fromCache = false)
          }
          graphQlError != null ->
            NetworkResult.Error(NetworkFailure.GraphQLError(graphQlError))
          else -> NetworkResult.Error(NetworkFailure.ParsingError())
        }
      }
    }
  }

  /**
   * 1.0.5 (group G, wired by coordinator): details extras — trailer +
   * characters — for one anime. Best-effort only: any failure (no
   * network, timeout, GraphQL error, parse failure, empty result)
   * returns null, never an error, so the details screen never fails
   * because of an extra. The two queries run separately and their
   * results are merged (trailer from one, characters from the other);
   * either side may be absent on its own. No caching is prescribed —
   * extras are small and the details screen hides their sections
   * until they arrive.
   */
  suspend fun fetchAnimeExtras(animeId: Int): AniListExtrasMedia? {
    val trailerMedia = queryExtrasMedia(animeId, AniListExtrasQueries.ANIME_TRAILER_QUERY)
    val charactersMedia = queryExtrasMedia(animeId, AniListExtrasQueries.ANIME_CHARACTERS_QUERY)
    if (trailerMedia == null && charactersMedia == null) return null
    return AniListExtrasMedia(
      id = animeId,
      trailer = trailerMedia?.trailer,
      characters = charactersMedia?.characters,
    )
  }

  /** One extras query; null on any failure (see [fetchAnimeExtras]). */
  private suspend fun queryExtrasMedia(animeId: Int, query: String): AniListExtrasMedia? {
    val result =
      runCatching {
        safeNetworkCall {
          apiService.queryMediaExtras(
            AniListGraphQLRequest(
              query = query,
              variables = mapOf("id" to animeId),
            ),
          )
        }
      }.getOrNull() ?: return null
    val body = (result as? NetworkResult.Success)?.data ?: return null
    // GraphQL errors with partial data: the media may still be present.
    return body.data?.media
  }

  /** Age-checked offline fallback for details: in-memory entry, then disk (max 24h). */
  private suspend fun readDetailsFallback(animeId: Int): AniListMedia? {
    val memoryFallback =
      cacheMutex.withLock {
        val entry = detailsCache[animeId] ?: return@withLock null
        val writtenAtMs = entry.expiresAtMs - DETAILS_CACHE_TTL_MS
        if (System.currentTimeMillis() - writtenAtMs > DISK_CACHE_MAX_AGE_MS) null
        else entry.value
      }
    return memoryFallback ?: readMediaFromDisk(animeId)
  }

  suspend fun clearCache() {
    cacheMutex.withLock {
      pageCache.clear()
      detailsCache.clear()
    }
    synchronized(inFlightLock) {
      // In-flight fetches keep running, but late joiners must not attach to a fetch
      // whose result the caller just asked to discard.
      inFlightPages.clear()
    }
    withContext(Dispatchers.IO) {
      // M-D10: delete only our own cache files — never everything in the directory.
      offlineCacheDir
        ?.listFiles()
        ?.filter { it.isFile && (it.name.startsWith("page_") || it.name.startsWith("media_")) }
        ?.forEach { it.delete() }
    }
  }

  private suspend fun executePageQuery(
    cacheKey: String,
    query: String,
    variables: Map<String, Any?>,
    forceRefresh: Boolean,
  ): NetworkResult<AniListPage> {
    // M-D9: concurrent identical fetches share one network call. The owner runs the
    // fetch; joiners await the same Deferred. Map access is synchronized (never a
    // suspending lock) and cleanup runs in finally, so a cancelled owner cannot leave
    // a stale entry behind or deadlock a joiner.
    val (deferred, isOwner) =
      synchronized(inFlightLock) {
        val existing = inFlightPages[cacheKey]
        if (existing != null) {
          existing to false
        } else {
          val created = CompletableDeferred<NetworkResult<AniListPage>>()
          inFlightPages[cacheKey] = created
          created to true
        }
      }
    if (!isOwner) return deferred.await()
    return try {
      val result = executePageQueryInternal(cacheKey, query, variables, forceRefresh)
      deferred.complete(result)
      result
    } catch (e: CancellationException) {
      deferred.completeExceptionally(e)
      throw e
    } catch (e: Exception) {
      // Never leave joiners hanging on an uncompleted Deferred.
      deferred.completeExceptionally(e)
      throw e
    } finally {
      synchronized(inFlightLock) {
        if (inFlightPages[cacheKey] === deferred) inFlightPages.remove(cacheKey)
      }
    }
  }

  private suspend fun executePageQueryInternal(
    cacheKey: String,
    query: String,
    variables: Map<String, Any?>,
    forceRefresh: Boolean,
  ): NetworkResult<AniListPage> {
    // m-D1: never send an invalid page/perPage to the server.
    val safePage = (variables["page"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
    val safePerPage =
      (variables["perPage"] as? Number)?.toInt()?.coerceIn(1, 50) ?: DEFAULT_PAGE_SIZE
    val safeVariables = variables + mapOf("page" to safePage, "perPage" to safePerPage)

    if (!forceRefresh) {
      val cached =
        cacheMutex.withLock {
          val entry = pageCache[cacheKey]
          if (entry != null && entry.expiresAtMs > System.currentTimeMillis()) entry.value else null
        }
      if (cached != null) {
        return NetworkResult.Success(cached, fromCache = true)
      }
    }

    val responseResult = safeNetworkCall {
      apiService.queryPage(AniListGraphQLRequest(query = query, variables = safeVariables))
    }

    return when (responseResult) {
      is NetworkResult.Error -> {
        // M-D3: stale cache is a fallback only for connectivity failures, never for
        // a server-side rejection (GraphQL error / not found / parse failure).
        if (responseResult.failure is NetworkFailure.NoInternet ||
          responseResult.failure is NetworkFailure.Timeout
        ) {
          val offlineFallback = readPageFallback(cacheKey)
          if (offlineFallback != null) {
            NetworkResult.Success(offlineFallback, fromCache = true)
          } else {
            responseResult
          }
        } else {
          responseResult
        }
      }
      is NetworkResult.Success -> {
        val body = responseResult.data
        val graphQlError = body.errors?.firstOrNull()?.message
        val pageData = body.data?.page
        // m-D4: partial data wins — return the page even when errors are present.
        // A null page with errors is a GraphQL error; null page without errors is
        // a parsing problem, never a NotFound.
        when {
          pageData != null -> {
            cacheMutex.withLock {
              pageCache[cacheKey] =
                CacheEntry(pageData, System.currentTimeMillis() + PAGE_CACHE_TTL_MS)
            }
            writePageToDisk(cacheKey, pageData)
            NetworkResult.Success(pageData, fromCache = false)
          }
          graphQlError != null ->
            NetworkResult.Error(NetworkFailure.GraphQLError(graphQlError))
          else -> NetworkResult.Error(NetworkFailure.ParsingError())
        }
      }
    }
  }

  /** Age-checked offline fallback for pages: in-memory entry, then disk (max 24h). */
  private suspend fun readPageFallback(cacheKey: String): AniListPage? {
    val memoryFallback =
      cacheMutex.withLock {
        val entry = pageCache[cacheKey] ?: return@withLock null
        val writtenAtMs = entry.expiresAtMs - PAGE_CACHE_TTL_MS
        if (System.currentTimeMillis() - writtenAtMs > DISK_CACHE_MAX_AGE_MS) null
        else entry.value
      }
    return memoryFallback ?: readPageFromDisk(cacheKey)
  }

  /**
   * m-D2: one normalisation for both the cache key and the query — trim + lowercase
   * (Locale.ROOT) — then map to the canonical AniList spelling when it matches.
   * Unknown values are passed through lowercased so the server (not the client)
   * decides; the result surfaces honestly as a GraphQL error instead of silently
   * returning unfiltered data.
   */
  private fun normaliseGenre(genre: String?): String? {
    val normalised = genre?.trim()?.lowercase(Locale.ROOT).orEmpty()
    if (normalised.isBlank()) return null
    return CANONICAL_GENRES.firstOrNull { it.lowercase(Locale.ROOT) == normalised }
      ?: normalised
  }

  private suspend fun writePageToDisk(cacheKey: String, page: AniListPage) {
    val dir = offlineCacheDir ?: return
    withContext(Dispatchers.IO) {
      runCatching {
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "page_${sha256(cacheKey)}.json")
        file.writeText(pageAdapter.toJson(page))
      }
    }
  }

  private suspend fun readPageFromDisk(cacheKey: String): AniListPage? {
    val dir = offlineCacheDir ?: return null
    return withContext(Dispatchers.IO) {
      runCatching {
        val file = File(dir, "page_${sha256(cacheKey)}.json")
        if (!file.exists()) return@runCatching null
        // M-D3: disk cache has no stored timestamp — enforce the 24h max age from
        // the file's last-modified time.
        if (System.currentTimeMillis() - file.lastModified() > DISK_CACHE_MAX_AGE_MS) {
          return@runCatching null
        }
        pageAdapter.fromJson(file.readText())
      }.getOrNull()
    }
  }

  private suspend fun writeMediaToDisk(animeId: Int, media: AniListMedia) {
    val dir = offlineCacheDir ?: return
    withContext(Dispatchers.IO) {
      runCatching {
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "media_$animeId.json")
        file.writeText(mediaAdapter.toJson(media))
      }
    }
  }

  private suspend fun readMediaFromDisk(animeId: Int): AniListMedia? {
    val dir = offlineCacheDir ?: return null
    return withContext(Dispatchers.IO) {
      runCatching {
        val file = File(dir, "media_$animeId.json")
        if (!file.exists()) return@runCatching null
        // M-D3: disk cache has no stored timestamp — enforce the 24h max age from
        // the file's last-modified time.
        if (System.currentTimeMillis() - file.lastModified() > DISK_CACHE_MAX_AGE_MS) {
          return@runCatching null
        }
        mediaAdapter.fromJson(file.readText())
      }.getOrNull()
    }
  }

  private fun sha256(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(32)
  }

  private companion object {
    const val DEFAULT_PAGE_SIZE = 20
    const val MAX_PAGE_CACHE_ENTRIES = 40
    const val MAX_DETAILS_CACHE_ENTRIES = 60
    const val PAGE_CACHE_TTL_MS = 5 * 60 * 1000L
    const val DETAILS_CACHE_TTL_MS = 15 * 60 * 1000L
    // M-D3: offline disk cache is never served older than 24h.
    const val DISK_CACHE_MAX_AGE_MS = 24 * 60 * 60 * 1000L
    // M-D7: canonical AniList MediaSeason values.
    val CANONICAL_SEASONS = setOf("WINTER", "SPRING", "SUMMER", "FALL")
    // m-D2: canonical AniList genre spellings.
    val CANONICAL_GENRES =
      setOf(
        "Action",
        "Adventure",
        "Animation",
        "Comedy",
        "Drama",
        "Ecchi",
        "Fantasy",
        "Horror",
        "Mahou Shoujo",
        "Mecha",
        "Music",
        "Mystery",
        "Psychological",
        "Romance",
        "Sci-Fi",
        "Slice of Life",
        "Sports",
        "Supernatural",
        "Thriller",
      )
  }
}
