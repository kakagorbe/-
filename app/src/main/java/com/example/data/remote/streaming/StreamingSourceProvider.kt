package com.example.data.remote.streaming

import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/**
 * Contract for Iranian anime streaming source extractors (Delfan, Bolbol Jan, FilmJoo).
 */
interface StreamingSourceProvider {
  val source: StreamingSource

  suspend fun fetchEpisodeStreams(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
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
  ): NetworkResult<List<StreamLink>> =
    scraper.scrapeEpisodeStreams(
      source = source,
      titleCandidates = titleCandidates,
      episodeNumber = episodeNumber,
      audioType = audioType,
    )
}

class BolbolJanSourceProvider(
  private val scraper: JsoupStreamingScraper,
) : StreamingSourceProvider {
  override val source: StreamingSource = StreamingSource.BOLBOL_JAN

  override suspend fun fetchEpisodeStreams(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
  ): NetworkResult<List<StreamLink>> =
    scraper.scrapeEpisodeStreams(
      source = source,
      titleCandidates = titleCandidates,
      episodeNumber = episodeNumber,
      audioType = audioType,
    )
}

class FilmJooSourceProvider(
  private val scraper: JsoupStreamingScraper,
) : StreamingSourceProvider {
  override val source: StreamingSource = StreamingSource.FILMJOO

  override suspend fun fetchEpisodeStreams(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
  ): NetworkResult<List<StreamLink>> =
    scraper.scrapeEpisodeStreams(
      source = source,
      titleCandidates = titleCandidates,
      episodeNumber = episodeNumber,
      audioType = audioType,
    )
}

/**
 * Smart Fallback Resolver: tries Delfan -> Bolbol Jan -> FilmJoo sequentially
 * without interrupting the user when an upstream source fails.
 */
class StreamingFallbackResolver(
  providers: List<StreamingSourceProvider> = defaultProviders(),
) {
  private val orderedProviders = providers.sortedBy { it.source.priority }

  suspend fun resolveWithFallback(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
  ): NetworkResult<ResolvedStreamsResult> {
    val attemptedSources = mutableListOf<StreamingSource>()
    var lastFailure: NetworkFailure? = null

    for (provider in orderedProviders) {
      attemptedSources.add(provider.source)
      when (val result = provider.fetchEpisodeStreams(titleCandidates, episodeNumber, audioType)) {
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
          lastFailure = result.failure
        }
      }
    }

    val attemptedNames = attemptedSources.joinToString(" ← ") { it.persianName }
    return NetworkResult.Error(
      NetworkFailure.SourceUnavailable(
        "لینک پخشی در منابع ($attemptedNames) یافت نشد. ${lastFailure?.persianMessage.orEmpty()}".trim()
      )
    )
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
    ): List<StreamingSourceProvider> {
      val scraper = JsoupStreamingScraper(okHttpClient)
      return listOf(
        DelfanSourceProvider(scraper),
        BolbolJanSourceProvider(scraper),
        FilmJooSourceProvider(scraper),
      )
    }
  }
}
