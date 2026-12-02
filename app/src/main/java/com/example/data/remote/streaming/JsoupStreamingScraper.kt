package com.example.data.remote.streaming

import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.fetchTextCancellable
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
 * Real Jsoup + Regex HTML scraper for Iranian anime streaming websites (Bolbol Jan, FilmJoo).
 * Searches using TitleMatcher across candidate titles, locates the matching episode link,
 * and extracts direct .m3u8/.mp4 streams or embedded iframe URLs with required HTTP headers.
 *
 * 1.0.10: no live provider uses this scraper any more (all three sources
 * have dedicated API clients); it is kept only because its
 * [DEFAULT_BROWSER_USER_AGENT] is shared by the clients, the connectivity
 * probe and the download worker. Delete it together with the constant's
 * move if a later round centralises the user agent elsewhere.
 *
 * Link acceptance is strict on purpose: a candidate is only kept when the
 * episode number AND the requested audio type are both evidenced in the
 * surrounding text/URL, and the opposite audio type is absent. A link whose
 * audio type cannot be evidenced is never silently relabelled as the
 * requested type — the returned [StreamLink.audioType] is the detected type
 * (falling back to the requested type only when no audio marker exists at
 * all, e.g. an embedded player iframe).
 *
 * 1.0.2: dub removed — the requested audio type is ignored and only
 * Persian-subtitled links are accepted. The dub regex is still needed: it
 * is what excludes dub-evidenced links.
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
          NetworkFailure.SourceUnavailable("عنوان معتبری برای جستجو وجود ندارد.")
        )
      }

      // 1.0.2: dub removed — whatever the caller asked for, only sub links
      // are accepted from here on.
      val effectiveAudioType = StreamAudioType.PERSIAN_SUB

      safeNetworkCall {
        // Try every title candidate as the search query in turn; only give up
        // (SourceNoMatchException) after all of them failed to match a page.
        var detailPageUrl: String? = null
        var matchedTitle: String? = null
        var successfulSearchUrl: String? = null
        for (candidate in normalizedCandidates) {
          val searchQuery = TitleMatcher.normalize(candidate).ifBlank { candidate }
          val encodedQuery = URLEncoder.encode(searchQuery, "UTF-8")
          val searchUrl =
            "${source.baseUrl.trimEnd('/')}${selectors.searchPathTemplate.format(encodedQuery)}"

          val searchHtml = fetchHtml(searchUrl = searchUrl, referer = source.baseUrl)
          val searchDoc = Jsoup.parse(searchHtml, source.baseUrl)
          val found = findBestAnimePageUrl(searchDoc, normalizedCandidates)
          if (found != null) {
            detailPageUrl = found.first
            matchedTitle = found.second
            successfulSearchUrl = searchUrl
            break
          }
          // No match for this candidate: try the next title candidate.
        }

        val detailUrl =
          detailPageUrl
            ?: throw SourceNoMatchException("عنوانی یافت نشد.")

        val detailHtml =
          fetchHtml(searchUrl = detailUrl, referer = successfulSearchUrl ?: source.baseUrl)
        val detailDoc = Jsoup.parse(detailHtml, source.baseUrl)
        extractLinksForEpisode(
          doc = detailDoc,
          rawHtml = detailHtml,
          pageUrl = detailUrl,
          source = source,
          episodeNumber = episodeNumber,
          audioType = effectiveAudioType,
          matchedTitle = matchedTitle ?: normalizedCandidates.first(),
        )
      }.let { result ->
        when (result) {
          is NetworkResult.Success -> {
            if (result.data.isEmpty()) {
              NetworkResult.Error(
                NetworkFailure.SourceUnavailable(
                  "لینک قسمتی برای قسمت $episodeNumber پیدا نشد."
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

  // 1.0.4 (group A follow-up): cancellable like the other fetchText
  // helpers — the old blocking execute() ignored coroutine cancellation,
  // so the 45 s resolve cap could not stop a hung scrape. Both callers
  // are inside suspend scrapeEpisodeStreams, so no caller changes.
  // fetchTextCancellable throws HttpStatusException for a non-2xx
  // status ("HTTP ${code}") or IllegalStateException for an empty body,
  // and the request URL is never embedded in an error (URLs can carry
  // queries).
  private suspend fun fetchHtml(searchUrl: String, referer: String): String {
    val request =
      Request.Builder()
        .url(searchUrl)
        .header("User-Agent", DEFAULT_BROWSER_USER_AGENT)
        .header("Referer", referer)
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        .header("Accept-Language", "fa-IR,fa;q=0.9,en-US;q=0.8,en;q=0.7")
        .build()

    return okHttpClient.fetchTextCancellable(request)
  }

  /**
   * Returns the best-matching detail page URL together with the scraped title
   * that actually matched, or null when nothing matches. A missing match
   * returns null — it must never silently fall back to the first result.
   */
  private fun findBestAnimePageUrl(
    doc: Document,
    titleCandidates: List<String>,
  ): Pair<String, String>? {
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
      ) ?: return null

    val url = titleToUrl.firstOrNull { it.first == bestMatch.candidateTitle }?.second
      ?: return null
    return url to bestMatch.candidateTitle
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

    val episodeMatchers =
      listOf(
        Regex("""(?:قسمت|ep(?:isode)?|e)\s*0?$episodeNumber\b""", RegexOption.IGNORE_CASE),
        Regex("""[_\-/.]0?$episodeNumber(?:[_\-/.]|$)"""),
        Regex("""s\d+e0?$episodeNumber\b""", RegexOption.IGNORE_CASE),
      )

    /** True when [context] evidences the requested audio type (and never the opposite one). */
    fun matchesAudio(context: String): Boolean =
      audioType == StreamAudioType.RAW || detectAudioType(context) == audioType

    fun addCandidate(
      url: String,
      hint: String,
      isDirect: Boolean,
      contextForAudio: String = hint,
    ) {
      val clean = url.trim().replace("\\/", "/")
      if (!clean.startsWith("http") || !seenUrls.add(clean)) return
      val quality = detectQuality(hint, clean)
      // Report the type actually detected in the link context, not the
      // requested type; only fall back to the requested type when the context
      // carries no audio marker at all (e.g. an embed iframe).
      val detectedAudio = detectAudioType(contextForAudio) ?: audioType
      results.add(
        StreamLink(
          url = clean,
          qualityLabel = quality,
          isDirectHlsOrVideo = isDirect,
          audioType = detectedAudio,
          source = source,
          headers = headers,
          matchedTitle = matchedTitle,
        )
      )
    }

    // 1. Scan anchor/video elements matching episode & direct video extensions.
    // Strict: video file AND episode match AND audio match. No episode-1
    // bypass and no "accept anything while results are empty" fallback.
    doc.select(selectors.episodeLinkSelector).forEach { el ->
      val url = el.absUrl("href").ifBlank { el.absUrl("src") }
      val contextText = "${el.text()} ${el.attr("title")} ${el.parent()?.text().orEmpty()} $url"
      val isVideoFile = DIRECT_VIDEO_EXTENSION_REGEX.containsMatchIn(url)
      val matchesEpisode = episodeMatchers.any { it.containsMatchIn(contextText) }

      if (isVideoFile && matchesEpisode && matchesAudio(contextText)) {
        addCandidate(url = url, hint = contextText, isDirect = true)
      }
    }

    // 2. Regex sweep across raw HTML & inline <script> blocks for HLS .m3u8 and .mp4 streams.
    // Strict: episode AND audio must both match the surrounding context.
    M3U8_URL_REGEX.findAll(rawHtml).forEach { match ->
      val url = match.value
      val start = (match.range.first - 120).coerceAtLeast(0)
      val end = (match.range.last + 120).coerceAtMost(rawHtml.length)
      val context = rawHtml.substring(start, end)
      val matchesEpisode = episodeMatchers.any { it.containsMatchIn(context) }
      if (matchesEpisode && matchesAudio(context)) {
        addCandidate(url = url, hint = context, isDirect = true)
      }
    }

    MP4_URL_REGEX.findAll(rawHtml).forEach { match ->
      val url = match.value
      val start = (match.range.first - 120).coerceAtLeast(0)
      val end = (match.range.last + 120).coerceAtMost(rawHtml.length)
      val context = rawHtml.substring(start, end)
      val matchesEpisode = episodeMatchers.any { it.containsMatchIn(context) }
      if (matchesEpisode && matchesAudio(context)) {
        addCandidate(url = url, hint = context, isDirect = true)
      }
    }

    // 3. Fallback: extract embedded player <iframe> URLs for Ad-blocking WebView playback.
    // Kept, but gated like the rest: the embed URL/text must evidence the
    // episode and the requested audio type, otherwise it is skipped.
    if (results.none { it.isDirectHlsOrVideo }) {
      doc.select("iframe[src], iframe[data-src]").forEach { iframe ->
        val embedUrl =
          iframe.absUrl("src").ifBlank { iframe.absUrl("data-src") }
        if (!embedUrl.startsWith("http") || AD_IFRAME_HOST_REGEX.containsMatchIn(embedUrl)) return@forEach
        val context = "$embedUrl ${iframe.text()} ${iframe.attr("title")}"
        val matchesEpisode = episodeMatchers.any { it.containsMatchIn(context) }
        if (matchesEpisode && matchesAudio(context)) {
          addCandidate(
            url = embedUrl,
            hint = "auto",
            isDirect = false,
            contextForAudio = context,
          )
        }
      }
    }

    return results.sortedWith(
      compareByDescending<StreamLink> { it.isDirectHlsOrVideo }
        .thenByDescending { qualityRank(it.qualityLabel) }
    )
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

  /** Numeric quality rank for sorting; "auto"/"standard" (unknown) rank 0. */
  private fun qualityRank(qualityLabel: String): Int =
    when {
      qualityLabel.contains("2160") || qualityLabel.contains("4k", ignoreCase = true) -> 2160
      qualityLabel.contains("1080") -> 1080
      qualityLabel.contains("720") -> 720
      qualityLabel.contains("480") -> 480
      qualityLabel.contains("360") -> 360
      else -> 0
    }

  /**
   * Detects the audio type evidenced by [contextText], or null when the
   * context evidences neither type or both (ambiguous). Word boundaries are
   * Unicode letter/number lookarounds, not `\b`: `\b` is ASCII-only in Java
   * regex and never matches around Persian words. Note that bare "farsi"
   * deliberately does NOT count as dub — it usually reads "زیرنویس فارسی"
   * (Persian subtitle).
   */
  private fun detectAudioType(contextText: String): StreamAudioType? {
    val hasDub = DUB_AUDIO_REGEX.containsMatchIn(contextText)
    val hasSub = SUB_AUDIO_REGEX.containsMatchIn(contextText)
    return when {
      hasDub && !hasSub -> StreamAudioType.PERSIAN_DUB
      hasSub && !hasDub -> StreamAudioType.PERSIAN_SUB
      else -> null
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

    // Unicode-aware "word boundaries": (?<![\p{L}\p{N}]) / (?![\p{L}\p{N}]).
    // Plain \b is ASCII-only and fails around Persian words.
    private val DUB_AUDIO_REGEX =
      Regex("""(?<![\p{L}\p{N}])(dubbed|دوبله)(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    private val SUB_AUDIO_REGEX =
      Regex(
        """(?<![\p{L}\p{N}])(subtitle|زیرنویس|softsub|hardsub)(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
      )
  }
}
