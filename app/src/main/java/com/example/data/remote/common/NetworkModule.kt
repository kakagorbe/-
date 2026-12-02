package com.example.data.remote.common

import java.util.concurrent.TimeUnit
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
      .build()
  }

  fun provideStreamingOkHttpClient(): OkHttpClient = streamingOkHttpClientInstance
}
