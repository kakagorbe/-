package com.example.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.download.EpisodeDownloadWorker
import com.example.data.local.db.dao.DownloadDao
import com.example.data.local.db.entity.DownloadItemEntity
import com.example.data.remote.streaming.JsoupStreamingScraper
import com.example.data.remote.streaming.StreamAudioType
import com.example.data.remote.streaming.StreamLink
import com.example.domain.model.Anime
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadStatus
import com.example.domain.model.Episode
import com.example.domain.repository.DownloadRepository
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DownloadRepositoryImpl(
  private val appContext: Context,
  private val downloadDao: DownloadDao,
) : DownloadRepository {

  private val workManager: WorkManager by lazy { WorkManager.getInstance(appContext) }

  override fun observeAllDownloads(): Flow<List<DownloadItem>> =
    downloadDao.observeAllDownloads().map { list -> list.map { it.toDomain() } }

  override suspend fun enqueueDownload(
    anime: Anime,
    episode: Episode,
    streamLink: StreamLink,
  ): String {
    val downloadId = "${anime.id}_ep_${episode.episodeNumber}_${streamLink.audioType.name}"
    val existing = downloadDao.getById(downloadId)
    val now = System.currentTimeMillis()
    val entity =
      DownloadItemEntity(
        id = downloadId,
        animeId = anime.id,
        animeTitle = anime.displayTitle,
        coverImageUrl = anime.coverImageUrl,
        episodeNumber = episode.episodeNumber,
        episodeTitle = episode.title,
        qualityLabel = streamLink.qualityLabel,
        audioType = streamLink.audioType.name,
        sourceName = streamLink.source.persianName,
        streamUrl = streamLink.url,
        referer = streamLink.headers["Referer"].orEmpty(),
        userAgent =
          streamLink.headers["User-Agent"].orEmpty().ifBlank {
            JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT
          },
        localFilePath = existing?.localFilePath,
        downloadedBytes = existing?.downloadedBytes ?: 0L,
        totalBytes = existing?.totalBytes ?: 0L,
        progressPercent = existing?.progressPercent ?: 0,
        status = DownloadStatus.DOWNLOADING.raw,
        errorMessage = null,
        createdAtEpochMs = existing?.createdAtEpochMs ?: now,
        updatedAtEpochMs = now,
      )
    downloadDao.upsert(entity)
    scheduleWorker(downloadId)
    return downloadId
  }

  override suspend fun pauseDownload(downloadId: String) {
    val existing = downloadDao.getById(downloadId) ?: return
    downloadDao.updateStatus(
      id = downloadId,
      status = DownloadStatus.PAUSED.raw,
      localFilePath = existing.localFilePath,
      errorMessage = null,
    )
    workManager.cancelUniqueWork(uniqueWorkName(downloadId))
  }

  override suspend fun resumeDownload(downloadId: String) {
    val existing = downloadDao.getById(downloadId) ?: return
    downloadDao.updateStatus(
      id = downloadId,
      status = DownloadStatus.DOWNLOADING.raw,
      localFilePath = existing.localFilePath,
      errorMessage = null,
    )
    scheduleWorker(downloadId)
  }

  override suspend fun deleteDownload(downloadId: String) {
    workManager.cancelUniqueWork(uniqueWorkName(downloadId))
    val existing = downloadDao.getById(downloadId)
    existing?.localFilePath?.let { path ->
      val file = File(path)
      if (file.exists()) file.delete()
      val segMeta = File(file.parentFile, "${file.name}.seg")
      if (segMeta.exists()) segMeta.delete()
    }
    downloadDao.deleteById(downloadId)
  }

  override suspend fun clearAllDownloads() {
    val allItems = downloadDao.getAllOnce()
    allItems.forEach { item ->
      workManager.cancelUniqueWork(uniqueWorkName(item.id))
      item.localFilePath?.let { path ->
        val file = File(path)
        if (file.exists()) file.delete()
        val segMeta = File(file.parentFile, "${file.name}.seg")
        if (segMeta.exists()) segMeta.delete()
      }
    }
    val downloadsDir = File(appContext.filesDir, "downloads")
    if (downloadsDir.exists() && downloadsDir.isDirectory) {
      downloadsDir.listFiles()?.forEach { it.delete() }
    }
    downloadDao.deleteAll()
  }

  override suspend fun getTotalDownloadedBytes(): Long {
    val downloadsDir = File(appContext.filesDir, "downloads")
    if (!downloadsDir.exists() || !downloadsDir.isDirectory) return 0L
    return downloadsDir.listFiles()?.sumOf { file ->
      if (file.isFile) file.length() else 0L
    } ?: 0L
  }

  private fun scheduleWorker(downloadId: String) {
    val constraints =
      Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    val request =
      OneTimeWorkRequestBuilder<EpisodeDownloadWorker>()
        .setConstraints(constraints)
        .setInputData(workDataOf(EpisodeDownloadWorker.KEY_DOWNLOAD_ID to downloadId))
        .addTag(uniqueWorkName(downloadId))
        .build()

    workManager.enqueueUniqueWork(
      uniqueWorkName(downloadId),
      ExistingWorkPolicy.REPLACE,
      request,
    )
  }

  private fun uniqueWorkName(downloadId: String): String = "mehr_download_$downloadId"

  private fun DownloadItemEntity.toDomain(): DownloadItem =
    DownloadItem(
      id = id,
      animeId = animeId,
      animeTitle = animeTitle,
      coverImageUrl = coverImageUrl,
      episodeNumber = episodeNumber,
      episodeTitle = episodeTitle,
      qualityLabel = qualityLabel,
      audioType =
        runCatching { StreamAudioType.valueOf(audioType) }.getOrDefault(StreamAudioType.PERSIAN_SUB),
      sourceName = sourceName,
      streamUrl = streamUrl,
      referer = referer,
      userAgent = userAgent,
      localFilePath = localFilePath,
      downloadedBytes = downloadedBytes,
      totalBytes = totalBytes,
      progressPercent = progressPercent,
      status = DownloadStatus.fromRaw(status),
      errorMessage = errorMessage,
      createdAtEpochMs = createdAtEpochMs,
      updatedAtEpochMs = updatedAtEpochMs,
    )
}
