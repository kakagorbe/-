package com.example.domain.model

import com.example.data.remote.streaming.StreamAudioType

enum class DownloadStatus(val raw: String) {
  DOWNLOADING("DOWNLOADING"),
  PAUSED("PAUSED"),
  COMPLETED("COMPLETED"),
  FAILED("FAILED");

  companion object {
    fun fromRaw(raw: String?): DownloadStatus =
      entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PAUSED
  }
}

data class DownloadItem(
  val id: String,
  val animeId: Int,
  val animeTitle: String,
  val coverImageUrl: String? = null,
  val episodeNumber: Int,
  val episodeTitle: String,
  val qualityLabel: String,
  val audioType: StreamAudioType = StreamAudioType.PERSIAN_SUB,
  val sourceName: String,
  val streamUrl: String,
  val referer: String = "",
  val userAgent: String = "",
  val localFilePath: String? = null,
  val downloadedBytes: Long = 0L,
  val totalBytes: Long = 0L,
  val progressPercent: Int = 0,
  val status: DownloadStatus = DownloadStatus.DOWNLOADING,
  val errorMessage: String? = null,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
