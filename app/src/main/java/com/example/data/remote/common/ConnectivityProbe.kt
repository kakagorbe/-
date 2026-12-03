package com.example.data.remote.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import com.example.data.remote.common.executeCancellable
import com.example.data.remote.streaming.JsoupStreamingScraper
import java.io.IOException
import java.io.InterruptedIOException
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Connectivity probe for the Settings "test connection" section (1.0.4).
 *
 * Probes 5 endpoints in parallel — the info server (Animex home API, the
 * metadata source since 1.0.10) and the 4 playback servers — and reports,
 * per endpoint, the IP returned by DNS, the HTTP status code, the elapsed
 * time, and the failure kind in Persian terms (DNS / timeout / TLS / HTTP
 * code / network). The point is diagnosis: when playback stalls, this
 * shows whether the user's network can reach the servers at all, or
 * whether the problem is in the app.
 *
 * Design notes:
 * - 1.0.14: targets resolve through the host rotators
 *   ([SourceHostRegistry]) — the probe tests the host the app actually
 *   uses (the rotator's active host), and the result reports it plus
 *   whether a failover is in effect. The info target is the Animex home
 *   endpoint (`/wp-json/app/v1/home`). No URL is hardcoded here.
 *   User-visible labels are generic ("info server",
 *   "playback server 1/2/3") and live in SettingsScreen — no source brand
 *   name ever reaches the UI.
 * - All five targets are probed with a plain GET on their URL. Any
 *   2xx/3xx answer counts as reachable; a 4xx/5xx answer counts as an
 *   HTTP failure and its code is reported.
 * - Own OkHttpClient with ~10s timeouts and no interceptors. It must
 *   never be a client carrying a rate-limit interceptor: such an
 *   interceptor can sleep up to 120s on a 429, which would break the
 *   "short timeout" contract of this probe. The browser User-Agent is
 *   reused ([JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT]) so the
 *   probe sees what real app traffic sees.
 * - The DNS lookup runs concurrently with the HTTP request and is
 *   best-effort info only (HTTP does its own lookup); if it has not
 *   answered shortly after HTTP finished, it is dropped rather than
 *   stretching the probe. Worst case per endpoint is ~10s + a short
 *   grace period, and all four run in parallel.
 * - Individual probes never throw: every failure is a result with an
 *   [ProbeErrorKind]. Only coroutine cancellation propagates.
 * - No new dependency: OkHttp + kotlinx-coroutines only, both already used.
 */
enum class ProbeErrorKind {
  DNS,
  TIMEOUT,
  TLS,
  HTTP,
  NETWORK,
  UNKNOWN,
}

data class ConnectivityProbeResult(
  val targetId: String,
  val resolvedIp: String?,
  val httpCode: Int?,
  val durationMs: Long,
  val errorKind: ProbeErrorKind?,
  /** 1.0.14: the host the app actually uses for this target (see the rotator). */
  val activeHost: String? = null,
  /** 1.0.14: true when the active host is not the primary — a failover happened. */
  val failoverActive: Boolean = false,
) {
  /** Reachable: an HTTP answer came back with a non-error status. */
  val isOk: Boolean
    get() = errorKind == null && httpCode != null && httpCode in 200..399
}

object ConnectivityProbe {

  const val TARGET_INFO = "info"
  const val TARGET_STREAM_1 = "stream_1"
  const val TARGET_STREAM_2 = "stream_2"
  const val TARGET_STREAM_3 = "stream_3"
  // 1.0.25: stream 4 = AniVault.
  const val TARGET_STREAM_4 = "stream_4"

  private const val PROBE_TIMEOUT_SECONDS = 10L
  private const val DNS_GRACE_MS = 1_500L

  private data class ProbeTarget(
    val id: String,
    /** Path after the rotator's active base URL ("" for a bare-base probe). */
    val path: String,
    val rotator: HostRotator,
    val postBody: String? = null,
  )

  private data class HttpAttempt(
    val code: Int?,
    val errorKind: ProbeErrorKind?,
  )

  private val probeTargets =
    listOf(
      ProbeTarget(
        id = TARGET_INFO,
        // 1.0.10: the info server is the Animex home endpoint now
        // (AniList is gone) — a plain GET, like the playback targets.
        path = "/wp-json/app/v1/home",
        rotator = SourceHostRegistry.animex,
      ),
      ProbeTarget(id = TARGET_STREAM_1, path = "", rotator = SourceHostRegistry.filmjoo),
      ProbeTarget(id = TARGET_STREAM_2, path = "", rotator = SourceHostRegistry.bolbol),
      ProbeTarget(id = TARGET_STREAM_3, path = "", rotator = SourceHostRegistry.animex),
      // 1.0.25: stream 4 = AniVault — bare-base probe like the other
      // stream targets (the base answers plain GETs).
      ProbeTarget(id = TARGET_STREAM_4, path = "", rotator = SourceHostRegistry.anivault),
    )

  private val probeClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .readTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .writeTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .callTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .build()
  }

  /**
   * 1.0.9: true when the device has an active network with internet
   * capability. Answers a different question than [runAll]: the probe
   * says whether a server answers, this says whether the device is
   * online at all. Home uses it to tell "the device is offline" apart
   * from "the info server is unreachable": only the first may show the
   * "no internet" message. Needs ACCESS_NETWORK_STATE (already
   * declared). Never throws.
   */
  fun isDeviceOnline(context: Context): Boolean =
    runCatching {
      val manager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
          ?: return@runCatching false
      val network = manager.activeNetwork ?: return@runCatching false
      val capabilities = manager.getNetworkCapabilities(network) ?: return@runCatching false
      capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

  /** Probes all five endpoints in parallel; results keep target order. */
  suspend fun runAll(): List<ConnectivityProbeResult> =
    coroutineScope {
      probeTargets.map { target -> async(Dispatchers.IO) { probeOne(target) } }.awaitAll()
    }

  private suspend fun probeOne(target: ProbeTarget): ConnectivityProbeResult =
    coroutineScope {
      val startedAtMs = SystemClock.elapsedRealtime()
      // 1.0.14: probe the host the app actually uses (the rotator's
      // active host) and report it, so the screen shows which host is
      // in use and whether a failover happened.
      val activeBase = target.rotator.currentBase()
      val url = activeBase + target.path
      val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()
      val dnsDeferred =
        async(Dispatchers.IO) {
          if (host.isNullOrBlank()) null
          else runCatching { InetAddress.getByName(host).hostAddress }.getOrNull()
        }
      val httpDeferred = async(Dispatchers.IO) { runHttp(url, target.postBody) }
      val http =
        try {
          httpDeferred.await()
        } catch (e: CancellationException) {
          dnsDeferred.cancel()
          throw e
        }
      // DNS is display info only: a short grace period after HTTP, then drop it.
      val resolvedIp =
        withTimeoutOrNull(DNS_GRACE_MS) { dnsDeferred.await() }
          ?: run {
            dnsDeferred.cancel()
            null
          }
      ConnectivityProbeResult(
        targetId = target.id,
        resolvedIp = resolvedIp,
        httpCode = http.code,
        durationMs = SystemClock.elapsedRealtime() - startedAtMs,
        errorKind = http.errorKind,
        activeHost = host ?: activeBase,
        failoverActive = activeBase != target.rotator.primary,
      )
    }

  /**
   * 1.0.6: cancellable execution — leaving Settings mid-probe cancels
   * the in-flight call at once instead of waiting out the 10 s timeout.
   * Only the status code is read; the body is never consumed. The 10 s
   * timeouts on [probeClient] stay as the bound for a call that is not
   * cancelled. DNS stays best-effort (see the class KDoc).
   */
  private suspend fun runHttp(url: String, postBody: String?): HttpAttempt {
    return try {
      val requestBuilder =
        Request.Builder()
          .url(url)
          .header("User-Agent", JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT)
      val request =
        postBody?.let { body ->
          requestBuilder
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        } ?: requestBuilder.get().build()
      probeClient.executeCancellable(request).use { response ->
        val code = response.code
        HttpAttempt(
          code = code,
          errorKind = if (code in 200..399) null else ProbeErrorKind.HTTP,
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      HttpAttempt(code = null, errorKind = classifyError(e))
    }
  }

  private fun classifyError(e: Throwable): ProbeErrorKind =
    when (e) {
      is UnknownHostException -> ProbeErrorKind.DNS
      is SocketTimeoutException -> ProbeErrorKind.TIMEOUT
      is InterruptedIOException -> ProbeErrorKind.TIMEOUT
      is TimeoutException -> ProbeErrorKind.TIMEOUT
      is SSLException -> ProbeErrorKind.TLS
      is IOException -> ProbeErrorKind.NETWORK
      else -> ProbeErrorKind.UNKNOWN
    }
}
