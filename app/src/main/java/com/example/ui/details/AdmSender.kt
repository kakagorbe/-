package com.example.ui.details

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/**
 * 1.0.15: sends a resolved download URL to ADM (Advanced Download Manager)
 * instead of the in-app downloader.
 *
 * ADM's receive path (its own Play Store listing — "Share/Send a link and
 * select ADM Editor" — and the same contract used by open-source download
 * dispatchers): ACTION_SEND, type `text/plain`, the URL in
 * [Intent.EXTRA_TEXT], targeted at the `AEditor` activity of the free
 * package (`com.dv.adm`) or the Pro package (`com.dv.adm.pay`).
 *
 * The install check uses [android.content.pm.PackageManager.getLaunchIntentForPackage],
 * which on Android 11+ only sees ADM because the manifest declares both
 * packages in `<queries>` — without those entries the check would always
 * say "not installed". [sendToAdm] never throws: no ADM installed (or an
 * ADM that rejects the intent) returns false and the caller falls back
 * to the normal in-app download.
 */
object AdmSender {
  const val ADM_PACKAGE_FREE = "com.dv.adm"
  const val ADM_PACKAGE_PRO = "com.dv.adm.pay"

  private const val ADM_EDITOR_CLASS_SUFFIX = ".AEditor"

  /**
   * Builds the ADM intent for [url], or null when neither the free nor
   * the Pro ADM package is installed.
   */
  fun createSendIntent(
    context: Context,
    url: String,
  ): Intent? {
    val packageManager = context.packageManager
    for (packageName in listOf(ADM_PACKAGE_FREE, ADM_PACKAGE_PRO)) {
      if (packageManager.getLaunchIntentForPackage(packageName) == null) continue
      return Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
        setClassName(packageName, packageName + ADM_EDITOR_CLASS_SUFFIX)
      }
    }
    return null
  }

  /**
   * Sends [url] to ADM. Returns true when ADM accepted the intent,
   * false when ADM is missing or rejected it (caller falls back to the
   * in-app download).
   */
  fun sendToAdm(
    context: Context,
    url: String,
  ): Boolean =
    try {
      val intent = createSendIntent(context, url) ?: return false
      context.startActivity(intent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    }
}
