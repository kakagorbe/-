package com.example.data.remote.adult

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.HttpAuthHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.remote.common.AdultProxyConfigHolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

/**
 * Headless WebView signer for the Hanime web2 handshake (1.0.17, adults
 * section).
 *
 * Hanime's own public WASM (shipped as a hashed `vendor.<hash>.min.js`
 * script) is booted in a headless WebView; dispatching a CustomEvent('e')
 * makes it compute `window.ssignature` + `window.stime`, which are then
 * polled until both are non-empty. There is no secret key involved — the
 * signature is computed by Hanime's own public script, the same way the
 * reference implementation does it.
 *
 * 1.0.28: the script URL is resolved from the hanime.tv homepage at
 * sign time — the old hardcoded `vendor.js` now returns HTTP 404, and
 * the hashed name changes whenever Hanime redeploys. A failed scrape
 * falls back to the last known hash, never to a dead URL.
 *
 * Any failure (no WebView on the device, load error, timeout, empty
 * values) returns null. Nothing here ever throws or crashes, except for
 * coroutine cancellation, which is rethrown. The WebView is always
 * destroyed in a finally block.
 */
private const val LOAD_TIMEOUT_MS = 20_000L
private const val SETTLE_DELAY_MS = 1_500L
private const val SIGN_TIMEOUT_MS = 15_000L
private const val POLL_INTERVAL_MS = 500L

/** 1.0.28: homepage scrape budget for the vendor script URL. */
private const val VENDOR_HTML_TIMEOUT_MS = 10_000

/** 1.0.28: last known-good vendor hash (hanime.tv homepage, 2026-12-03). */
private const val VENDOR_FALLBACK_HASH = "6cb274d12de4872d245a5bc7781bdc5e"
private const val VENDOR_CDN_BASE = "https://hanime-cdn.com/js/"
private const val HANIME_HOME_URL = "https://hanime.tv/"

data class HanimeSignature(
  val signature: String,
  val time: String,
)

