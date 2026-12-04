package com.example.data.remote.anilist

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.intercept.Interceptor
import coil.memory.MemoryCache
import coil.request.ErrorResult
import coil.size.Precision
import com.example.R
import com.example.data.remote.common.DiagLogger
import com.example.data.remote.common.NetworkModule
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 1.0.10: KEPT at this path on purpose — this is generic Coil image
 * configuration (placeholder / caches / Data Saver downscale), not
 * AniList code, and `MainActivity` imports it from here. The AniList
 * client, service and DTOs around it are deleted; only this file stays
 * in the `anilist` package. (Moving it to `data.remote.common` would
 * mean a one-line import fix in `MainActivity` — the coordinator may
 * still do that later; the file itself needs no change either way.)
 */
object CoilImageConfig {
  @Volatile var isDataSaverEnabled: Boolean = false

  private val installed = AtomicBoolean(false)

  fun install(context: Context) {
    if (!installed.compareAndSet(false, true)) return
    val appContext = context.applicationContext
    val imageLoader =
      ImageLoader.Builder(appContext)
        .crossfade(true)
        // 1.0.45: posters through the DEDICATED image client (own
        // Dispatcher + 120 s call timeout — see NetworkModule), not
        // the shared streaming client: on a slow phone leg the
        // shared Dispatcher's 5/host queue burned the 60 s call
        // timeout while posters waited, and they died black.
        .okHttpClient(NetworkModule.provideImageOkHttpClient())
        // m-D12: every image gets the same placeholder / error / fallback instead
        // of a blank hole while loading or on failure.
        .placeholder(R.drawable.ic_image_placeholder)
        .error(R.drawable.ic_image_placeholder)
        .fallback(R.drawable.ic_image_placeholder)
        // m-D12: explicit cache sizing (was: Coil defaults, unbounded by us).
        .memoryCache {
          MemoryCache.Builder(appContext)
            .maxSizePercent(0.25)
            .build()
        }
        .diskCache {
          DiskCache.Builder()
            .directory(appContext.cacheDir.resolve("coil_image_cache"))
            .maxSizePercent(0.02)
            .build()
        }
        .components {
          add(
            Interceptor { chain ->
              val request = chain.request
              // 1.0.46: time the whole image load (all attempts) for
              // the diagnostics log — a still-black poster gets one
              // FINAL-FAIL line with attempts + total time + route.
              val imgStartMs = System.currentTimeMillis()
              var attempts = 1
              // m-D12: the Data Saver 360x540 downscale applies ONLY to cover
              // thumbnails (AniList cover URLs contained "/cover/"). Banners and
              // every other image keep full resolution — the old code resized
              // all of them, including hero banners.
              val shouldDownscale =
                isDataSaverEnabled && isCoverThumbnail(request.data)
              val resizedRequest =
                if (shouldDownscale) {
                  request
                    .newBuilder()
                    .allowRgb565(true)
                    .size(width = 360, height = 540)
                    .precision(Precision.INEXACT)
                    .build()
                } else {
                  request
                }
              val result = chain.proceed(resizedRequest)
              // 1.0.38: XVideos/XNXX `_p.jpg` thumbs (1280x720) 404 for
              // ~1 in 8 XVideos and ~1 in 2 XNXX videos — retry those
              // once with the `_t.jpg` URL (600x337, same frame) instead
              // of showing the error placeholder. Only `_p.jpg` URLs
              // ever retry, and the fallback ends in `_t.jpg`, so this
              // cannot loop.
              var finalResult = result
              var lastAttempt = resizedRequest
              if (finalResult is ErrorResult) {
                val fallbackUrl =
                  (request.data as? String)
                    ?.takeIf { it.endsWith("_p.jpg") }
                    ?.let { it.removeSuffix("_p.jpg") + "_t.jpg" }
                if (fallbackUrl != null) {
                  lastAttempt =
                    resizedRequest.newBuilder().data(fallbackUrl).build()
                  attempts++
                  finalResult = chain.proceed(lastAttempt)
                }
              }
              // 1.0.43: one retry of the last URL on any failure — a
              // slow proxy drops image requests transiently, and a
              // second attempt often lands. Bounded to one retry:
              // the interceptor chain is linear, so re-proceeding
              // never re-enters this interceptor.
              if (finalResult is ErrorResult) {
                attempts++
                finalResult = chain.proceed(lastAttempt)
              }
              // 1.0.45: the immediate retry often re-queues behind
              // the same congestion and fails again, so a still-
              // failing request gets ONE more attempt after a 1 s
              // backoff. Thread.sleep is safe here: interceptors
              // run on Coil's dispatcher threads, and the image
              // client has its own dispatcher, so a sleeping
              // thread cannot stall API calls. Total: at most 3
              // attempts per image, then the error placeholder.
              if (finalResult is ErrorResult) {
                Thread.sleep(1000)
                attempts++
                finalResult = chain.proceed(lastAttempt)
              }
              // 1.0.46: one summary line per still-failing image —
              // the per-attempt lines come from the image client's
              // network interceptor (route + ms + result each).
              if (finalResult is ErrorResult) {
                val (host, path) = DiagLogger.hostPath(request.data as? String)
                DiagLogger.log(
                  "IMG",
                  "FINAL-FAIL host=$host path=$path " +
                    "route=${DiagLogger.routeDescription(request.data as? String)} " +
                    "attempts=$attempts " +
                    "totalMs=${System.currentTimeMillis() - imgStartMs} " +
                    "err=${finalResult.throwable::class.simpleName}",
                )
              }
              finalResult
            }
          )
        }
        .build()
    Coil.setImageLoader(imageLoader)
  }

  /**
   * Cover/poster thumbnails are the only images Data Saver may shrink.
   * 1.0.10: the "/cover/" check is the old AniList-URL heuristic —
   * AniList served covers under ".../cover/..." and banners under
   * ".../banner/...". Source posters (Filmjoo / Animex / Bolbol Jan)
   * do not use that path, so the downscale currently almost never
   * triggers; anything else (episode thumbnails from streaming sites,
   * unknown hosts) is left untouched rather than guessed at. If Data
   * Saver downscaling is wanted for source posters, it needs a signal
   * from the image request itself (e.g. its requested size), not a URL
   * substring — see REPORT.md.
   */
  private fun isCoverThumbnail(data: Any?): Boolean {
    val url = data as? String ?: return false
    return "/cover/" in url
  }
}
