package com.example.domain.model

import com.example.data.remote.streaming.StreamAudioType

enum class DownloadStatus(val raw: String) {
  DOWNLOADING("DOWNLOADING"),
  QUEUED("QUEUED"),
  PAUSED("PAUSED"),
  COMPLETED("COMPLETED"),
  FAILED("FAILED");

  companion object {
    fun fromRaw(raw: String?): DownloadStatus =
      entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PAUSED
  }
}

/** 1.0.18: why a "Save to phone" export (or publish) failed. */
enum class DownloadExportFailure {
  SOURCE_MISSING,
  DESTINATION_UNAVAILABLE,
  COPY_FAILED,
}

/**
 * 1.0.18: result of copying a finished download out of private storage
 * (to the public Downloads folder, or to the user's chosen folder).
 * [Saved.fileName] is the name the copy ended up with (collision-safe:
 * never silently overwrites an existing file).
 */
sealed interface DownloadExportResult {
  data class Saved(val fileName: String) : DownloadExportResult
  data class Failed(val reason: DownloadExportFailure) : DownloadExportResult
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
