package com.example.data.remote.streaming

import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * Contract for Iranian anime streaming source extractors (Filmjoo, Bolbol Jan,
 * animex, Delfan).
 *
 * Sources are tried in priority order: Filmjoo's open JSON API first, Bolbol
 * Jan's search index second, animex's open app API third, Delfan last
 * (blocked — no verified endpoint).
 *
 * 1.0.2: Persian dub is gone — every provider returns Persian-subtitled links
 * only. The [audioType] parameter is kept on this interface so existing
 * callers keep compiling, but it is ignored: [StreamingFallbackResolver]
 * normalises it to [StreamAudioType.PERSIAN_SUB] before calling any provider,
 * and each client normalises it again internally. A link whose audio type is
 * evidenced as dub is dropped, never relabelled as sub.
 */
interface StreamingSourceProvider {
  val source: StreamingSource

  suspend fun fetchEpisodeStreams(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int? = null,
  ): NetworkResult<List<StreamLink>>
}

class DelfanSourceProvider(
  private val scraper: JsoupStreamingScraper,
) : StreamingSourceProvider {
  override val source: StreamingSource = StreamingSource.DELFAN

  override suspend fun fetchEpisodeStreams(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int?,
  ): NetworkResult<List<StreamLink>> =
    scraper.scrapeEpisodeStreams(
      source = source,
      titleCandidates = titleCandidates,
      episodeNumber = episodeNumber,
      audioType = audioType,
    )
}

class BolbolJanSourceProvider(
  private val client: BolbolJanClient,
) : StreamingSourceProvider {
  override val source: StreamingSource = StreamingSource.BOLBOL_JAN

  override suspend fun fetchEpisodeStreams(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int?,
  ): NetworkResult<List<StreamLink>> =
    client.findEpisodeStreams(
      titleCandidates = titleCandidates,
      episodeNumber = episodeNumber,
      audioType = audioType,
      seasonNumber = seasonNumber,
    )
}

class FilmJooSourceProvider(
  private val client: FilmjooApiClient,
) : StreamingSourceProvider {
  override val source: StreamingSource = StreamingSource.FILMJOO

  override suspend fun fetchEpisodeStreams(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int?,
  ): NetworkResult<List<StreamLink>> {
    return when (
      val result =
        client.findEpisodeEntries(
          titleCandidates = titleCandidates,
          episodeNumber = episodeNumber,
          seasonNumber = seasonNumber,
        )
    ) {
      is NetworkResult.Success -> {
        val links =
          result.data.entries.toStreamLinks(
            source = source,
            matchedTitle = result.data.matchedTitle,
          )
        if (links.isEmpty()) {
          NetworkResult.Error(
            NetworkFailure.SourceUnavailable(
              "لینک قسمتی برای قسمت $episodeNumber پیدا نشد."
            )
          )
        } else {
          NetworkResult.Success(links)
        }
      }
      is NetworkResult.Error -> result
    }
  }
}

class AnimexSourceProvider(
  private val client: AnimexApiClient,
) : StreamingSourceProvider {
  override val source: StreamingSource = StreamingSource.ANIMEX

  override suspend fun fetchEpisodeStreams(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int?,
  ): NetworkResult<List<StreamLink>> {
    return when (
      val result =
        client.findEpisodeEntries(
          titleCandidates = titleCandidates,
          episodeNumber = episodeNumber,
          seasonNumber = seasonNumber,
        )
    ) {
      is NetworkResult.Success -> {
        val links =
          result.data.entries.toStreamLinks(
            source = source,
            matchedTitle = result.data.matchedTitle,
          )
        if (links.isEmpty()) {
          NetworkResult.Error(
            NetworkFailure.SourceUnavailable(
              "لینک قسمتی برای قسمت $episodeNumber پیدا نشد."
            )
          )
        } else {
          NetworkResult.Success(links)
        }
      }
      is NetworkResult.Error -> result
    }
  }
}

/**
 * Smart Fallback Resolver: tries Filmjoo -> Bolbol Jan -> animex -> Delfan
 * sequentially without interrupting the user when an upstream source fails.
 */
