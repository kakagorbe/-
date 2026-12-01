package com.example.data.remote.streaming

import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.fetchTextCancellable
import com.example.data.remote.common.safeNetworkCall
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/**
 * animex.pro (https://animex.pro) app API client — verified live 2026-12-01.
 *
 * The site's own app plugin (`animex-app-api`) exposes an open REST API:
 * no auth, no API key, no client-side signing, no nonce. Search -> item
 * (download groups) -> episode file URLs. Amin verified on his phone
 * (mobile data, no VPN, 2026-12-01) that a sample .mkv file URL downloads
 * — the file hosts are reachable from Iranian IPs.
 *
 * Caveats (from the live investigation):
 * - Download-only, no streaming endpoint: files are direct .mkv (x265)
 *   links, played progressively by ExoPlayer (it handles mkv + embedded
 *   subtitles) or downloaded first. Prefer 720p for playback.
 * - Episode `season` is always null: season grouping is derived from the
 *   download group title (e.g. «دانلود فصل اول»); groups without a season
 *   word (e.g. «قسمت 1 تا 250») fall back to their 1-based group order.
 * - Episode numbers are global across groups for long series (Shippuuden
 *   group 2 holds episodes 251-500), but per-season for multi-season
 *   titles (Ben 10 has episodes 1-13 in every season), so a requested
 *   season must narrow the groups first.
 * - Quality sources can miss episodes (Shippuuden 720p group 1 has 249 of
 *   250): the preferred quality is 720p, with per-episode fallback to
 *   another quality.
 * - Sub/dub flags: trust per-episode `sub_type` ("soft" = Persian soft-sub,
 *   "dub" = Persian dub) and the file name. Do NOT trust `is_dubbed`
 *   (false even for dubbed titles) and do NOT trust group notes saying
 *   «زیرنویس چسبیده» (the files are [SS] soft-sub mkv).
 * - Links carry no token/expiry (unlike Filmjoo's 6 h signed URLs), so
 *   they are cacheable; the in-memory cache below uses a 30-minute TTL.
 * - Only free, unlocked sources are used (`access == "free"`,
 *   `locked == false`).
 *
 * 1.0.2: dub removed — entries whose `sub_type` is "dub" (or whose file
 * name / group note evidences dub) are dropped while parsing, so only
 * Persian-subtitled entries ever reach the caller. The `is_dubbed` field
 * is no longer kept on the model.
 *
 * 1.0.4: cancellable network — [fetchText] now uses enqueue + call.cancel(),
 * so a stuck request is actually interrupted when the caller times out
 * (the old blocking execute() had no suspension point, so the 45 s resolve
 * cap could never fire mid-request).
 */
data class AnimexSearchResult(
  val id: Int,
  val title: String,
  val titleFa: String,
  val poster: String?,
  val year: Int?,
  val subStatus: String?,
  val episodesAired: Int?,
  val seasons: Int?,
)

data class AnimexEpisodeEntry(
  val id: Long,
  val seasonNumber: Int,
  val episodeNumber: Int,
  val fileName: String,
  val fileSize: Long?,
  val quality: String,
  val subType: String?,
  val url: String,
)

/** Episode entries for one episode, together with the matched media title. */
data class AnimexEpisodeMatch(
  val entries: List<AnimexEpisodeEntry>,
  val matchedTitle: String,
)

