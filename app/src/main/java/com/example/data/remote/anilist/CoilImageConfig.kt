package com.example.data.remote.anilist

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.intercept.Interceptor
import coil.memory.MemoryCache
import coil.size.Precision
import com.example.R
import java.util.concurrent.atomic.AtomicBoolean

object CoilImageConfig {
  @Volatile var isDataSaverEnabled: Boolean = false

  private val installed = AtomicBoolean(false)

  fun install(context: Context) {
    if (!installed.compareAndSet(false, true)) return
    val appContext = context.applicationContext
    val imageLoader =
      ImageLoader.Builder(appContext)
        .crossfade(true)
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
              // m-D12: the Data Saver 360x540 downscale applies ONLY to cover
              // thumbnails (AniList cover URLs contain "/cover/"). Banners and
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
              chain.proceed(resizedRequest)
            }
          )
        }
        .build()
    Coil.setImageLoader(imageLoader)
  }

  /**
   * Cover/poster thumbnails are the only images Data Saver may shrink. AniList
   * serves covers under ".../cover/..." and banners under ".../banner/...";
   * anything else (episode thumbnails from streaming sites, unknown hosts) is
   * left untouched rather than guessed at.
   */
  private fun isCoverThumbnail(data: Any?): Boolean {
    val url = data as? String ?: return false
    return "/cover/" in url
  }
}
