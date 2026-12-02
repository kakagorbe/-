package com.example.data.remote.jikan

import com.example.data.remote.common.fetchTextCancellable
import com.example.data.remote.streaming.TitleMatcher
import java.net.URLEncoder
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * 1.0.5: MAL id lookup (Jikan).
 *
 * Only used when the anime has no MAL id of its own: the AniList
 * details already carry `idMal` for almost every title, so this is a
 * fallback, not the main path (see PlayerActivity.resolveMalId).
 *
 * Open API, no auth: `GET https://api.jikan.moe/v4/anime?q={query}&limit=4`.
 * Shape (per the Jikan docs — not live-checked from this sandbox):
 * `{"data":[{"mal_id":5114,"title":"...","title_english":"...",
 * "title_japanese":"...","titles":[{"type":"Default","title":"..."}, ...],
 * "title_synonyms":["..."], ...}], "pagination":{...}}`.
 * The best match is picked with the same gates as
 * [TitleMatcher.findBestMatch] (similarity >= 0.80, season-key
 * agreement, at least one shared token of length >= 3, token
 * similarity >= 0.5) — a loose "first result" would happily return
 * the wrong season / similarly-named show.
 *
 * Never throws and never surfaces an error: any failure (no network,
 * timeout, HTTP error — Jikan rate-limits at 3 req/s, 60/min —
 * unexpected JSON, no match above threshold) is null, so the player
 * simply shows no skip button. Uses the streaming OkHttp client and
 * the shared cancellable fetch helper; no new dependency (org.json,
 * like FilmjooApiClient).
 */
class JikanApiClient(
  private val okHttpClient: OkHttpClient,
) {

  /**
   * The MAL id of the best title match for [query], or null when there
   * is none (or the lookup failed). [query] is the anime's display
   * title as the player knows it (Romaji/English); a Persian query
   * cannot match Jikan's Latin titles and returns null.
   */
  suspend fun findMalId(query: String): Int? {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return null
    val encoded = URLEncoder.encode(trimmed, Charsets.UTF_8.name())
    val url = "https://api.jikan.moe/v4/anime?q=$encoded&limit=4"
    val body =
      withTimeoutOrNull(FETCH_TIMEOUT_MS) {
        runCatching {
          val request = Request.Builder().url(url).get().build()
          okHttpClient.fetchTextCancellable(request)
        }.getOrNull()
      } ?: return null
    return runCatching { parseBestMatch(trimmed, body) }.getOrNull()
  }

  private fun parseBestMatch(query: String, body: String): Int? {
    val data = JSONObject(body).optJSONArray("data") ?: return null
    val querySeasonKey = TitleMatcher.extractSeasonKey(query)
    var bestMalId: Int? = null
    var bestScore = 0.0
    for (i in 0 until data.length()) {
      val item = data.optJSONObject(i) ?: continue
      val malId = item.optInt("mal_id", 0)
      if (malId <= 0) continue
      val titles = collectTitles(item)
      for (title in titles) {
        // Same season gate as TitleMatcher.findBestMatch: both sides
        // known and different => not a match; either side unknown is fine.
        val titleSeasonKey = TitleMatcher.extractSeasonKey(title)
        if (
          querySeasonKey != null && titleSeasonKey != null && querySeasonKey != titleSeasonKey
        ) {
          continue
        }
        val score = TitleMatcher.similarity(query, title)
        if (score < MATCH_THRESHOLD) continue
        val normQuery = TitleMatcher.normalize(query)
        val normTitle = TitleMatcher.normalize(title)
        val sharedSignificant =
          normQuery.split(' ').filter { it.length >= 3 }.toSet()
            .intersect(normTitle.split(' ').filter { it.length >= 3 }.toSet())
        if (sharedSignificant.isEmpty()) continue
        if (TitleMatcher.tokenSimilarity(normQuery, normTitle) < MIN_TOKEN_SIMILARITY) continue
        if (score > bestScore) {
          bestScore = score
          bestMalId = malId
        }
      }
    }
    return bestMalId
  }

  /** Every Latin title spelling Jikan offers for one result. */
  private fun collectTitles(item: JSONObject): List<String> {
    val titles = mutableListOf<String>()
    item.optString("title").takeIf { it.isNotBlank() }?.let(titles::add)
    item.optString("title_english").takeIf { it.isNotBlank() }?.let(titles::add)
    val variants = item.optJSONArray("titles")
    if (variants != null) {
      for (i in 0 until variants.length()) {
        variants.optJSONObject(i)?.optString("title")?.takeIf { it.isNotBlank() }?.let(titles::add)
      }
    }
    val synonyms = item.optJSONArray("title_synonyms")
    if (synonyms != null) {
      for (i in 0 until synonyms.length()) {
        synonyms.optString(i)?.takeIf { it.isNotBlank() }?.let(titles::add)
      }
    }
    return titles.distinct()
  }

  companion object {
    // One small search per episode at most, in the background; 10 s
    // bounds a stuck call. (Jikan's own limit is 3 req/s, 60/min —
    // a single lookup per episode is far below it.)
    private const val FETCH_TIMEOUT_MS = 10_000L
    private const val MATCH_THRESHOLD = 0.80
    private const val MIN_TOKEN_SIMILARITY = 0.5
  }
}