class AnimexApiClient(
  private val okHttpClient: OkHttpClient,
) {

  private data class CachedEpisodeEntries(
    val match: AnimexEpisodeMatch,
    val fetchedAtMs: Long,
  )

  private val episodeCache = LinkedHashMap<String, CachedEpisodeEntries>()

  /**
   * Finds the stream entries for one episode. Tries search results in match
   * order: a title can match several media (e.g. the Mugen Train movie vs
   * the Mugen Train Arc series), so a media that does not contain the
   * requested episode is skipped in favour of the next match. Returns
   * subtitled entries for the episode across all qualities.
   */
  suspend fun findEpisodeEntries(
    titleCandidates: List<String>,
    episodeNumber: Int,
    seasonNumber: Int? = null,
  ): NetworkResult<AnimexEpisodeMatch> =
    withContext(Dispatchers.IO) {
      val candidates =
        titleCandidates.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
      if (candidates.isEmpty()) {
        return@withContext NetworkResult.Error(
          com.example.data.remote.common.NetworkFailure.SourceUnavailable(
            "عنوان معتبری برای جستجو وجود ندارد."
          )
        )
      }

      val cacheKey =
        candidates.sorted().joinToString("|") + "#ep$episodeNumber#s${seasonNumber ?: 0}"
      synchronized(episodeCache) {
        val cached = episodeCache[cacheKey]
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < EPISODE_CACHE_TTL_MS) {
          return@withContext NetworkResult.Success(cached.match)
        }
      }

      safeNetworkCall {
        val rankedResults = rankSearchResults(candidates)
        var lastError: String? = null
        for (result in rankedResults) {
          val entries = fetchItemEpisodes(result.id, episodeNumber, seasonNumber)
          val matching = entries.filter { it.episodeNumber == episodeNumber }
          if (matching.isNotEmpty()) {
            val match =
              AnimexEpisodeMatch(
                entries = matching,
                matchedTitle = result.titleFa.ifBlank { result.title },
              )
            synchronized(episodeCache) {
              if (episodeCache.size >= MAX_CACHE_ENTRIES) {
                episodeCache.remove(episodeCache.keys.firstOrNull())
              }
              episodeCache[cacheKey] =
                CachedEpisodeEntries(match, System.currentTimeMillis())
            }
            return@safeNetworkCall match
          }
          lastError = "قسمت $episodeNumber در «${result.titleFa.ifBlank { result.title }}» پیدا نشد."
        }
        throw NoSuchElementException(
          lastError ?: "عنوانی یافت نشد."
        )
      }.let { result ->
        when (result) {
          is NetworkResult.Success -> result
          is NetworkResult.Error -> {
            val cause = result.failure.cause
            if (cause is NoSuchElementException) {
              NetworkResult.Error(
                com.example.data.remote.common.NetworkFailure.SourceUnavailable(
                  cause.message
                )
              )
            } else {
              result
            }
          }
        }
      }
    }

  /**
   * Ranks animex search results by title similarity against the AniList
   * candidates, using the same strict rules as [TitleMatcher] (season
   * agreement, similarity threshold, shared-token gate). Returns at most the
   * top [MAX_RESULTS_TO_TRY] results, best first.
   */
  private suspend fun rankSearchResults(
    candidates: List<String>,
  ): List<AnimexSearchResult> {
    // Search with every candidate and merge: the first candidate is often a
    // custom Persian title, but the English/Romaji title may match a
    // different (correct) media, so no candidate is skipped.
    val seen = LinkedHashSet<AnimexSearchResult>()
    for (candidate in candidates) {
      val results = search(candidate)
      for (result in results) {
        seen.add(result)
      }
    }
    if (seen.isEmpty()) return emptyList()

    val scored =
      seen.mapNotNull { result ->
        val score = scoreResult(candidates, result) ?: return@mapNotNull null
        result to score
      }
    return scored.sortedByDescending { it.second }.take(MAX_RESULTS_TO_TRY).map { it.first }
  }

  private fun scoreResult(
    candidates: List<String>,
    result: AnimexSearchResult,
  ): Double? {
    var best: Double? = null
    val scrapedTitles = listOf(result.title, result.titleFa).filter { it.isNotBlank() }
    for (scraped in scrapedTitles) {
      for (candidate in candidates) {
        val seasonA = TitleMatcher.extractSeasonKey(candidate)
        val seasonB = TitleMatcher.extractSeasonKey(scraped)
        if (seasonA != null && seasonB != null && seasonA != seasonB) continue
        val score = TitleMatcher.similarity(candidate, scraped)
        if (score < MIN_MATCH_SCORE) continue
        val normA = TitleMatcher.normalize(candidate)
        val normB = TitleMatcher.normalize(scraped)
        if (TitleMatcher.tokenSimilarity(normA, normB) < MIN_TOKEN_SIMILARITY) continue
        if (best == null || score > best) best = score
      }
    }
    return best
  }

  suspend fun search(query: String): List<AnimexSearchResult> =
    withContext(Dispatchers.IO) {
      val encoded = URLEncoder.encode(query.trim(), "UTF-8")
      val body = fetchText("$ANIMEX_BASE/wp-json/app/v1/search?q=$encoded")
      val root = JSONObject(body)
      val results = root.optJSONArray("data") ?: JSONArray()
      buildList {
        for (i in 0 until results.length()) {
          val obj = results.optJSONObject(i) ?: continue
          val id = obj.optInt("id", 0)
          if (id == 0) continue
          add(
            AnimexSearchResult(
              id = id,
              title = obj.optString("title"),
              titleFa = obj.optString("title_fa"),
              poster = obj.optString("poster").takeIf { it.isNotBlank() },
              year = obj.optInt("year").takeIf { it != 0 },
              subStatus = obj.optString("sub_status").takeIf { it.isNotBlank() },
              episodesAired = obj.optInt("episodes_aired").takeIf { it != 0 },
              seasons = obj.optInt("seasons").takeIf { it != 0 },
            )
          )
        }
      }
    }

  /**
   * Fetches all episode entries of one item. When [preferredSeason] is
   * given and at least one group derives to that season, only those groups
   * are considered (episode numbers repeat across seasons for multi-season
   * titles); otherwise every group is searched.
   */
  private suspend fun fetchItemEpisodes(
    itemId: Int,
    episodeNumber: Int,
    preferredSeason: Int?,
  ): List<AnimexEpisodeEntry> {
    val body = fetchText("$ANIMEX_BASE/wp-json/app/v1/items/$itemId")
    val root = JSONObject(body)
    val data = root.optJSONObject("data") ?: return emptyList()
    val groups = data.optJSONArray("download_groups") ?: JSONArray()

    // Parse every group first: season derivation needs the group index.
    val groupedEntries = ArrayList<Pair<Int, List<AnimexEpisodeEntry>>>()
    for (g in 0 until groups.length()) {
      val group = groups.optJSONObject(g) ?: continue
      val groupTitle = group.optString("title")
      val season = seasonNumberFromGroupTitle(groupTitle, g + 1)
      val groupNote = group.optString("note")
      val entries = parseGroupSources(group, season, groupNote)
      if (entries.isNotEmpty()) groupedEntries.add(season to entries)
    }
    if (groupedEntries.isEmpty()) return emptyList()

    val matchingSeason =
      if (preferredSeason != null && preferredSeason > 0) {
        groupedEntries.filter { it.first == preferredSeason }.flatMap { it.second }
      } else {
        null
      }
    val pool = matchingSeason ?: groupedEntries.flatMap { it.second }
    return pool.filter { it.episodeNumber == episodeNumber }
  }

  /** Parses the quality sources of one download group into episode entries. */
  private fun parseGroupSources(
    group: JSONObject,
    season: Int,
    groupNote: String,
  ): List<AnimexEpisodeEntry> {
    val sources = group.optJSONArray("sources") ?: JSONArray()
    return buildList {
      for (i in 0 until sources.length()) {
        val source = sources.optJSONObject(i) ?: continue
        // Only free, unlocked sources: paid/locked entries are unusable.
        if (source.optString("access") != "free") continue
        if (source.optBoolean("locked", false)) continue
        val quality = source.optString("resolution").takeIf { it.isNotBlank() }
          ?: source.optString("label").takeIf { it.isNotBlank() }
          ?: "standard"
        val episodes = source.optJSONArray("episodes") ?: JSONArray()
        for (j in 0 until episodes.length()) {
          val ep = episodes.optJSONObject(j) ?: continue
          val url = ep.optString("url").trim()
          if (url.isBlank()) continue
          val fileName = ep.optString("file_name")
          val subType = ep.optString("sub_type").takeIf { it.isNotBlank() }
          // 1.0.2: dub removed — a dubbed file is dropped here, at parse
          // time, so it can never be returned as (or mistaken for) sub.
          // sub_type is authoritative; the file name ([Dub]/[SS]) and the
          // group note («دوبله فارسی») are fallbacks. Never use is_dubbed:
          // the API returns false even for dubbed titles.
          val isDubbed =
            subType.equals("dub", ignoreCase = true) ||
              fileName.contains("[Dub]", ignoreCase = true) ||
              groupNote.contains("دوبله")
          if (isDubbed) continue
          add(
            AnimexEpisodeEntry(
              id = ep.optLong("id"),
              seasonNumber = season,
              episodeNumber = ep.optInt("number", -1),
              fileName = fileName,
              fileSize = ep.optLong("size").takeIf { it > 0 },
              quality = quality,
              subType = subType,
              url = url,
            )
          )
        }
      }
    }
  }

  /**
   * Derives a season number from a download group title. Titles look like
   * «دانلود فصل اول» / «دانلود فصل دوم» / «فصل 3», or carry no season word
   * at all («قسمت 1 تا 250») — those fall back to the 1-based group order.
   */
  private fun seasonNumberFromGroupTitle(title: String, groupIndex: Int): Int {
    val text = title.trim()
    // Latin digits: «فصل 3».
    Regex("""فصل\s*(\d+)""").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
      return it
    }
    // Persian digits: «فصل ۳».
    Regex("""فصل\s*([۰-۹]+)""").find(text)?.groupValues?.getOrNull(1)?.let { digits ->
      val latin = digits.map { c -> PERSIAN_DIGITS.indexOf(c).takeIf { it >= 0 } ?: -1 }
      if (latin.all { it >= 0 }) {
        return latin.joinToString("").toIntOrNull() ?: groupIndex
      }
    }
    // Persian ordinals: «فصل اول»، «فصل دوم»…
    for ((word, number) in PERSIAN_ORDINALS) {
      if (text.contains("فصل $word") || text.contains("فصل‌$word")) return number
    }
    return groupIndex
  }

  private suspend fun fetchText(url: String): String {
    val request =
      Request.Builder()
        .url(url)
        .header("User-Agent", JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT)
        .header("Accept", "application/json, text/html, */*;q=0.8")
        .header("Accept-Language", "fa-IR,fa;q=0.9,en-US;q=0.8,en;q=0.7")
        .header("Referer", "$ANIMEX_BASE/")
        .build()
    return okHttpClient.fetchTextCancellable(request)
  }

  companion object {
    const val ANIMEX_BASE = "https://animex.pro"
    private const val MAX_RESULTS_TO_TRY = 3
    private const val MIN_MATCH_SCORE = 0.80
    private const val MIN_TOKEN_SIMILARITY = 0.5
    // animex links carry no token/expiry, so a longer cache is safe.
    private const val EPISODE_CACHE_TTL_MS = 30 * 60 * 1000L
    private const val MAX_CACHE_ENTRIES = 32

    private const val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

    private val PERSIAN_ORDINALS =
      mapOf(
        "اول" to 1,
        "دوم" to 2,
        "سوم" to 3,
        "چهارم" to 4,
        "پنجم" to 5,
        "ششم" to 6,
        "هفتم" to 7,
        "هشتم" to 8,
        "نهم" to 9,
        "دهم" to 10,
        "یازدهم" to 11,
        "دوازدهم" to 12,
      )
  }
}

