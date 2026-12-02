package com.example.data.remote.aniskip

import com.example.data.remote.common.fetchTextCancellable
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Which part of the episode a skip window covers.
 *
 * AniSkip reports four skip types; the two "mixed" variants are the same
 * content as the plain ones (the opening/ending song plus the recap /
 * preview around it), so they fold into the same kind here.
 */
enum class SkipKind {
  OPENING,
  ENDING,
}

/** One skippable window, in player milliseconds. */
data class SkipInterval(
  val kind: SkipKind,
  val startMs: Long,
  val endMs: Long,
)

/**
 * 1.0.5: opening / ending skip times (AniSkip).
 *
 * Open API, no auth: `GET https://api.aniskip.com/v2/skip-times/{malId}/{episode}`
 * with `types=op&types=mixed-op&types=ed&types=mixed-ed&episodeLength=0`.
 * Live shape (checked 2026-12-02, MAL 5114 ep 1):
 * `{"found":true,"results":[{"interval":{"startTime":58.642,"endTime":148.642},
 * "skipType":"op","skipId":"...","episodeLength":1469.6349}, ...],
 * "message":"...","statusCode":200}`.
 * When nothing is known for the episode the API answers `"found":false`
 * with an empty `results` array.
 *
 * The client never throws and never surfaces an error: any failure
 * (no network, timeout, HTTP error, unexpected JSON) is an empty list,
 * so the player simply shows no skip button. The caller caches the
 * result per episode (see PlayerActivity); this client keeps no cache
 * of its own.
 *
 * Uses the streaming OkHttp client (no AniList rate-limit interceptor)
 * and the shared cancellable fetch helper, so a stuck request is
 * bounded by [FETCH_TIMEOUT_MS] and cancelled with its coroutine.
 * No new dependency: parsing is org.json, like FilmjooApiClient.
 */
class AniSkipApiClient(
  private val okHttpClient: OkHttpClient,
) {

  /**
   * Skip windows for one episode, or an empty list when AniSkip knows
   * none / the request failed. Times are converted from seconds to
   * milliseconds; degenerate windows (end <= start, negative bounds)
   * are dropped, and unknown skip types are ignored.
   */
  suspend fun getSkipTimes(malId: Int, episodeNumber: Int): List<SkipInterval> {
    if (malId <= 0 || episodeNumber <= 0) return emptyList()
    val url =
      "https://api.aniskip.com/v2/skip-times/$malId/$episodeNumber" +
        "?types=op&types=mixed-op&types=ed&types=mixed-ed&episodeLength=0"
    val body =
      withTimeoutOrNull(FETCH_TIMEOUT_MS) {
        runCatching {
          val request = Request.Builder().url(url).get().build()
          okHttpClient.fetchTextCancellable(request)
        }.getOrNull()
      } ?: return emptyList()
    return runCatching { parseSkipTimes(body) }.getOrDefault(emptyList())
  }

  private fun parseSkipTimes(body: String): List<SkipInterval> {
    val root = JSONObject(body)
    if (!root.optBoolean("found", false)) return emptyList()
    val results = root.optJSONArray("results") ?: return emptyList()
    val intervals = mutableListOf<SkipInterval>()
    for (i in 0 until results.length()) {
      val item = results.optJSONObject(i) ?: continue
      val kind =
        when (item.optString("skipType")) {
          "op", "mixed-op" -> SkipKind.OPENING
          "ed", "mixed-ed" -> SkipKind.ENDING
          else -> continue
        }
      val interval = item.optJSONObject("interval") ?: continue
      // optDouble returns NaN when the field is missing — and
      // NaN.toLong() is 0, which would fake a window starting at 0.
      val startSec = interval.optDouble("startTime", Double.NaN)
      val endSec = interval.optDouble("endTime", Double.NaN)
      if (startSec.isNaN() || endSec.isNaN()) continue
      val startMs = (startSec * 1_000).toLong()
      val endMs = (endSec * 1_000).toLong()
      if (startMs < 0L || endMs <= startMs) continue
      intervals += SkipInterval(kind = kind, startMs = startMs, endMs = endMs)
    }
    // One window per kind at most: if both "op" and "mixed-op" came back,
    // keep the wider one (the mixed window covers the plain one).
    return intervals
      .groupBy { it.kind }
      .values
      .map { group -> group.maxByOrNull { it.endMs - it.startMs }!! }
      .sortedBy { it.startMs }
  }

  companion object {
    // Skip times are a tiny JSON fetched in the background while playback
    // runs; 10 s is plenty and keeps a stuck call from lingering.
    private const val FETCH_TIMEOUT_MS = 10_000L
  }
}
