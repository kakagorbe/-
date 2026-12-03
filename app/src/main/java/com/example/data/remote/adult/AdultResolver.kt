package com.example.data.remote.adult

import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.SourceIds
import com.example.data.remote.streaming.StreamAudioType
import com.example.data.remote.streaming.StreamLink
import com.example.data.remote.streaming.StreamingSource
import com.example.data.remote.streaming.TitleNormalizer
import com.example.data.remote.streaming.normalizeQualityLabel
import com.example.domain.model.Anime
import com.example.domain.model.Episode
import kotlinx.coroutines.CancellationException

/**
 * Adults-section resolver (1.0.17).
 *
 * Feeds come from the Hanime guest catalog only (no WatchHentai feed in
 * this round). Stream resolution tries Hanime first (WASM-signed
 * handshake, guest streams only, capped at 720p) and falls back to
 * WatchHentai (single direct MP4 per episode) when Hanime is unavailable.
 *
 * Subtitles: none on Hanime, burned-in only on WatchHentai — subtitleUrl
 * stays null for both, never faked. 1080p is never offered.
 *
 * Every suspend function returns a [NetworkResult] (or a boolean) and
 * never throws, except for coroutine cancellation, which is rethrown.
 *
 * Depends on the parallel round's additions, which do not exist yet in
 * this stage: [SourceIds.hanimeDomainId]/[SourceIds.hanimeId] and
 * [StreamingSource.HANIME]/[StreamingSource.WATCHHENTAI]. They are
 * imported and used as specified, not redefined here.
 */
data class AdultFeeds(
  val trending: List<Anime>,
  val newest: List<Anime>,
)