/**
 * Maps animex episode entries to [StreamLink]s. 1.0.2: dub was removed, so
 * every link is Persian-subtitled — dubbed entries were already dropped
 * while parsing ([AnimexApiClient.parseGroupSources]) and there is nothing
 * left to filter by audio type here.
 */
fun List<AnimexEpisodeEntry>.toStreamLinks(
  source: StreamingSource,
  matchedTitle: String,
): List<StreamLink> {
  val headers =
    mapOf(
      "Referer" to "${AnimexApiClient.ANIMEX_BASE}/",
      "User-Agent" to JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT,
    )
  // Deduplicate by URL: the same file can appear under several labels.
  val seenUrls = HashSet<String>()
  return this
    .filter { entry -> seenUrls.add(entry.url) }
    .map { entry ->
      StreamLink(
        url = entry.url,
        qualityLabel = entry.quality,
        // Direct .mkv file: ExoPlayer plays it progressively (mkv + embedded
        // subtitles). The same URL is also the download URL.
        isDirectHlsOrVideo = true,
        audioType = StreamAudioType.PERSIAN_SUB,
        source = source,
        headers = headers,
        matchedTitle = matchedTitle,
        downloadUrl = entry.url,
        displayName = entry.fileName.takeIf { it.isNotBlank() },
        seasonNumber = entry.seasonNumber,
      )
    }
    // Prefer 720p for playback (smallest good-quality file), then 1080p,
    // then 480p; a quality that missed the episode simply has no entry here.
    .sortedByDescending { animexQualityRank(it.qualityLabel) }
}

private fun animexQualityRank(qualityLabel: String): Int =
  when {
    qualityLabel.contains("720") -> 3
    qualityLabel.contains("1080") -> 2
    qualityLabel.contains("480") -> 1
    qualityLabel.contains("2160") || qualityLabel.contains("4k", ignoreCase = true) -> 0
    else -> 0
  }
