package com.example.data.remote.adult

import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.example.data.remote.common.ProxyEndpoint
import java.util.concurrent.Executor
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * 1.0.41: the WebView half of the adult proxy. OkHttp's proxy does
 * NOT reach WebViews (Chromium has its own network stack), and the
 * Hanime signer loads vendor.js + its WASM from hanime-cdn.com inside
 * a WebView — without this, Hanime resolve would still need the
 * system VPN even with the OkHttp proxy on. The signer is the only
 * WebView user in the app today, so when the proxy is on, every
 * WebView in the process is an adult one.
 *
 * Uses the official androidx.webkit [ProxyController] API (no
 * reflection). Everything is best-effort: an unsupported device
 * WebView, a failure, or a timeout just proceeds as before (proxy
 * off for WebViews) — never a crash, never a block.
 */
object AdultWebViewProxy {

  private val directExecutor = Executor { it.run() }

  /** The rule the override was last applied for; null means "none applied". */
  @Volatile private var lastAppliedRule: String? = null

  /**
   * Applies the WebView proxy override for [endpoint] — the ACTIVE
   * proxy (the pinned/test winner, else the primary) — or clears it
   * when the proxy is off (null). The rule carries no credentials
   * ([ProxyEndpoint.webViewRule]); Chromium asks for proxy auth
   * through the signer's WebViewClient. Idempotent: a repeat call
   * with the same rule is a no-op. Suspends at most 5 s waiting for
   * the async apply; a timeout just proceeds.
   *
   * `socks5://` rules are supported by ProxyConfig (Chromium takes
   * them like `http://` ones). Everything is best-effort: an
   * unsupported device WebView, a failure, or a timeout just proceeds
   * as before (proxy off for WebViews) — never a crash, never a block.
   */
  suspend fun ensureForSign(endpoint: ProxyEndpoint?) {
    if (endpoint == null) {
      clearBestEffort()
      return
    }
    val rule = endpoint.webViewRule()
    if (lastAppliedRule == rule) return
    val applied = withTimeoutOrNull(5_000L) { setOverrideSuspend(rule) } ?: false
    if (applied) lastAppliedRule = rule
  }

  /** Clears any override this object applied (best effort, never throws). */
  fun clearBestEffort() {
    lastAppliedRule = null
    try {
      if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
      ProxyController.getInstance().clearProxyOverride(directExecutor) {}
    } catch (_: Exception) {
      // No WebView proxy support on this device — nothing to clear.
    }
  }

  private suspend fun setOverrideSuspend(address: String): Boolean =
    suspendCancellableCoroutine { cont ->
      try {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
          if (cont.isActive) cont.resume(false)
          return@suspendCancellableCoroutine
        }
        val proxyConfig = ProxyConfig.Builder().addProxyRule(address).build()
        ProxyController.getInstance().setProxyOverride(proxyConfig, directExecutor) {
          if (cont.isActive) cont.resume(true)
        }
      } catch (_: Exception) {
        if (cont.isActive) cont.resume(false)
      }
    }
}
