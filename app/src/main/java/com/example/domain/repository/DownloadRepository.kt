package com.example.domain.repository

import com.example.data.remote.streaming.StreamLink
import com.example.domain.model.Anime
import com.example.domain.model.DownloadExportResult
import com.example.domain.model.DownloadItem
import com.example.domain.model.Episode
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {

  fun observeAllDownloads(): Flow<List<DownloadItem>>

  suspend fun enqueueDownload(
    anime: Anime,
    episode: Episode,
    streamLink: StreamLink,
  ): String

  suspend fun pauseDownload(downloadId: String)

  suspend fun resumeDownload(downloadId: String)

  suspend fun deleteDownload(downloadId: String)

  suspend fun clearAllDownloads()

  suspend fun getTotalDownloadedBytes(): Long

  /**
   * 1.0.18: copies a COMPLETED download's file to the phone's public
   * Downloads folder (local byte copy, no re-download). Never overwrites:
   * a same-named file already there gets a " (2)" suffix instead.
   */
  suspend fun exportDownload(downloadId: String): DownloadExportResult
}