class AdultResolver(
  private val hanime: HanimeApiClient,
  private val watchHentai: WatchHentaiApiClient,
  private val signer: HanimeWebSigner?,
) {
  /** VPN-gate probe: true only when the Hanime guest dump answers. */
  suspend fun probeReachability(): Boolean {
    return try {
      hanime.probeReachability()
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      false
    }
  }

  suspend fun fetchFeeds(): NetworkResult<AdultFeeds> {
    return try {
      when (val result = hanime.fetchCatalog()) {
        is NetworkResult.Error -> NetworkResult.Error(result.failure)
        is NetworkResult.Success -> {
          val items = result.data
          val trending =
            items.sortedByDescending { it.views }.take(20).map { it.toAnime() }
          val newest =
            items.sortedByDescending { it.releasedAtUnix }.take(20)
              .map { it.toAnime() }
          NetworkResult.Success(
            AdultFeeds(trending = trending, newest = newest),
            result.fromCache,
          )
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(NetworkFailure.Unknown(e))
    }
  }

  suspend fun fetchDetails(animeId: Int): NetworkResult<Anime> {
    return try {
      val rawId =
        SourceIds.hanimeId(animeId)
          ?: return NetworkResult.Error(NetworkFailure.NotFound())
      val item = findItem(rawId)
        ?: return NetworkResult.Error(NetworkFailure.NotFound())
      NetworkResult.Success(item.toAnime())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(NetworkFailure.Unknown(e))
    }
  }

  suspend fun resolveStreams(
    anime: Anime,
    episodeNumber: Int,
    seasonNumber: Int?,
  ): NetworkResult<ResolvedStreamsResult> {
    return try {
      // Adult entries are single-episode titles with no season data, so
      // seasonNumber is accepted for signature compatibility and ignored.
      val rawId = SourceIds.hanimeId(anime.id)
      val item = rawId?.let { findItem(it) }
        ?: return NetworkResult.Error(NetworkFailure.NotFound())
      val hanimeAttempt = tryHanime(anime, item)
      if (hanimeAttempt is NetworkResult.Success) return hanimeAttempt
      val fallback = tryWatchHentai(anime, episodeNumber)
      if (fallback is NetworkResult.Success) return fallback
      hanimeAttempt
        ?: NetworkResult.Error(NetworkFailure.Unknown())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(NetworkFailure.Unknown(e))
    }
  }

  /**
   * Hanime path. Returns null when it must be skipped (no signer, or the
   * signer produced no signature); otherwise the handshake result — a
   * Success only when at least one playable guest link at or below 720p
   * came back.
   */
  private suspend fun tryHanime(
    anime: Anime,
    item: HanimeItem,
  ): NetworkResult<ResolvedStreamsResult>? {
    return try {
      val signature = signer?.sign() ?: return null
      // A CSRF failure must not block the handshake: null means "omit header".
      val csrfToken = hanime.fetchCsrfToken()
      when (
        val result =
          hanime.handshakeStreams(
            slug = item.slug,
            signature = signature.signature,
            time = signature.time,
            csrfToken = csrfToken,
          )
      ) {
        is NetworkResult.Error -> result
        is NetworkResult.Success -> {
          val links =
            result.data
              .filter { it.isGuestAllowed && it.height in 1..720 }
              .sortedByDescending { it.height }
              .map { stream ->
                StreamLink(
                  url = stream.src,
                  qualityLabel = normalizeQualityLabel("${stream.height}p"),
                  isDirectHlsOrVideo = true,
                  audioType = StreamAudioType.PERSIAN_SUB,
                  source = StreamingSource.HANIME,
                  headers =
                    mapOf(
                      "Referer" to "https://hanime.tv/",
                      "User-Agent" to CHROME_USER_AGENT,
                    ),
                  matchedTitle = anime.displayTitle,
                  downloadUrl = stream.src,
                  subtitleUrl = null,
                  audioLanguage = "ja",
                )
              }
          if (links.isEmpty()) {
            NetworkResult.Error(NetworkFailure.SourceUnavailable())
          } else {
            NetworkResult.Success(
              ResolvedStreamsResult(
                links = links,
                activeSource = StreamingSource.HANIME,
                attemptedSources = listOf(StreamingSource.HANIME),
              ),
            )
          }
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      NetworkResult.Error(NetworkFailure.Unknown(e))
    }
  }

  /**
   * WatchHentai fallback. Returns null on any step failing; on success a
   * single "Auto" link (one MP4 per episode — no resolution is ever
   * invented for this source).
   */
  private suspend fun tryWatchHentai(
    anime: Anime,
    episodeNumber: Int,
  ): NetworkResult<ResolvedStreamsResult>? {
    return try {
      val series =
        when (val result = watchHentai.searchSeries(anime.displayTitle)) {
          is NetworkResult.Error -> return null
          is NetworkResult.Success -> result.data
        }
      if (series.isEmpty()) return null
      val best =
        series.maxByOrNull { TitleNormalizer.score(anime.displayTitle, it.title) }
          ?: return null
      val episodes =
        when (val result = watchHentai.fetchSeriesEpisodes(best.url)) {
          is NetworkResult.Error -> return null
          is NetworkResult.Success -> result.data
        }
      val episode =
        episodes.firstOrNull { it.number == episodeNumber }
          ?: episodes.firstOrNull()
          ?: return null
      val mp4 =
        when (val result = watchHentai.fetchEpisodeMp4(episode.url)) {
          is NetworkResult.Error -> return null
          is NetworkResult.Success -> result.data
        }
      if (mp4.isBlank()) return null
      val link =
        StreamLink(
          url = mp4,
          qualityLabel = "Auto",
          isDirectHlsOrVideo = true,
          audioType = StreamAudioType.PERSIAN_SUB,
          source = StreamingSource.WATCHHENTAI,
          headers =
            mapOf(
              "Referer" to "https://watchhentai.net/",
              "User-Agent" to CHROME_USER_AGENT,
            ),
          matchedTitle = anime.displayTitle,
          downloadUrl = mp4,
          subtitleUrl = null,
          audioLanguage = null,
        )
      NetworkResult.Success(
        ResolvedStreamsResult(
          links = listOf(link),
          activeSource = StreamingSource.WATCHHENTAI,
          attemptedSources =
            listOf(StreamingSource.HANIME, StreamingSource.WATCHHENTAI),
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
  }

  private suspend fun findItem(rawId: Int): HanimeItem? {
    return try {
      val cached = hanime.cachedCatalog()?.firstOrNull { it.id == rawId }
      if (cached != null) return cached
      when (val result = hanime.fetchCatalog()) {
        is NetworkResult.Success -> result.data.firstOrNull { it.id == rawId }
        is NetworkResult.Error -> null
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
  }

  private fun HanimeItem.toAnime(): Anime {
    val domainId = SourceIds.hanimeDomainId(id)
    return Anime(
      id = domainId,
      romajiTitle = name,
      displayTitle = name,
      synonyms = listOf(slug),
      description = description.takeIf { it.isNotBlank() },
      episodesCount = 1,
      genres = tags.take(6),
      countryOfOrigin = null,
      coverImageUrl = posterUrl.ifBlank { coverUrl }.takeIf { it.isNotBlank() },
      episodes =
        listOf(
          Episode(
            animeId = domainId,
            episodeNumber = parseEpisodeNumber(slug),
            // Same as Animex: no per-episode title is known, so the title
            // stays blank and the UI shows the episode number instead.
            title = "",
          ),
        ),
    )
  }

  private fun parseEpisodeNumber(slug: String): Int =
    Regex("-(\\d+)$").find(slug)?.groupValues?.getOrNull(1)?.toIntOrNull()
      ?: 1
}
