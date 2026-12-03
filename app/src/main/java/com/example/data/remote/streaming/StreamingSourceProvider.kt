package com.example.data.remote.streaming

import com.example.data.remote.common.NetworkFailure
import com.example.data.remote.common.NetworkResult
import java.io.File
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient

/**
 * Contract for Iranian anime streaming source extractors (Filmjoo, Bolbol Jan,
 * animex).
 *
 * Sources are probed in parallel, fastest wins; a tie breaks by priority:
 * Filmjoo's open JSON API first, Bolbol Jan's search index second, animex's
 * open app API third.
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
 * Parallel race: probes Filmjoo, Bolbol Jan and animex concurrently and
 * returns the first source that yields at least one (subtitled) link for
 * the episode — the fastest source wins, and a simultaneous finish breaks
 * by priority (Filmjoo > Bolbol Jan > animex). The losers are cancelled
 * once a winner is known.
 *
 * Each probe has its own timeout (Filmjoo 15s, Bolbol Jan 15s, animex
 * 20s): a slow source no longer stalls the whole resolve the way the old
 * sequential chain did. Two layers enforce it — [withTimeout] around the
 * probe (the streaming clients are cancellable since 1.0.4, so a timeout
 * cancels the in-flight call) and a per-source OkHttp call timeout set in
 * [defaultProviders] (a physical bound per single HTTP request).
 *
 * When every probe fails, the error carries each source's reason
 * separately (timeout / DNS / HTTP code / not found) so the UI can show a
 * specific message. Sources are never named in user-visible text: they
 * are "منبع پخش ۱/۲/۳" in priority order.
 *
 * 1.0.10 — settings wiring (fixes review finding #1: the playback-source
 * toggles previously persisted but changed nothing). Source ↔ settings
 * mapping, defined ONCE here:
 * - source 1 = [StreamingSource.FILMJOO] ↔ `playbackSource1Enabled`
 * - source 2 = [StreamingSource.BOLBOL_JAN] ↔ `playbackSource2Enabled`
 * - source 3 = [StreamingSource.ANIMEX] ↔ `playbackSource3Enabled`
 * [enabledSources] supplies the currently enabled set (MainShell passes a
 * lambda reading the settings repository); [probeProviders] probes only
 * those. The default (no lambda passed) enables all three sources, so
 * existing callers that construct the resolver directly keep the old
 * behaviour.
 */
