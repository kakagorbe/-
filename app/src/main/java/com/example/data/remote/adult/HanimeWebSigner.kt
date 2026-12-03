package com.example.data.remote.adult

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

/**
 * Headless WebView signer for the Hanime web2 handshake (1.0.17, adults
 * section).
 *
 * Hanime's own public WASM (shipped as vendor.js) is booted in a headless
 * WebView; dispatching a CustomEvent('e') makes it compute
 * `window.ssignature` + `window.stime`, which are then polled until both
 * are non-empty. There is no secret key involved — the signature is
 * computed by Hanime's own public script, the same way the reference
 * implementation does it.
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

private const val SIGNER_HTML =
  "<!DOCTYPE html><html><head><meta charset=\"utf-8\"></head>" +
    "<body><script src=\"https://hanime-cdn.com/js/vendor.js\"></script>" +
    "</body></html>"

data class HanimeSignature(
  val signature: String,
  val time: String,
)

class HanimeWebSigner(
  private val appContext: Context,
) {
  suspend fun sign(): HanimeSignature? {
    return try {
      withContext(Dispatchers.Main) {
        var webView: WebView? = null
        try {
          webView = createWebView()
          val loaded =
            withTimeoutOrNull(LOAD_TIMEOUT_MS) { awaitPageLoad(webView) }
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

  @SuppressLint("SetJavaScriptEnabled")
  private fun createWebView(): WebView {
    return WebView(appContext).apply {
      settings.javaScriptEnabled = true
      settings.domStorageEnabled = true
    }
  }

  private suspend fun awaitPageLoad(webView: WebView): Boolean =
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
        }
      try {
        webView.loadDataWithBaseURL(
          "https://hanime.tv",
          SIGNER_HTML,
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