class StreamingFallbackResolver(
  providers: List<StreamingSourceProvider> = defaultProviders(),
) {
  private val orderedProviders = providers.sortedBy { it.source.priority }

  suspend fun resolveWithFallback(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int? = null,
  ): NetworkResult<ResolvedStreamsResult> {
    // 1.0.2: dub removed — whatever the caller asked for, only Persian-sub
    // links are resolved (this also covers RAW, which used to accept any
    // audio type, and the deprecated PERSIAN_DUB value).
    val effectiveAudioType = StreamAudioType.PERSIAN_SUB
    val attemptedSources = mutableListOf<StreamingSource>()

    for (provider in orderedProviders) {
      attemptedSources.add(provider.source)
      when (
        val result =
          provider.fetchEpisodeStreams(
            titleCandidates = titleCandidates,
            episodeNumber = episodeNumber,
            audioType = effectiveAudioType,
            seasonNumber = seasonNumber,
          )
      ) {
        is NetworkResult.Success -> {
          if (result.data.isNotEmpty()) {
            return NetworkResult.Success(
              ResolvedStreamsResult(
                links = result.data,
                activeSource = provider.source,
                attemptedSources = attemptedSources.toList(),
              ),
              fromCache = result.fromCache,
            )
          }
        }
        is NetworkResult.Error -> {
          // Keep trying the next source; the final message below stays generic.
        }
      }
    }

    // Honest failure message: never name the sources and never claim the
    // user's internet is down. A failed DNS lookup for a source looks exactly
    // like "no internet" from inside the scraper, so a failure's message must
    // not leak into the user-facing text. Whether the device is really offline
    // is decided on the UI layer (DetailsScreen checks the actual
    // connectivity); here we only say that no playable link was found.
    return NetworkResult.Error(
      NetworkFailure.SourceUnavailable(
        "برای این قسمت لینک پخشی پیدا نشد."
      )
    )
  }

  /**
   * Lightweight playability probe for "is this anime streamable at all?"
   * (used by [com.example.domain.repository.AnimeRepository.isPlayableInSources]).
   * 1.0.3: probes the two API sources only (Filmjoo, then animex) and stops
   * at the first one that returns at least one (subtitled) link for
   * [episodeNumber] — it does not build a full link list and never throws.
   * The old probe ran the whole fallback chain, including Bolbol Jan's
   * 28 MB index download and the Delfan scrape, for every card on the home
   * screen. A title missing from both API sources is probed as unplayable;
   * opening its details page still resolves on demand through every source.
   * Episode 1 is probed by default:
   * a title with no episode 1 anywhere is not streamable; a title whose
   * episode 1 exists is treated as streamable (later episodes are resolved
   * on demand and may still fail individually — see NOTES).
   */
  suspend fun hasPlayableStream(
    titleCandidates: List<String>,
    episodeNumber: Int = 1,
    seasonNumber: Int? = null,
  ): Boolean {
    // 1.0.3: API sources only — see the KDoc above.
    val probeProviders =
      orderedProviders.filter {
        it.source == StreamingSource.FILMJOO || it.source == StreamingSource.ANIMEX
      }
    for (provider in probeProviders) {
      when (
        val result =
          provider.fetchEpisodeStreams(
            titleCandidates = titleCandidates,
            episodeNumber = episodeNumber,
            audioType = StreamAudioType.PERSIAN_SUB,
            seasonNumber = seasonNumber,
          )
      ) {
        is NetworkResult.Success -> if (result.data.isNotEmpty()) return true
        is NetworkResult.Error -> {
          // Try the next source.
        }
      }
    }
    return false
  }

  companion object {
    fun defaultProviders(
      // Never use a bare OkHttpClient() here: its defaults (10s/10s, no call
      // timeout) can leave a search hanging. Explicit timeouts keep a slow or
      // dead source from stalling the whole fallback chain.
      okHttpClient: OkHttpClient =
        OkHttpClient.Builder()
          .connectTimeout(15, TimeUnit.SECONDS)
          .readTimeout(30, TimeUnit.SECONDS)
          .callTimeout(60, TimeUnit.SECONDS)
          .build(),
      // Directory for the Bolbol Jan search-index disk cache (28 MB, 7 days).
      // Null means memory-only: the index is re-downloaded every process.
      cacheDir: File? = null,
    ): List<StreamingSourceProvider> {
      val scraper = JsoupStreamingScraper(okHttpClient)
      return listOf(
        FilmJooSourceProvider(FilmjooApiClient(okHttpClient)),
        BolbolJanSourceProvider(BolbolJanClient(okHttpClient, cacheDir)),
        AnimexSourceProvider(AnimexApiClient(okHttpClient)),
        DelfanSourceProvider(scraper),
      )
    }
  }
}
