package com.example.data.remote.anilist

import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.intercept.Interceptor
import coil.size.Precision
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
        .components {
          add(
            Interceptor { chain ->
              val request =
                if (isDataSaverEnabled) {
                  chain.request
                    .newBuilder()
                    .allowRgb565(true)
                    .size(width = 360, height = 540)
                    .precision(Precision.INEXACT)
                    .build()
                } else {
                  chain.request
                }
              chain.proceed(request)
            }
          )
        }
        .build()
    Coil.setImageLoader(imageLoader)
  }
}
