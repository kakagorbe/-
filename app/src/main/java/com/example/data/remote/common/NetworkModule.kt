package com.example.data.remote.common

import java.net.ProxySelector
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.Dispatcher
import okhttp3.OkHttpClient

/**
 * 1.0.10: MOVED here from `data.remote.anilist.NetworkModule` — the file
 * is generic HTTP-client configuration, not AniList code, and AniList is
 * gone. The old path is deleted (see REPORT.md); callers import this
 * package now (`EpisodeDownloadWorker`, `PlayerActivity` — one-line
 * import fix each).
 *
 * What was removed with AniList: the AniList OkHttp client (with its
 * rate-limit interceptor), `provideAniListApiService` (Retrofit) and
 * `provideMoshi` (nothing needs Moshi any more — the only Moshi users
 * were the AniList DTOs and service). The streaming client below is the
 * only client left.
 */
object NetworkModule {

  private const val CONNECT_TIMEOUT_SECONDS = 15L
  private const val READ_TIMEOUT_SECONDS = 25L
  private const val WRITE_TIMEOUT_SECONDS = 25L

  /**
   * 1.0.3: streaming-only client. The old AniList client paced every
   * request through a rate-limit interceptor (667 ms minimum interval,
   * up to 120 s sleep on a 429) and rewrote the User-Agent — correct
   * for AniList, fatal for stream resolve: a single resolve runs a long
   * fallback chain, so the pacing alone stretched it to minutes and the
   * user only ever saw an infinite spinner. Streaming gets no
   * interceptor and a 60 s call timeout, so a resolve either returns or
   * fails within a bounded time (the ViewModel adds its own 45 s cap).
   */
  private val streamingOkHttpClientInstance: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .callTimeout(60, TimeUnit.SECONDS)
      // 1.0.41: the adult proxy lives here, as the shared client's
      // ProxySelector — adult hosts go through the fallback chain
      // (see AdultProxy.kt), everything else goes DIRECT. The
      // selector reads the live state per request, so a Settings
      // change needs no rebuild. newBuilder() copies keep the
      // selector (download worker, Coil, ZEUS list fetch).
      // proxyAuthenticator answers 407s for HTTP proxies with
      // credentials (SOCKS5 auth goes through the JVM authenticator
      // instead — OkHttp never asks this one for SOCKS).
      .proxySelector(AdultProxySelector())
      .proxyAuthenticator(AdultProxyAuthenticator())
      // 1.0.46: diagnostics — adult-host failures + first success per
      // host (route included). Normal anime hosts are never logged.
      .addNetworkInterceptor(DiagAdultNetworkInterceptor())
      .build()
  }

  fun provideStreamingOkHttpClient(): OkHttpClient = streamingOkHttpClientInstance

  /**
   * 1.0.45: images get their OWN client, built from the shared one
   * (same proxy selector + authenticator, so routing and the VPN
   * bypass are unchanged). The shared client was starving them:
   * ONE Dispatcher (5/host) served the feed fetches, the 4.5 MB
   * Hanime catalog AND every poster at once, and the 60 s call
   * timeout — which starts at enqueue, so queued requests burn
   * it while waiting — killed the queued posters on a slow phone
   * leg (proxy or VPN), leaving black placeholders. Images are
   * bulk, feeds are latency-sensitive: separate lanes. 16/host
   * lets a row of same-host thumbs start together instead of
   * queueing; 120 s call timeout gives a slow leg room to finish
   * each image. Coil is the only user.
   *
   * 1.0.46: both clients carry a diagnostics network interceptor
   * (DiagLogger.kt) — image attempts on this client, adult-host
   * failures + first-ok on the shared one.
   */
  private val imageOkHttpClientInstance: OkHttpClient by lazy {
    streamingOkHttpClientInstance.newBuilder()
      .dispatcher(
        Dispatcher().apply {
          maxRequests = 64
          maxRequestsPerHost = 16
        }
      )
      .callTimeout(120, TimeUnit.SECONDS)
      // 1.0.46: diagnostics — every image attempt (route + ms +
      // result). The streaming client's adult interceptor is
      // inherited through newBuilder but skips image URLs, so one
      // poster is exactly one IMG line per attempt.
      .addNetworkInterceptor(DiagImageNetworkInterceptor())
      .build()
  }

  fun provideImageOkHttpClient(): OkHttpClient = imageOkHttpClientInstance

  /**
   * 1.0.41: pushes a new adult-proxy state into the holder the
   * selector reads (called from MainShell whenever the Settings
   * toggle/address/country/selection changes). Applies to the next
   * adult request.
   */
  fun updateAdultProxyState(state: AdultProxyState) {
    AdultProxyConfigHolder.update(state)
  }

  /**
   * 1.0.41: pushes a freshly fetched (or cached) ZEUS country list
   * into the holder (called from the Settings screen and from
   * MainShell's cache load). Applies to the next adult request.
   */
  fun updateBackupProxies(proxies: List<ProxyEndpoint>) {
    AdultProxyConfigHolder.updateCountryProxies(proxies)
  }

  private val defaultSelectorInstalled = AtomicBoolean(false)

  /**
   * 1.0.41: installs the same selector as the JVM default, so
   * HttpURLConnection users (HanimeWebSigner's homepage fetch) also
   * route adult hosts through the proxy. Non-adult hosts still get
   * DIRECT from this selector, so nothing else changes. Idempotent;
   * called once from MehrAnimeApp.onCreate.
   */
  fun installDefaultProxySelector() {
    if (!defaultSelectorInstalled.compareAndSet(false, true)) return
    runCatching { ProxySelector.setDefault(AdultProxySelector()) }
  }
}
