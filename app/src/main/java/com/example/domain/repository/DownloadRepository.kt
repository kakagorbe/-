package com.example.domain.repository

import com.example.data.remote.streaming.StreamLink
import com.example.domain.model.Anime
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
}
