package com.example.data.remote.anilist

import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.safeNetworkCall
import com.squareup.moshi.Moshi
import java.io.File
import java.security.MessageDigest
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
  ): NetworkResult<AniListPage> =
    executePageQuery(
      cacheKey = "genre:${genre.lowercase()}:$page:$perPage",
      query = AniListQueries.FEED_QUERY,
      variables =
        mapOf(
          "page" to page,
          "perPage" to perPage,
          "genre" to genre,
          "sort" to listOf("POPULARITY_DESC"),
        ),
      forceRefresh = forceRefresh,
    )

  suspend fun fetchWeeklyReleaseAnime(
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> {
    val result =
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
    return when (result) {
      is NetworkResult.Success -> {
        val scheduledOnly = result.data.media.filter { it.nextAiringEpisode != null }
        val baseList = scheduledOnly.ifEmpty { result.data.media }
        val sorted =
          baseList.sortedBy { it.nextAiringEpisode?.timeUntilAiring ?: Long.MAX_VALUE }
        NetworkResult.Success(result.data.copy(media = sorted), result.fromCache)
      }
      is NetworkResult.Error -> result
    }
  }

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
    genre: String? = null,
    page: Int = 1,
    perPage: Int = DEFAULT_PAGE_SIZE,
    forceRefresh: Boolean = false,
  ): NetworkResult<AniListPage> {
    val variables = buildMap<String, Any?> {
      put("page", page)
      put("perPage", perPage)
      put("sort", sort)
      if (!status.isNullOrBlank()) put("status", status)
      if (!format.isNullOrBlank()) put("format", format)
      if (seasonYear != null) put("seasonYear", seasonYear)
      if (!genre.isNullOrBlank()) put("genre", genre)
    }
    val key =
      "browse:${sort.joinToString(",")}:${status.orEmpty()}:${format.orEmpty()}:${seasonYear ?: ""}:${genre.orEmpty()}:$page:$perPage"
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
      if (!genre.isNullOrBlank()) put("genre", genre)
      if (!format.isNullOrBlank()) put("format", format)
      if (!status.isNullOrBlank()) put("status", status)
      if (seasonYear != null) put("seasonYear", seasonYear)
    }
    val cacheKey =
      "search:${cleanQuery.lowercase()}:${genre.orEmpty().lowercase()}:${format.orEmpty()}:${status.orEmpty()}:${seasonYear ?: ""}:${effectiveSort.joinToString(",")}:$page:$perPage"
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
        val offlineFallback =
          cacheMutex.withLock { detailsCache[animeId]?.value }
            ?: readMediaFromDisk(animeId)
        if (offlineFallback != null) {
          NetworkResult.Success(offlineFallback, fromCache = true)
        } else {
          responseResult
        }
      }
      is NetworkResult.Success -> {
        val body = responseResult.data
        val graphQlError = body.errors?.firstOrNull()?.message
        if (graphQlError != null) {
          NetworkResult.Error(NetworkFailure.GraphQLError(graphQlError))
        } else {
          val media = body.data?.media
          if (media == null) {
            NetworkResult.Error(NetworkFailure.NotFound())
          } else {
            cacheMutex.withLock {
              detailsCache[animeId] =
                CacheEntry(media, System.currentTimeMillis() + DETAILS_CACHE_TTL_MS)
            }
            writeMediaToDisk(animeId, media)
            NetworkResult.Success(media, fromCache = false)
          }
        }
      }
    }
  }

  suspend fun clearCache() {
    cacheMutex.withLock {
      pageCache.clear()
      detailsCache.clear()
    }
    withContext(Dispatchers.IO) {
      offlineCacheDir?.listFiles()?.forEach { it.delete() }
    }
  }

  private suspend fun executePageQuery(
    cacheKey: String,
    query: String,
    variables: Map<String, Any?>,
    forceRefresh: Boolean,
  ): NetworkResult<AniListPage> {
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
      apiService.queryPage(AniListGraphQLRequest(query = query, variables = variables))
    }

    return when (responseResult) {
      is NetworkResult.Error -> {
        val offlineFallback =
          cacheMutex.withLock { pageCache[cacheKey]?.value }
            ?: readPageFromDisk(cacheKey)
        if (offlineFallback != null) {
          NetworkResult.Success(offlineFallback, fromCache = true)
        } else {
          responseResult
        }
      }
      is NetworkResult.Success -> {
        val body = responseResult.data
        val graphQlError = body.errors?.firstOrNull()?.message
        if (graphQlError != null) {
          NetworkResult.Error(NetworkFailure.GraphQLError(graphQlError))
        } else {
          val pageData = body.data?.page
          if (pageData == null) {
            NetworkResult.Error(NetworkFailure.NotFound())
          } else {
            cacheMutex.withLock {
              pageCache[cacheKey] =
                CacheEntry(pageData, System.currentTimeMillis() + PAGE_CACHE_TTL_MS)
            }
            writePageToDisk(cacheKey, pageData)
            NetworkResult.Success(pageData, fromCache = false)
          }
        }
      }
    }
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
  }
}