class HanimeWebSigner(
  private val appContext: Context,
) {
  suspend fun sign(): HanimeSignature? {
    // 1.0.41: the signer WebView loads vendor.js from hanime-cdn.com —
    // with the adult proxy on, the WebView itself must use it (WebView
    // ignores OkHttp). The active proxy (pinned/test winner, else the
    // primary) is applied; null clears it. Best effort: a failure
    // just signs as before. (MainShell also applies it on Settings
    // change; this covers a process started straight in the player.)
    AdultWebViewProxy.ensureForSign(AdultProxyConfigHolder.current.webViewEndpoint())
    // 1.0.28: resolve the live vendor script first (one cheap GET on
    // IO). The old hardcoded vendor.js 404s, which used to burn the
    // whole 15 s sign poll — and the Hanime attempt — for every title.
    val vendorUrl = resolveVendorUrl()
    val signerHtml =
      "<!DOCTYPE html><html><head><meta charset=\"utf-8\"></head>" +
        "<body><script src=\"$vendorUrl\"></script>" +
        "</body></html>"
    return try {
      withContext(Dispatchers.Main) {
        var webView: WebView? = null
        try {
          webView = createWebView()
          val loaded =
            withTimeoutOrNull(LOAD_TIMEOUT_MS) { awaitPageLoad(webView, signerHtml) }
              ?: return@withContext null
          if (!loaded) return@withContext null
          // Let the WASM boot before asking it to sign.
          delay(SETTLE_DELAY_MS)
          evalJs(webView, "window.dispatchEvent(new CustomEvent('e'))")
          val deadline = System.currentTimeMillis() + SIGN_TIMEOUT_MS
          while (System.currentTimeMillis() < deadline) {
            val raw =
              evalJs(
                webView,
                "JSON.stringify({s: window.ssignature || '', " +
                  "t: window.stime || ''})",
              )
            val parsed = raw?.let { parseSignatureJson(it) }
            if (parsed != null &&
              parsed.signature.isNotBlank() && parsed.time.isNotBlank()
            ) {
              return@withContext parsed
            }
            delay(POLL_INTERVAL_MS)
          }
          null
        } finally {
          try {
            webView?.stopLoading()
          } catch (_: Exception) {
            // Destroy must still run below.
          }
          try {
            webView?.destroy()
          } catch (_: Exception) {
            // Already tearing down; nothing else to do.
          }
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      null
    }
  }

  /**
   * 1.0.28: resolve the current vendor script URL from the hanime.tv
   * homepage (the script ships as `vendor.<hash>.min.js` on the CDN
   * and the hash changes on redeploy). Never throws, except for
   * cancellation, which is rethrown — any scrape failure falls back
   * to the last known hash, so a bad scrape only risks a stale
   * script, never a crash or a dead 15 s poll.
   */
  private suspend fun resolveVendorUrl(): String {
    return try {
      withContext(Dispatchers.IO) { fetchVendorUrl() }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      "$VENDOR_CDN_BASE/vendor.$VENDOR_FALLBACK_HASH.min.js"
    }
  }

  private fun fetchVendorUrl(): String {
    val fallback = "$VENDOR_CDN_BASE/vendor.$VENDOR_FALLBACK_HASH.min.js"
    var connection: HttpURLConnection? = null
    return try {
      connection =
        (URL(HANIME_HOME_URL).openConnection() as HttpURLConnection).apply {
          connectTimeout = VENDOR_HTML_TIMEOUT_MS
          readTimeout = VENDOR_HTML_TIMEOUT_MS
          setRequestProperty("User-Agent", CHROME_USER_AGENT)
        }
      connection.connect()
      if (connection.responseCode != HttpURLConnection.HTTP_OK) return fallback
      val html =
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      // The homepage currently ships the full CDN URL; take it as-is
      // when present, else take the hash and build the CDN URL.
      Regex("https://hanime-cdn\\.com/js/vendor\\.[a-f0-9]+\\.min\\.js")
        .find(html)?.value
        ?: Regex("vendor\\.([a-f0-9]{16,})\\.min\\.js")
          .find(html)?.groupValues?.getOrNull(1)
          ?.let { "$VENDOR_CDN_BASE/vendor.$it.min.js" }
        ?: fallback
    } catch (_: Exception) {
      fallback
    } finally {
      try {
        connection?.disconnect()
      } catch (_: Exception) {
        // Already tearing down; nothing else to do.
      }
    }
  }

  @SuppressLint("SetJavaScriptEnabled")
  private fun createWebView(): WebView {
    return WebView(appContext).apply {
      settings.javaScriptEnabled = true
      settings.domStorageEnabled = true
    }
  }

  private suspend fun awaitPageLoad(webView: WebView, signerHtml: String): Boolean =
    suspendCancellableCoroutine { cont ->
      webView.webViewClient =
        object : WebViewClient() {
          override fun onPageFinished(view: WebView, url: String) {
            if (cont.isActive) cont.resume(true)
          }

          override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError,
          ) {
            if (request.isForMainFrame && cont.isActive) cont.resume(false)
          }

          // 1.0.41: proxy auth for the WebView override. Chromium asks
          // here when the proxy (HTTP or SOCKS) wants credentials —
          // the rule itself never carries them. Only a host in the
          // live proxy state is answered, from that endpoint's
          // credentials; anything else is cancelled, never answered
          // from thin air. Credentials are never logged.
          override fun onReceivedHttpAuthRequest(
            view: WebView,
            handler: HttpAuthHandler,
            host: String,
            realm: String,
          ) {
            val endpoint =
              AdultProxyConfigHolder.current.credentialsForHost(host)
            val user = endpoint?.username
            val pass = endpoint?.password
            if (user != null && pass != null) handler.proceed(user, pass)
            else handler.cancel()
          }
        }
      try {
        webView.loadDataWithBaseURL(
          "https://hanime.tv",
          signerHtml,
          "text/html",
          "UTF-8",
          null,
        )
      } catch (_: Exception) {
        if (cont.isActive) cont.resume(false)
      }
      cont.invokeOnCancellation {
        try {
          webView.stopLoading()
        } catch (_: Exception) {
          // The outer finally still destroys the WebView.
        }
      }
    }

  private suspend fun evalJs(webView: WebView, script: String): String? =
    suspendCancellableCoroutine { cont ->
      try {
        webView.evaluateJavascript(script) { value ->
          if (cont.isActive) cont.resume(value)
        }
      } catch (_: Exception) {
        if (cont.isActive) cont.resume(null)
      }
    }

  /**
   * evaluateJavascript returns the JS value JSON-encoded (a string comes
   * back quoted, "null" for null). Decode one level, then read the fields.
   */
  private fun parseSignatureJson(jsValue: String): HanimeSignature? {
    return try {
      if (jsValue == "null") return null
      val decoded = JSONArray("[$jsValue]").optString(0)
      val obj = JSONObject(decoded)
      HanimeSignature(
        signature = obj.optString("s"),
        time = obj.optString("t"),
      )
    } catch (_: Exception) {
      null
    }
  }
}