class StreamingFallbackResolver(
  providers: List<StreamingSourceProvider> = defaultProviders(),
  private val enabledSources: suspend () -> Set<StreamingSource> =
    { StreamingSource.orderedByPriority.toSet() },
) {
  private val orderedProviders = providers.sortedBy { it.source.priority }

  /**
   * The enabled live sources, in priority order. Sources disabled in
   * settings are never probed (and never appear in the failure text
   * either — the per-source reason lines only cover attempted sources).
   */
  private suspend fun probeProviders(): List<StreamingSourceProvider> {
    val enabled = enabledSources()
    return orderedProviders.filter { it.source in enabled }
  }

  suspend fun resolveWithFallback(
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int? = null,
    /**
     * 1.0.10: sources to skip for this resolve even when enabled — the
     * player passes the source whose buffering watchdog already failed,
     * so the re-resolve falls through to the remaining sources instead
     * of retrying the dead one. [ResolvedStreamsResult.attemptedSources]
     * still lists all enabled sources, not the excluded ones.
     */
    excludedSources: Set<StreamingSource> = emptySet(),
    /**
     * 1.0.11: preferred audio language (BCP 47, e.g. "ja" / "en") for
     * this episode. Links whose [StreamLink.audioLanguage] matches it
     * are ordered first; links with an unknown language (null — today
     * that is every link, because no source states a language) keep
     * their relative order and are never dropped, so a language the
     * episode does not offer simply falls back to the available audio.
     * The real per-track choice happens in the player (ExoPlayer's
     * audio-track selection on the file's own tracks); this ordering
     * only matters once a client starts populating [StreamLink.audioLanguage].
     */
    preferredAudioLanguage: String? = null,
  ): NetworkResult<ResolvedStreamsResult> {
    // 1.0.2: dub removed — whatever the caller asked for, only Persian-sub
    // links are resolved (this also covers RAW, which used to accept any
    // audio type, and the deprecated PERSIAN_DUB value).
    val effectiveAudioType = StreamAudioType.PERSIAN_SUB
    val enabled = probeProviders()
    val probes = enabled.filter { it.source !in excludedSources }
    if (probes.isEmpty()) {
      return NetworkResult.Error(
        NetworkFailure.SourceUnavailable(
          "برای این قسمت لینک پخشی پیدا نشد."
        )
      )
    }

    // supervisorScope: one probe failing (or timing out) must not cancel
    // the others — every probe runs to its own success/failure/timeout.
    val (winner, failures) =
      supervisorScope {
        val pending =
          probes
            .map { provider ->
              async {
                probeSource(
                  provider = provider,
                  titleCandidates = titleCandidates,
                  episodeNumber = episodeNumber,
                  audioType = effectiveAudioType,
                  seasonNumber = seasonNumber,
                )
              }
            }
            .toMutableList()
        val collectedFailures = mutableListOf<ProbeOutcome.Failed>()
        var foundWinner: ProbeOutcome.Success? = null
        // First non-empty success wins. `select` waits at a suspension
        // point, so the ViewModel's 45s cap can still fire here even while
        // a probe thread is stuck in a blocking request — the old
        // sequential chain had no suspension point during a request, which
        // is what made the cap ineffective.
        while (pending.isNotEmpty() && foundWinner == null) {
          val done =
            select<Deferred<ProbeOutcome>> {
              pending.forEach { deferred -> deferred.onAwait { deferred } }
            }
          pending.remove(done)
          when (val outcome = done.await()) {
            is ProbeOutcome.Success -> foundWinner = outcome
            is ProbeOutcome.Failed -> collectedFailures.add(outcome)
          }
        }
        if (foundWinner != null) {
          // Stragglers are pointless now; cancel them. A probe stuck in a
          // blocking request keeps its IO thread until its OkHttp timeout
          // fires, but the result is discarded.
          pending.forEach { it.cancel() }
        }
        foundWinner to collectedFailures
      }

    if (winner != null) {
      // 1.0.11: prefer links whose audio language matches the request;
      // unknown-language links keep their order and are never dropped
      // (graceful fallback when the episode offers no such language).
      // sortedBy is stable, so equal keys keep the winner's own order.
      val orderedLinks =
        if (preferredAudioLanguage.isNullOrBlank()) {
          winner.links
        } else {
          winner.links.sortedBy { link ->
            if (link.audioLanguage.isNullOrBlank()) 1
            else if (link.audioLanguage.equals(preferredAudioLanguage, ignoreCase = true)) 0
            else 2
          }
        }
      return NetworkResult.Success(
        ResolvedStreamsResult(
          links = orderedLinks,
          activeSource = winner.source,
          // All enabled sources count as attempted (in parallel), not
          // just the ones up to the winner as in the old sequential
          // chain — and not just the non-excluded ones: the caller asked
          // for this resolve with exclusions, but the result still
          // reports the full enabled set.
          attemptedSources = enabled.map { it.source },
        ),
        fromCache = winner.fromCache,
      )
    }

    // Honest failure message: never name the sources and never claim the
    // user's internet is down. A failed DNS lookup for a source looks exactly
    // like "no internet" from inside the scraper, so a failure's message must
    // not leak into the user-facing text. Whether the device is really offline
    // is decided on the UI layer (DetailsScreen checks the actual
    // connectivity); here we only say that no playable link was found, and
    // add one short line per source with its own reason.
    return NetworkResult.Error(
      NetworkFailure.SourceUnavailable(
        buildString {
          append("برای این قسمت لینک پخشی پیدا نشد.")
          failures.sortedBy { it.source.priority }.forEach { failure ->
            append("\nمنبع پخش ${failure.source.priority}: ${failure.reason}")
          }
        }
      )
    )
  }

  /**
   * One source's probe, bounded by its own timeout. Never throws except
   * for parent cancellation (the ViewModel's 45s cap / job cancel), which
   * must propagate — a probe failure is always reported as [ProbeOutcome.Failed].
   */
  private suspend fun probeSource(
    provider: StreamingSourceProvider,
    titleCandidates: List<String>,
    episodeNumber: Int,
    audioType: StreamAudioType,
    seasonNumber: Int?,
  ): ProbeOutcome {
    val timeoutMs = probeTimeoutMs(provider.source)
    return try {
      when (
        val result =
          withTimeout(timeoutMs) {
            provider.fetchEpisodeStreams(
              titleCandidates = titleCandidates,
              episodeNumber = episodeNumber,
              audioType = audioType,
              seasonNumber = seasonNumber,
            )
          }
      ) {
        is NetworkResult.Success -> {
          if (result.data.isNotEmpty()) {
            ProbeOutcome.Success(
              links = result.data,
              source = provider.source,
              fromCache = result.fromCache,
            )
          } else {
            ProbeOutcome.Failed(provider.source, REASON_NOT_FOUND)
          }
        }
        is NetworkResult.Error ->
          ProbeOutcome.Failed(provider.source, failureReason(result.failure))
      }
    } catch (e: TimeoutCancellationException) {
      ProbeOutcome.Failed(provider.source, REASON_TIMEOUT)
    } catch (e: CancellationException) {
      // Parent cancellation (45s cap, job cancel): rethrow, never report
      // it as this source failing.
      throw e
    } catch (_: Exception) {
      // A provider is not supposed to throw (clients wrap with
      // safeNetworkCall), but one rogue throw must not kill the race.
      ProbeOutcome.Failed(provider.source, REASON_UNKNOWN)
    }
  }

  /**
   * Maps a probe's failure to one short user-facing reason. The provider's
   * own detail string is deliberately NOT passed through: it can name a
   * source or leak internals (URLs, titles), and the UI must only ever see
   * the generic "منبع پخش ۱/۲/۳" labels.
   */
  private fun failureReason(failure: NetworkFailure): String =
    when (failure) {
      is NetworkFailure.Timeout -> REASON_TIMEOUT
      is NetworkFailure.NoInternet ->
        if (failure.cause is UnknownHostException) REASON_DNS
        else REASON_UNREACHABLE
      is NetworkFailure.InfoServerUnreachable -> REASON_UNREACHABLE
      is NetworkFailure.NotFound -> REASON_NOT_FOUND
      is NetworkFailure.HttpError -> "خطای سرور (کد ${failure.code})"
      is NetworkFailure.RateLimited -> REASON_RATE_LIMITED
      is NetworkFailure.ParsingError -> REASON_PARSING
      is NetworkFailure.SourceUnavailable -> REASON_NOT_FOUND
      is NetworkFailure.GraphQLError -> REASON_UNKNOWN
      is NetworkFailure.Unknown -> REASON_UNKNOWN
    }

  /** One source's probe outcome. */
  private sealed interface ProbeOutcome {
    data class Success(
      val links: List<StreamLink>,
      val source: StreamingSource,
      val fromCache: Boolean,
    ) : ProbeOutcome

    data class Failed(
      val source: StreamingSource,
      val reason: String,
    ) : ProbeOutcome
  }

  companion object {
    // 1.0.4: one probe timeout per source — the wall clock a single
    // source's probe may take. Enforced twice: by withTimeout around the
    // probe in resolveWithFallback (the clients are cancellable, so it
    // cancels the in-flight call), and physically per HTTP request by a
    // per-source OkHttp call timeout in defaultProviders.
    private const val FILMJOO_PROBE_TIMEOUT_MS = 15_000L
    private const val BOLBOL_JAN_PROBE_TIMEOUT_MS = 15_000L
    private const val ANIMEX_PROBE_TIMEOUT_MS = 20_000L
    // 1.0.20b: adult sources never reach this resolver — AdultResolver
    // resolves Hanime/WatchHentai on its own path — but the `when`
    // below must be exhaustive over StreamingSource, so they get the
    // longest normal timeout (20s, same as animex) as a defensive
    // fallback. It is never actually used for an adult probe.
    private const val ADULT_PROBE_TIMEOUT_MS = 20_000L

    // Short user-facing probe-failure reasons (generic source labels only —
    // never a source name). Kept as literals like the other resolver
    // messages; see the report for the strings.xml keys if they are moved
    // to resources later.
    private const val REASON_TIMEOUT = "زمان پاسخ به پایان رسید"
    private const val REASON_DNS = "نشانی منبع یافت نشد"
    private const val REASON_UNREACHABLE = "دسترسی به منبع ممکن نشد"
    private const val REASON_NOT_FOUND = "لینکی برای این قسمت پیدا نشد"
    private const val REASON_RATE_LIMITED = "محدودیت موقت درخواست‌ها"
    private const val REASON_PARSING = "پاسخ منبع خوانا نبود"
    private const val REASON_UNKNOWN = "خطای نامشخص"

    private fun probeTimeoutMs(source: StreamingSource): Long =
      when (source) {
        StreamingSource.FILMJOO -> FILMJOO_PROBE_TIMEOUT_MS
        StreamingSource.BOLBOL_JAN -> BOLBOL_JAN_PROBE_TIMEOUT_MS
        StreamingSource.ANIMEX -> ANIMEX_PROBE_TIMEOUT_MS
        StreamingSource.HANIME -> ADULT_PROBE_TIMEOUT_MS
        StreamingSource.WATCHHENTAI -> ADULT_PROBE_TIMEOUT_MS
      }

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
      /**
       * 1.0.10 (#6): a shared [BolbolJanClient] to use instead of creating
       * one here. MainShell passes the SAME instance it gives to
       * `AnimeRepositoryImpl`, so the 28 MB index is downloaded once and
       * only one instance ever writes the disk cache file (see
       * [BolbolJanClient] — the write is atomic too). When null (the
       * default, e.g. direct resolver construction in PlayerActivity), a
       * single client is created here exactly as before.
       */
      bolbolJanClient: BolbolJanClient? = null,
    ): List<StreamingSourceProvider> {
      return listOf(
        // 1.0.4: each live source gets its own client with its probe timeout
        // as the OkHttp call timeout, so one hung HTTP request cannot stall
        // its probe past the timeout. newBuilder() keeps the shared
        // connection pool / dispatcher; only the call timeout changes.
        // NOTE: Bolbol Jan's probe is dominated by one 28 MB index download
        // on a cold cache — 15s is tight for it on a slow connection, and
        // the probe will fail there until the index is cached. That is the
        // specified timeout; the other sources can still win the race.
        FilmJooSourceProvider(
          FilmjooApiClient(okHttpClient.withCallTimeout(FILMJOO_PROBE_TIMEOUT_MS))
        ),
        BolbolJanSourceProvider(
          bolbolJanClient
            ?: BolbolJanClient(
              okHttpClient.withCallTimeout(BOLBOL_JAN_PROBE_TIMEOUT_MS),
              cacheDir,
            )
        ),
        AnimexSourceProvider(
          AnimexApiClient(okHttpClient.withCallTimeout(ANIMEX_PROBE_TIMEOUT_MS))
        ),
      )
    }

    private fun OkHttpClient.withCallTimeout(timeoutMs: Long): OkHttpClient =
      newBuilder().callTimeout(timeoutMs, TimeUnit.MILLISECONDS).build()
  }
}
