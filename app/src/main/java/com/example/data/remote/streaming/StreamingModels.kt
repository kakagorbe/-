package com.example.data.remote.streaming

import androidx.annotation.StringRes
import com.example.R

enum class StreamingSource(
  val persianName: String,
  @StringRes val labelRes: Int,
  val baseUrl: String,
  val priority: Int,
) {
  DELFAN(
    persianName = "دلفان انیمه",
    labelRes = R.string.source_delfan,
    // Blocked: no verified endpoint exists (the official site only links to a
    // third-party store page and no APK could be obtained). Kept last in the
    // fallback chain so it can work if endpoints are ever supplied; never guess.
    baseUrl = "https://delfan.example",
    priority = 4,
  ),
  BOLBOL_JAN(
    persianName = "بلبل جان",
    labelRes = R.string.source_bolbol_jan,
    baseUrl = "https://uuploadi.ir",
    priority = 2,
  ),
  FILMJOO(
    persianName = "فیلم‌جو",
    labelRes = R.string.source_filmjoo,
    baseUrl = "https://filmjo.my",
    priority = 1,
  ),
  ANIMEX(
    persianName = "انیمکس",
    labelRes = R.string.source_animex,
    // Open app API (https://animex.pro/wp-json/app/v1/), no auth: search,
    // item download groups and direct .mkv episode links. Verified live
    // 2026-12-01; Amin confirmed on his phone that a sample .mkv URL
    // downloads over mobile data without a VPN.
    baseUrl = "https://animex.pro",
    priority = 3,
  );

  companion object {
    val orderedByPriority: List<StreamingSource>
      get() = entries.sortedBy { it.priority }
  }
}

enum class StreamAudioType(@StringRes val labelRes: Int) {
  PERSIAN_DUB(R.string.badge_persian_dub),
  PERSIAN_SUB(R.string.badge_persian_sub),
  RAW(R.string.audio_raw),
}

data class StreamLink(
  val url: String,
  val qualityLabel: String,
  val isDirectHlsOrVideo: Boolean,
  val audioType: StreamAudioType,
  val source: StreamingSource,
  val headers: Map<String, String> = emptyMap(),
  val matchedTitle: String? = null,
  /** Preferred URL for downloads when it differs from the playback URL. */
  val downloadUrl: String? = null,
  /** Episode display name from the source API, when it provides one. */
  val displayName: String? = null,
  /** Season number the source reports for this link, when it provides one. */
  val seasonNumber: Int? = null,
)

data class ResolvedStreamsResult(
  val links: List<StreamLink>,
  val activeSource: StreamingSource,
  val attemptedSources: List<StreamingSource>,
)
