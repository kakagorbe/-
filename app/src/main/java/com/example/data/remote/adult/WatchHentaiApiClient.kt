package com.example.data.remote.adult

import com.example.data.remote.common.HttpStatusException
import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.fetchTextCancellable
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import org.jsoup.Jsoup

/**
 * WatchHentai fallback client (1.0.17, adults section).
 *
 * Plain HTML scraping of a WordPress/DooPlay site: search -> series page ->
 * episode page -> player page -> JSON-LD VideoObject `contentUrl` (direct
 * MP4). No auth, no handshake. One MP4 per episode, no quality ladder, no
 * separate subtitle files (subtitles are burned into the video when the
 * title is a subbed one) — the resolver therefore exposes it as a single
 * "Auto" quality and never invents a resolution label.
 *
 * Every suspend function returns a [NetworkResult] and never throws,
 * except for coroutine cancellation, which is rethrown.
 */
private const val WATCHHENTAI_BASE = "https://watchhentai.net"

data class WatchHentaiSeries(
  val slug: String,
  val title: String,
  val url: String,
  val posterUrl: String?,
)

data class WatchHentaiEpisode(
  val number: Int,
  val title: String,
  val url: String,
  val thumbUrl: String?,
)

/** 1.0.28 (Fix 3): one loose episode video from the search page's Videos tab. */
data class WatchHentaiVideo(
  val slug: String,
  val title: String,
  val url: String,
  val episodeNumber: Int,
)

