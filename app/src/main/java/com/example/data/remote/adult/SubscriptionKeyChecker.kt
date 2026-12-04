package com.example.data.remote.adult

import com.example.data.remote.common.AdultProxyHosts
import com.example.data.remote.common.NetworkModule
import com.example.data.remote.common.VpnDetector
import com.example.data.remote.common.executeCancellable
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * 1.0.53: outcome of a subscription-key check against Amin's
 * Cloudflare Worker (see [AdultPasswordStore.SUBSCRIPTION_WORKER_URL]).
 *
 * VALID: the Worker says the key exists and has not expired.
 * INVALID: the Worker says the key does not exist or is expired —
 * the dialog shows the Worker's exact error text (see
 * `adults_password_subscription_invalid`).
 * UNREACHABLE: no answer from the Worker at all (no internet,
 * Worker down, timeout, non-200, malformed body). This is NEVER
 * an invalid key — the caller shows the honest unreachable error
 * and does not unlock.
 */
enum class SubscriptionCheckResult {
  VALID,
  INVALID,
  UNREACHABLE,
}

/**
 * 1.0.53: checks a subscription key against the Cloudflare Worker.
 *
 * Contract (verified live 2026-12-04 against the deployed Worker):
 * POST {workerUrl}/api/check, JSON body {"key": "..."} →
 * 200 {"valid": true, "name": ..., "expiresAt": <epoch ms>,
 * "remainingMs": ...} or {"valid": false, "reason":
 * "not_found"|"expired", "error": "<Worker's exact error text>"}.
 * The server-side lookup is case-insensitive. Non-200 (500 when
 * the Worker's D1 is missing, 429 over the 60/min limit) is
 * UNREACHABLE, not INVALID.
 *
 * Routing: the request goes through the SHARED streaming client
 * ([NetworkModule.provideStreamingOkHttpClient]) — no second proxy
 * stack. The Worker host is registered with
 * [AdultProxyHosts.rememberSubscriptionWorkerHost], so the shared
 * client's [AdultProxySelector] routes it exactly like adult
 * traffic: through the proxy chain while the proxy is on, DIRECT
 * while the VPN bypass is on. A derived client bounds the call
 * (10 s connect/read, 20 s call) — the shared client's 60 s call
 * timeout is too long for a password prompt.
 *
 * Privacy: the entered key is NEVER logged — not here, not in
 * [DiagLogger]. It travels only in the POST JSON body, never in a
 * URL or query string (the shared client's diagnostics interceptor
 * logs host + path only, and the body is never read for logging).
 * The call is cancellable ([executeCancellable]): leaving the
 * dialog cancels the in-flight check.
 */
class SubscriptionKeyChecker(
  private val client: OkHttpClient = NetworkModule.provideStreamingOkHttpClient(),
) {

  private val checkClient: OkHttpClient by lazy {
    client.newBuilder()
      .connectTimeout(CHECK_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .readTimeout(CHECK_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .callTimeout(CHECK_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
      .build()
  }

  /**
   * Checks [key] against the Worker at [workerUrl]. Never throws
   * (except [CancellationException], which the caller must let
   * through): every failure mode is a [SubscriptionCheckResult].
   */
  suspend fun check(workerUrl: String, key: String): SubscriptionCheckResult {
    val base = workerUrl.trim().trimEnd('/')
    if (base.isBlank() || !(base.startsWith("https://") || base.startsWith("http://"))) {
      return SubscriptionCheckResult.UNREACHABLE
    }
    // 1.0.43: re-check the IP country before the request when the
    // cached answer is stale (10 min TTL) — a VPN turned on since
    // the last check bypasses the in-app proxy, so the check goes
    // direct through the VPN instead of double-hopping through the
    // proxy and failing. No-op when the cache is fresh.
    VpnDetector.refreshIfStale()
    AdultProxyHosts.rememberSubscriptionWorkerHost(base)
    val bodyJson = JSONObject().put("key", key).toString()
    val request =
      Request.Builder()
        .url("$base/api/check")
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .post(bodyJson.toRequestBody("application/json".toMediaType()))
        .build()
    return try {
      checkClient.executeCancellable(request).use { response ->
        if (!response.isSuccessful) return@use SubscriptionCheckResult.UNREACHABLE
        val body = response.body?.string().orEmpty()
        if (body.isBlank()) return@use SubscriptionCheckResult.UNREACHABLE
        if (JSONObject(body).optBoolean("valid", false)) {
          SubscriptionCheckResult.VALID
        } else {
          SubscriptionCheckResult.INVALID
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      SubscriptionCheckResult.UNREACHABLE
    }
  }

  companion object {
    private const val CHECK_CONNECT_TIMEOUT_SECONDS = 10L
    private const val CHECK_READ_TIMEOUT_SECONDS = 10L
    private const val CHECK_CALL_TIMEOUT_SECONDS = 20L
  }
}
