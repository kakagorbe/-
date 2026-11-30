package com.example.data.remote.anilist

import android.content.Context
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

object NetworkModule {

  private const val HTTP_CACHE_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB
  private const val CONNECT_TIMEOUT_SECONDS = 15L
  private const val READ_TIMEOUT_SECONDS = 25L
  private const val WRITE_TIMEOUT_SECONDS = 25L

  fun provideMoshi(): Moshi =
    Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  fun provideOkHttpClient(context: Context): OkHttpClient {
    val cacheDir = File(context.applicationContext.cacheDir, "mehr_http_cache")
    val httpCache = Cache(cacheDir, HTTP_CACHE_SIZE_BYTES)

    val loggingInterceptor =
      HttpLoggingInterceptor().apply {
        level =
          if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
          else HttpLoggingInterceptor.Level.NONE
      }

    return OkHttpClient.Builder()
      .cache(httpCache)
      .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .addInterceptor(AniListRateLimitInterceptor())
      .addInterceptor(loggingInterceptor)
      .build()
  }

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
