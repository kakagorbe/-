package com.example.data.remote.common

import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 1.0.43: automatic VPN detection for the adult proxy.
 *
 * The problem (Amin, 2026-12-04): with his phone VPN ON, adult
 * traffic still went through the in-app proxy — a double hop that
 * fails, and the app showed the "use a VPN" message even though a
 * VPN was already on. The fix: detect the device's public IP
 * country. Iranian IP → the in-app proxy stays on (as in 1.0.41).
 * Non-Iranian IP (a VPN is on) → the proxy is BYPASSED and adult
 * traffic goes direct through the VPN.
 *
 * The check is a tiny GET to Cloudflare's trace endpoint
 * (`https://www.cloudflare.com/cdn-cgi/trace`, ~300 bytes, returns a
 * `loc=XX` line — verified live from the VM 2026-12-04: 200 in
 * 0.44 s, `loc=US` for the VM's own IP). It runs on a DEDICATED
 * client with [Proxy.NO_PROXY] — never through the in-app proxy, or
 * the answer would always look proxied. 3 s timeouts; the result
 * is cached for [CACHE_TTL_MS] and re-checked on app start, on
 * entering the Adults section, and after a network change
 * (which only invalidates the cache — see [invalidate]).
 *
 * Failure of the check itself (no internet, endpoint down, no
 * `loc=` line) keeps the previous answer; with no previous answer
 * the safe default is "Iranian" (proxy ON). The master proxy
 * toggle still wins: when it is OFF, [AdultProxyConfigHolder]
 * never bypasses anything — and when auto-detection itself is
 * OFF ([AdultProxyConfigHolder.autoDetectVpn]), this object does
 * nothing and the bypass stays off (plain 1.0.41 behaviour).
 */
object VpnDetector {

  private const val TRACE_URL = "https://www.cloudflare.com/cdn-cgi/trace"
  private const val CHECK_TIMEOUT_MS = 3_000L

  /** Session cache TTL: re-check at most once per 10 minutes. */
  const val CACHE_TTL_MS = 10L * 60L * 1000L

  // Dedicated direct client: the shared streaming client would
  // route adult hosts through the proxy selector, and this check
  // must NEVER go through the proxy.
  private val directClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .proxy(Proxy.NO_PROXY)
      .connectTimeout(CHECK_TIMEOUT_MS, TimeUnit.MILLISECONDS)
      .readTimeout(CHECK_TIMEOUT_MS, TimeUnit.MILLISECONDS)
      .callTimeout(CHECK_TIMEOUT_MS, TimeUnit.MILLISECONDS)
      .build()
  }

  @Volatile private var lastCheckAtMs: Long = 0L
  // Safe default: assume Iranian (proxy ON) until a check proves otherwise.
  @Volatile private var lastIranian: Boolean = true

  /**
   * Re-checks the IP country when the cached answer is older than
   * [CACHE_TTL_MS] (or [force] is true) and applies the bypass.
   * No-op when auto-detection is off, or when the cache is fresh.
   * Never throws.
   */
  suspend fun refreshIfStale(force: Boolean = false) {
    if (!AdultProxyConfigHolder.autoDetectVpn) return
    val now = System.currentTimeMillis()
    if (!force && now - lastCheckAtMs < CACHE_TTL_MS) return
    val iranian = detectIranianIp()
    // A failed check keeps the previous answer (proxy ON on the very
    // first check) but still backs off for the TTL, so a dead
    // endpoint does not add a 3 s delay to every Adults entry.
    lastCheckAtMs = now
    if (iranian == null) return
    lastIranian = iranian
    AdultProxyConfigHolder.updateBypass(!iranian)
  }

  /** Drops the cached answer — the next Adults entry re-checks. */
  fun invalidate() {
    lastCheckAtMs = 0L
  }

  /** True when the public IP looks Iranian, false when foreign, null on any failure. */
  private suspend fun detectIranianIp(): Boolean? =
    withContext(Dispatchers.IO) {
      try {
        val request =
          Request.Builder()
            .url(TRACE_URL)
            .header("User-Agent", "MehrAnime")
            .build()
        directClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful) return@withContext null
          val body = response.body?.string().orEmpty()
          val loc =
            body.lineSequence()
              .firstOrNull { it.startsWith("loc=") }
              ?.removePrefix("loc=")
              ?.trim()
          when {
            loc.isNullOrBlank() -> null
            loc.equals("IR", ignoreCase = true) -> true
            loc.length == 2 -> false
            else -> null
          }
        }
      } catch (_: Exception) {
        null
      }
    }
}
