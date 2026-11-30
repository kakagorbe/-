package com.example.ui.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object PosterPaletteCache {
  val cache = ConcurrentHashMap<String, Color>()
}

/**
 * Ambient Color Bleed 2.0: asynchronously extracts the vibrant/dominant color from a Hero poster
 * bitmap via Android Palette API (with allowHardware(false) and in-memory caching).
 */
@Composable
fun rememberPosterDominantColor(
  imageUrl: String?,
  fallbackHex: String?,
): Color? {
  val context = LocalContext.current
  val hexFallback = remember(fallbackHex) { parseHexColorOrNull(fallbackHex) }
  var extractedColor by
    remember(imageUrl, fallbackHex) {
      mutableStateOf(
        imageUrl?.let { PosterPaletteCache.cache[it] } ?: hexFallback
      )
    }

  LaunchedEffect(imageUrl) {
    if (imageUrl.isNullOrBlank()) return@LaunchedEffect
    PosterPaletteCache.cache[imageUrl]?.let { cached ->
      extractedColor = cached
      return@LaunchedEffect
    }

    val color =
      withContext(Dispatchers.Default) {
        runCatching {
          val request =
            ImageRequest.Builder(context)
              .data(imageUrl)
              .allowHardware(false)
              .size(128, 192)
              .build()
          val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
          val bitmap = result.drawable.toBitmap()
          val palette = Palette.from(bitmap).maximumColorCount(12).generate()
          val rgb =
            palette.vibrantSwatch?.rgb
              ?: palette.lightVibrantSwatch?.rgb
              ?: palette.dominantSwatch?.rgb
              ?: palette.mutedSwatch?.rgb
              ?: return@runCatching null
          Color(rgb)
        }.getOrNull()
      }

    if (color != null) {
      PosterPaletteCache.cache[imageUrl] = color
      extractedColor = color
    }
  }

  return extractedColor
}
