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

  /**
   * 1.0.69: pause-all — every DOWNLOADING and QUEUED row becomes PAUSED
   * (progress and partial file kept); nothing hands its turn to anyone.
   */
  suspend fun pauseAllDownloads()

  /**
   * 1.0.69: resume-all — every PAUSED row returns to the queue in its
   * previous relative order (the old head first, then the waiters in
   * order), appended after any rows already waiting.
   */
  suspend fun resumeAllDownloads()

  /**
   * 1.0.69: delete-completed — only COMPLETED rows (and their files) go.
   * Active, queued and paused downloads are untouched.
   */
  suspend fun deleteCompletedDownloads()

  /**
   * 1.0.69 (sample 3): reorder — move every selected QUEUED row one
   * place up or down together, keeping their relative order. 1.0.69d:
   * PAUSED rows move too, inside the paused list (each list moves on
   * its own). The active head (DOWNLOADING) never moves, and a
   * selected row only swaps with an unselected neighbour.
   */
  suspend fun moveSelectedDownloads(ids: Set<String>, moveUp: Boolean)

  suspend fun getTotalDownloadedBytes(): Long

  /**
   * 1.0.18: copies a COMPLETED download's file to the phone's public
   * Downloads folder (local byte copy, no re-download). Never overwrites:
   * a same-named file already there gets a " (2)" suffix instead.
   */
  suspend fun exportDownload(downloadId: String): DownloadExportResult
}
