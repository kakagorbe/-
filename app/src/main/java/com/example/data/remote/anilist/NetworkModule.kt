package com.example.data.remote.anilist

import android.content.Context
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

object NetworkModule {

  private const val CONNECT_TIMEOUT_SECONDS = 15L
  private const val READ_TIMEOUT_SECONDS = 25L
  private const val WRITE_TIMEOUT_SECONDS = 25L

  // m-D13: a single shared Moshi instance. All DTOs are Moshi codegen
  // (@JsonClass(generateAdapter = true)), so the Kotlin reflection factory is
  // redundant — and every provideMoshi() call used to build a new instance.
  private val moshiInstance: Moshi by lazy { Moshi.Builder().build() }

  fun provideMoshi(): Moshi = moshiInstance

  // The context parameter is kept so existing call sites are untouched; it is no
  // longer needed now that the HTTP cache (which owned the only use) is gone.
  // m-D13: no OkHttp HTTP cache. AniList is a POST-only GraphQL API and OkHttp
  // never serves POST responses from its cache, so the old 10 MB cache was dead
  // weight. Offline caching lives in AniListRemoteDataSource instead.
  // 1.0.3 (perf): one shared client per kind. MainShell, PlayerActivity
  // and EpisodeDownloadWorker each built their own OkHttpClient, so the app
  // ran 3 connection pools / dispatchers for AniList (plus 2 for streaming).
  // OkHttp clients are meant to be shared; both builders below are pure
  // configuration with no per-call state.
  private val okHttpClientInstance: OkHttpClient by lazy {
    val loggingInterceptor =
      HttpLoggingInterceptor().apply {
        level =
          if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
          else HttpLoggingInterceptor.Level.NONE
      }

    OkHttpClient.Builder()
      .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .addInterceptor(AniListRateLimitInterceptor())
      .addInterceptor(loggingInterceptor)
      .build()
  }

  // NOTE: EpisodeDownloadWorker used to share this client; since 1.0.4 it
  // uses the streaming client below instead — this one paces every request
  // through the AniList rate-limit interceptor, which is fatal for downloads.
  fun provideOkHttpClient(context: Context): OkHttpClient = okHttpClientInstance

  /**
   * 1.0.3: streaming-only client. The AniList client above paces every
   * request through [AniListRateLimitInterceptor] (667 ms minimum interval,
   * up to 120 s sleep on a 429) and rewrites the User-Agent — correct for
   * AniList, fatal for stream resolve: a single resolve runs a long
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

  fun provideAniListApiService(
    okHttpClient: OkHttpClient,
    moshi: Moshi = provideMoshi(),
  ): AniListApiService =
    Retrofit.Builder()
      .baseUrl(AniListApiService.BASE_URL)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AniListApiService::class.java)
}