class WatchHentaiApiClient(
  private val okHttpClient: OkHttpClient,
) {
  /** Search series by title; results deduped by URL, in page order. */
  suspend fun searchSeries(query: String): NetworkResult<List<WatchHentaiSeries>> {
    return try {
      val url = "$WATCHHENTAI_BASE/?s=" + URLEncoder.encode(query, "UTF-8")
      val doc = Jsoup.parse(fetchHtml(url), url)
      val byUrl = LinkedHashMap<String, WatchHentaiSeries>()
      for (element in doc.select("a[href*=\"/series/\"]")) {
        val link = element.absUrl("href").substringBefore("#").trim()
        if (link.isBlank() || !link.contains("/series/")) continue
        val title = element.attr("title").ifBlank { element.text() }.trim()
        if (title.isBlank()) continue
        val poster =
          element.selectFirst("img")?.absUrl("src")?.takeIf { it.isNotBlank() }
            ?: element.parent()?.selectFirst("img")?.absUrl("src")
              ?.takeIf { it.isNotBlank() }
        byUrl.getOrPut(link) {
          WatchHentaiSeries(
            slug = link.substringAfter("/series/").trim('/'),
            title = title,
            url = link,
            posterUrl = poster,
          )
        }
      }
      NetworkResult.Success(byUrl.values.toList())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(mapFailure(e))
    }
  }

  /**
   * 1.0.28 (Fix 3): loose episode videos from a search page (the
   * Videos tab). The series path misses titles that have no series
   * page; their videos still carry the `-episode-N` slug, so the
   * episode number parses the same way as [fetchSeriesEpisodes].
   * The bare `/videos/` index link (no slug) is skipped, and so is
   * any video whose slug carries no episode number.
   */
  suspend fun searchVideos(query: String): NetworkResult<List<WatchHentaiVideo>> {
    return try {
      val url = "$WATCHHENTAI_BASE/?s=" + URLEncoder.encode(query, "UTF-8")
      val doc = Jsoup.parse(fetchHtml(url), url)
      val byUrl = LinkedHashMap<String, WatchHentaiVideo>()
      for (element in doc.select("a[href*=\"/videos/\"]")) {
        val link = element.absUrl("href").substringBefore("#").trim()
        if (link.isBlank() || !link.contains("/videos/")) continue
        val slug = link.substringAfter("/videos/").trim('/')
        if (slug.isBlank()) continue
        val number =
          Regex("-episode-(\\d+)").find(link)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: continue
        val title = element.attr("title").ifBlank { element.text() }.trim()
        if (title.isBlank()) continue
        byUrl.getOrPut(link) {
          WatchHentaiVideo(
            slug = slug,
            title = title,
            url = link,
            episodeNumber = number,
          )
        }
      }
      NetworkResult.Success(byUrl.values.toList())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(mapFailure(e))
    }
  }

  /** Episode cards of one series page, sorted by episode number. */
  suspend fun fetchSeriesEpisodes(
    seriesUrl: String,
  ): NetworkResult<List<WatchHentaiEpisode>> {
    return try {
      val doc = Jsoup.parse(fetchHtml(seriesUrl), seriesUrl)
      val numberRegex = Regex("-episode-(\\d+)")
      val byUrl = LinkedHashMap<String, WatchHentaiEpisode>()
      for (element in doc.select("a[href*=\"/videos/\"]")) {
        val link = element.absUrl("href").substringBefore("#").trim()
        if (link.isBlank() || !link.contains("/videos/")) continue
        val number =
          numberRegex.find(link)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: continue
        val title = element.attr("title").ifBlank { element.text() }.trim()
        val thumb =
          element.selectFirst("img")?.absUrl("src")?.takeIf { it.isNotBlank() }
        byUrl.getOrPut(link) {
          WatchHentaiEpisode(
            number = number,
            title = title,
            url = link,
            thumbUrl = thumb,
          )
        }
      }
      NetworkResult.Success(byUrl.values.sortedBy { it.number })
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(mapFailure(e))
    }
  }

  /**
   * Direct MP4 for one episode page: primary player URL (fallback:
   * alternate player URL) -> player page -> JSON-LD VideoObject
   * `contentUrl`. Empty/missing is an error, never an empty string.
   */
  suspend fun fetchEpisodeMp4(episodeUrl: String): NetworkResult<String> {
    return try {
      val doc = Jsoup.parse(fetchHtml(episodeUrl), episodeUrl)
      val playerUrl =
        doc.selectFirst("[data-primary-player-url]")
          ?.attr("data-primary-player-url")?.takeIf { it.isNotBlank() }
          ?: doc.selectFirst("[data-alternate-player-url]")
            ?.attr("data-alternate-player-url")?.takeIf { it.isNotBlank() }
          ?: return NetworkResult.Error(NetworkFailure.NotFound())
      val playerHtml = fetchHtml(playerUrl)
      val contentUrl = parseJsonLdContentUrl(playerHtml)
        ?: return NetworkResult.Error(NetworkFailure.NotFound())
      NetworkResult.Success(contentUrl)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(mapFailure(e))
    }
  }

  private suspend fun fetchHtml(url: String): String {
    val request =
      Request.Builder()
        .url(url)
        .header(
          "Accept",
          "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        )
        .header("User-Agent", CHROME_USER_AGENT)
        .header("Referer", "$WATCHHENTAI_BASE/")
        .build()
    return okHttpClient.fetchTextCancellable(request)
  }

  private fun parseJsonLdContentUrl(html: String): String? {
    val doc = Jsoup.parse(html)
    for (script in doc.select("script[type=\"application/ld+json\"]")) {
      val url =
        try {
          JSONObject(script.data()).optString("contentUrl")
            .takeIf { it.isNotBlank() }
        } catch (_: Exception) {
          null
        }
      if (url != null) return url
    }
    return Regex("\"contentUrl\"\\s*:\\s*\"([^\"]+)\"")
      .find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
  }

  private fun mapFailure(e: Exception): NetworkFailure =
    when (e) {
      is UnknownHostException -> NetworkFailure.NoInternet(e)
      is SocketTimeoutException -> NetworkFailure.Timeout(e)
      is HttpStatusException ->
        when (e.code) {
          404 -> NetworkFailure.NotFound(e)
          429 -> NetworkFailure.RateLimited(null, e)
          else -> NetworkFailure.HttpError(e.code, e.message, e)
        }
      is JSONException -> NetworkFailure.ParsingError(e)
      is IOException -> NetworkFailure.NoInternet(e)
      else -> NetworkFailure.Unknown(e)
    }
}
