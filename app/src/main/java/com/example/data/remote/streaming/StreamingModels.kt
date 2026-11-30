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
    baseUrl = "https://delfan.example",
    priority = 1,
  ),
  BOLBOL_JAN(
    persianName = "بلبل جان",
    labelRes = R.string.source_bolbol_jan,
    baseUrl = "https://bolboljan.example",
    priority = 2,
  ),
  FILMJOO(
    persianName = "فیلم‌جو",
    labelRes = R.string.source_filmjoo,
    baseUrl = "https://filmjoo.example",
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
)

data class ResolvedStreamsResult(
  val links: List<StreamLink>,
  val activeSource: StreamingSource,
  val attemptedSources: List<StreamingSource>,
)
