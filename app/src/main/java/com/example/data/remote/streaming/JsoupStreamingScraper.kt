package com.example.data.remote.streaming

import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.safeNetworkCall
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

data class SourceScraperSelectors(
  val searchPathTemplate: String = "/?s=%s",
  val searchResultSelector: String = "article a[href], .post-title a[href], h2 a[href], h3 a[href]",
  val episodeLinkSelector: String = "a[href], .episode-item a[href], .btn-download[href], source[src], video source[src]",
)

/**
 * Real Jsoup + Regex HTML scraper for Iranian anime streaming websites (Delfan, Bolbol Jan, FilmJoo).
 * Searches using TitleMatcher across candidate titles, locates the matching episode link,
 * and extracts direct .m3u8/.mp4 streams or embedded iframe URLs with required HTTP headers.
 */
class JsoupStreamingScraper(
  private val okHttpClient: OkHttpClient,
  private val selectors: SourceScraperSelectors = SourceScraperSelectors(),
) {

  suspend fun scrapeEpisodeStreams(
    source: StreamingSource,
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
  ): NetworkResult<List<StreamLink>> =
    withContext(Dispatchers.IO) {
      val normalizedCandidates =
        titleCandidates.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
      if (normalizedCandidates.isEmpty()) {
        return@withContext NetworkResult.Error(
          NetworkFailure.SourceUnavailable("عنوان معتبری برای جستجو در ${source.persianName} وجود ندارد.")
        )
      }

      safeNetworkCall {
        val searchQuery = TitleMatcher.normalize(normalizedCandidates.first())
          .ifBlank { normalizedCandidates.first() }
        val encodedQuery = URLEncoder.encode(searchQuery, "UTF-8")
        val searchUrl =
          "${source.baseUrl.trimEnd('/')}${selectors.searchPathTemplate.format(encodedQuery)}"

        val searchHtml = fetchHtml(searchUrl = searchUrl, referer = source.baseUrl)
        val searchDoc = Jsoup.parse(searchHtml, source.baseUrl)
        val detailPageUrl =
          findBestAnimePageUrl(searchDoc, normalizedCandidates)
            ?: throw SourceNoMatchException("عنوانی در ${source.persianName} یافت نشد.")

        val detailHtml = fetchHtml(searchUrl = detailPageUrl, referer = searchUrl)
        val detailDoc = Jsoup.parse(detailHtml, source.baseUrl)
        extractLinksForEpisode(
          doc = detailDoc,
          rawHtml = detailHtml,
          pageUrl = detailPageUrl,
          source = source,
          episodeNumber = episodeNumber,
          audioType = audioType,
          matchedTitle = searchQuery,
        )
      }.let { result ->
        when (result) {
          is NetworkResult.Success -> {
            if (result.data.isEmpty()) {
              NetworkResult.Error(
                NetworkFailure.SourceUnavailable(
                  "لینک قسمتی برای قسمت $episodeNumber در ${source.persianName} پیدا نشد."
                )
              )
            } else {
              result
            }
          }
          is NetworkResult.Error -> {
            val cause = result.failure.cause
            if (cause is SourceNoMatchException) {
              NetworkResult.Error(NetworkFailure.SourceUnavailable(cause.message))
            } else {
              result
            }
          }
        }
      }
    }

  private fun fetchHtml(searchUrl: String, referer: String): String {
    val request =
      Request.Builder()
        .url(searchUrl)
        .header("User-Agent", DEFAULT_BROWSER_USER_AGENT)
        .header("Referer", referer)
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        .header("Accept-Language", "fa-IR,fa;q=0.9,en-US;q=0.8,en;q=0.7")
        .build()

    okHttpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) {
        throw IllegalStateException("HTTP ${response.code} from $searchUrl")
      }
      return response.body?.string().orEmpty()
    }
  }

  private fun findBestAnimePageUrl(
    doc: Document,
    titleCandidates: List<String>,
  ): String? {
    val anchors = doc.select(selectors.searchResultSelector)
    if (anchors.isEmpty()) return null

    val titleToUrl =
      anchors
        .mapNotNull { element ->
          val href = element.absUrl("href").takeIf { it.startsWith("http") } ?: return@mapNotNull null
          val label = element.text().ifBlank { element.attr("title") }.trim()
          if (label.isBlank()) return@mapNotNull null
          label to href
        }
        .distinctBy { it.second }

    if (titleToUrl.isEmpty()) return null

    val bestMatch =
      TitleMatcher.findBestMatch(
        aniListTitleCandidates = titleCandidates,
        scrapedTitles = titleToUrl.map { it.first },
      )

    return if (bestMatch != null) {
      titleToUrl.firstOrNull { it.first == bestMatch.candidateTitle }?.second
    } else {
      titleToUrl.firstOrNull()?.second
    }
  }

  private fun extractLinksForEpisode(
    doc: Document,
    rawHtml: String,
    pageUrl: String,
    source: StreamingSource,
    episodeNumber: Int,
    audioType: StreamAudioType,
    matchedTitle: String,
  ): List<StreamLink> {
    val headers =
      mapOf(
        "Referer" to pageUrl,
        "User-Agent" to DEFAULT_BROWSER_USER_AGENT,
      )
    val results = mutableListOf<StreamLink>()
    val seenUrls = mutableSetOf<String>()

    val epPadded = episodeNumber.toString().padStart(2, '0')
    val episodeMatchers =
      listOf(
        Regex("""(?:قسمت|ep(?:isode)?|e)\s*0?$episodeNumber\b""", RegexOption.IGNORE_CASE),
        Regex("""[_\-/.]0?$episodeNumber(?:[_\-/.]|$)"""),
        Regex("""s\d+e0?$episodeNumber\b""", RegexOption.IGNORE_CASE),
      )

    val audioKeywords =
      when (audioType) {
        StreamAudioType.PERSIAN_DUB -> listOf("دوبله", "dub", "farsi")
        StreamAudioType.PERSIAN_SUB -> listOf("زیرنویس", "sub", "softsub", "hardsub")
        StreamAudioType.RAW -> emptyList()
      }

    fun addCandidate(url: String, hint: String, isDirect: Boolean) {
      val clean = url.trim().replace("\\/", "/")
      if (!clean.startsWith("http") || !seenUrls.add(clean)) return
      val quality = detectQuality(hint, clean)
      results.add(
        StreamLink(
          url = clean,
          qualityLabel = quality,
          isDirectHlsOrVideo = isDirect,
          audioType = audioType,
          source = source,
          headers = headers,
          matchedTitle = matchedTitle,
        )
      )
    }

    // 1. Scan anchor/video elements matching episode & direct video extensions
    doc.select(selectors.episodeLinkSelector).forEach { el ->
      val url = el.absUrl("href").ifBlank { el.absUrl("src") }
      val contextText = "${el.text()} ${el.attr("title")} ${el.parent()?.text().orEmpty()} $url"
      val isVideoFile = DIRECT_VIDEO_EXTENSION_REGEX.containsMatchIn(url)
      val matchesEpisode = episodeMatchers.any { it.containsMatchIn(contextText) }
      val matchesAudio =
        audioKeywords.isEmpty() || audioKeywords.any { contextText.contains(it, ignoreCase = true) }

      if (isVideoFile && (matchesEpisode || episodeNumber == 1)) {
        if (matchesAudio || results.isEmpty()) {
          addCandidate(url = url, hint = contextText, isDirect = true)
        }
      }
    }

    // 2. Regex sweep across raw HTML & inline <script> blocks for HLS .m3u8 and .mp4 streams
    M3U8_URL_REGEX.findAll(rawHtml).forEach { match ->
      val url = match.value
      val start = (match.range.first - 120).coerceAtLeast(0)
      val end = (match.range.last + 120).coerceAtMost(rawHtml.length)
      val context = rawHtml.substring(start, end)
      if (episodeMatchers.any { it.containsMatchIn(context) } || results.isEmpty()) {
        addCandidate(url = url, hint = context, isDirect = true)
      }
    }

    MP4_URL_REGEX.findAll(rawHtml).forEach { match ->
      val url = match.value
      val start = (match.range.first - 120).coerceAtLeast(0)
      val end = (match.range.last + 120).coerceAtMost(rawHtml.length)
      val context = rawHtml.substring(start, end)
      if (episodeMatchers.any { it.containsMatchIn(context) } || episodeNumber == 1 || results.isEmpty()) {
        addCandidate(url = url, hint = context, isDirect = true)
      }
    }

    // 3. Fallback: extract embedded player <iframe> URLs for Ad-blocking WebView playback
    if (results.none { it.isDirectHlsOrVideo }) {
      doc.select("iframe[src], iframe[data-src]").forEach { iframe ->
        val embedUrl =
          iframe.absUrl("src").ifBlank { iframe.absUrl("data-src") }
        if (embedUrl.startsWith("http") && !AD_IFRAME_HOST_REGEX.containsMatchIn(embedUrl)) {
          addCandidate(
            url = embedUrl,
            hint = "auto",
            isDirect = false,
          )
        }
      }
    }

    return results.sortedByDescending { it.isDirectHlsOrVideo }
  }

  private fun detectQuality(hint: String, url: String): String {
    val combined = "$hint $url"
    return when {
      combined.contains("2160") || combined.contains("4k", ignoreCase = true) -> "4K"
      combined.contains("1080") -> "1080p"
      combined.contains("720") -> "720p"
      combined.contains("480") -> "480p"
      combined.contains("360") -> "360p"
      url.contains(".m3u8", ignoreCase = true) || hint.equals("auto", ignoreCase = true) -> "auto"
      else -> "standard"
    }
  }

  private class SourceNoMatchException(message: String) : Exception(message)

  companion object {
    const val DEFAULT_BROWSER_USER_AGENT =
      "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    private val DIRECT_VIDEO_EXTENSION_REGEX =
      Regex("""\.(m3u8|mp4|mkv|webm)(\?.*)?$""", RegexOption.IGNORE_CASE)
    private val M3U8_URL_REGEX =
      Regex("""https?:\\/\\/[^\s"'<>\\]+\.m3u8[^\s"'<>\\]*|https?://[^\s"'<>]+\.m3u8[^\s"'<>]*""", RegexOption.IGNORE_CASE)
    private val MP4_URL_REGEX =
      Regex("""https?:\\/\\/[^\s"'<>\\]+\.mp4[^\s"'<>\\]*|https?://[^\s"'<>]+\.mp4[^\s"'<>]*""", RegexOption.IGNORE_CASE)
    private val AD_IFRAME_HOST_REGEX =
      Regex("""doubleclick|googlesyndication|adservice|popads|yektanet|sanjagh""", RegexOption.IGNORE_CASE)
  }
}
