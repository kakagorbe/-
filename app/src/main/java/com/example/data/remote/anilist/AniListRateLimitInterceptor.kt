package com.example.data.remote.anilist

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Enforces AniList GraphQL headers and lightweight client-side rate-limit spacing
 * (AniList allows ~90 requests/minute). Handles HTTP 429 Retry-After headers gracefully.
 */
class AniListRateLimitInterceptor : Interceptor {

  @Volatile private var lastRequestTimestampMs: Long = 0L
  @Volatile private var blockedUntilMs: Long = 0L
  private val lock = Any()

  override fun intercept(chain: Interceptor.Chain): Response {
    synchronized(lock) {
      val now = System.currentTimeMillis()
      val waitForCooldown = blockedUntilMs - now
      if (waitForCooldown > 0) {
        Thread.sleep(waitForCooldown.coerceAtMost(MAX_COOLDOWN_SLEEP_MS))
      }

      val elapsedSinceLast = System.currentTimeMillis() - lastRequestTimestampMs
      if (elapsedSinceLast in 0 until MIN_REQUEST_INTERVAL_MS) {
        Thread.sleep(MIN_REQUEST_INTERVAL_MS - elapsedSinceLast)
      }
      lastRequestTimestampMs = System.currentTimeMillis()
    }

    val request =
      chain
        .request()
        .newBuilder()
        .header("Accept", "application/json")
        .header("Content-Type", "application/json")
        .header("User-Agent", "MehrAnime-Android/1.0")
        .build()

    val response = chain.proceed(request)
    if (response.code == 429) {
      val retryAfterSeconds = response.header("Retry-After")?.toLongOrNull() ?: 5L
      blockedUntilMs =
        System.currentTimeMillis() + (retryAfterSeconds * 1000L).coerceAtMost(MAX_COOLDOWN_SLEEP_MS)
    }
    return response
  }

  private companion object {
    const val MIN_REQUEST_INTERVAL_MS = 667L
    const val MAX_COOLDOWN_SLEEP_MS = 120_000L
  }
}
