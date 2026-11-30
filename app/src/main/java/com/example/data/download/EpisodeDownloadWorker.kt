package com.example.data.download

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.local.db.MehrAnimeDatabase
import com.example.data.remote.anilist.NetworkModule
import com.example.data.remote.streaming.JsoupStreamingScraper
import com.example.domain.model.DownloadStatus
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class EpisodeDownloadWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  private val downloadDao = MehrAnimeDatabase.getInstance(appContext).downloadDao()
  private val okHttpClient: OkHttpClient =
    NetworkModule.provideOkHttpClient(appContext)
      .newBuilder()
      .readTimeout(90, TimeUnit.SECONDS)
      .build()

  override suspend fun doWork(): Result =
    withContext(Dispatchers.IO) {
      val downloadId = inputData.getString(KEY_DOWNLOAD_ID) ?: return@withContext Result.failure()
      val entity = downloadDao.getById(downloadId) ?: return@withContext Result.failure()

      val downloadsDir = File(applicationContext.filesDir, "downloads").apply { mkdirs() }
      val isHls = entity.streamUrl.contains(".m3u8", ignoreCase = true)
      val extension = if (isHls) "ts" else "mp4"
      val targetFile =
        entity.localFilePath?.let(::File)
          ?: File(downloadsDir, "${downloadId.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.$extension")

      downloadDao.updateProgress(
        id = downloadId,
        downloadedBytes = entity.downloadedBytes,
        totalBytes = entity.totalBytes,
        progressPercent = entity.progressPercent,
        status = DownloadStatus.DOWNLOADING.raw,
        localFilePath = targetFile.absolutePath,
      )

      try {
        if (isHls) {
          downloadHlsStream(
            downloadId = downloadId,
            playlistUrl = entity.streamUrl,
            referer = entity.referer,
            userAgent = entity.userAgent.ifBlank { JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT },
            outputFile = targetFile,
            metaFile = File(downloadsDir, "${targetFile.name}.seg"),
          )
        } else {
          downloadDirectVideo(
            downloadId = downloadId,
            videoUrl = entity.streamUrl,
            referer = entity.referer,
            userAgent = entity.userAgent.ifBlank { JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT },
            outputFile = targetFile,
          )
        }

        val finalSize = targetFile.length().coerceAtLeast(1L)
        downloadDao.updateProgress(
          id = downloadId,
          downloadedBytes = finalSize,
          totalBytes = finalSize,
          progressPercent = 100,
          status = DownloadStatus.COMPLETED.raw,
          localFilePath = targetFile.absolutePath,
        )
        showCompletedNotification(entity.animeTitle, entity.episodeTitle, downloadId.hashCode())
        Result.success()
      } catch (cancelled: CancellationException) {
        // Worker cancelled due to Pause or Delete; leave existing status intact unless still DOWNLOADING
        val latest = downloadDao.getById(downloadId)
        if (latest != null && latest.status == DownloadStatus.DOWNLOADING.raw) {
          downloadDao.updateStatus(
            id = downloadId,
            status = DownloadStatus.PAUSED.raw,
            localFilePath = targetFile.absolutePath,
            errorMessage = null,
          )
        }
        throw cancelled
      } catch (e: Exception) {
        if (isStopped) {
          val latest = downloadDao.getById(downloadId)
          if (latest != null && latest.status == DownloadStatus.DOWNLOADING.raw) {
            downloadDao.updateStatus(
              id = downloadId,
              status = DownloadStatus.PAUSED.raw,
              localFilePath = targetFile.absolutePath,
              errorMessage = null,
            )
          }
          return@withContext Result.success()
        }
        downloadDao.updateStatus(
          id = downloadId,
          status = DownloadStatus.FAILED.raw,
          localFilePath = targetFile.absolutePath,
          errorMessage = e.localizedMessage ?: applicationContext.getString(R.string.download_err_generic),
        )
        Result.failure()
      }
    }

  private suspend fun downloadDirectVideo(
    downloadId: String,
    videoUrl: String,
    referer: String,
    userAgent: String,
    outputFile: File,
  ) {
    val existingBytes = if (outputFile.exists()) outputFile.length().coerceAtLeast(0L) else 0L
    val requestBuilder =
      Request.Builder()
        .url(videoUrl)
        .header("User-Agent", userAgent)
        .apply {
          if (referer.isNotBlank()) header("Referer", referer)
          if (existingBytes > 0L) header("Range", "bytes=$existingBytes-")
        }

    okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
      if (!response.isSuccessful && response.code != 206) {
        throw IllegalStateException("HTTP ${response.code}")
      }
      val body =
        response.body
          ?: throw IllegalStateException(applicationContext.getString(R.string.download_err_empty_body))
      val isPartialResume = response.code == 206 && existingBytes > 0L
      val appendMode = isPartialResume
      val startOffset = if (isPartialResume) existingBytes else 0L
      val contentLen = body.contentLength().coerceAtLeast(0L)
      val totalBytes = if (contentLen > 0L) startOffset + contentLen else 0L

      body.byteStream().use { input ->
        FileOutputStream(outputFile, appendMode).use { output ->
          val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
          var downloaded = startOffset
          var lastDbUpdateMs = 0L

          while (true) {
            if (isStopped) {
              throw CancellationException("Download paused")
            }
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            downloaded += read

            val now = System.currentTimeMillis()
            if (now - lastDbUpdateMs >= 350L) {
              lastDbUpdateMs = now
              val percent =
                if (totalBytes > 0L) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                else 0
              setProgress(workDataOf(KEY_PROGRESS to percent))
              downloadDao.updateProgress(
                id = downloadId,
                downloadedBytes = downloaded,
                totalBytes = totalBytes,
                progressPercent = percent,
                status = DownloadStatus.DOWNLOADING.raw,
                localFilePath = outputFile.absolutePath,
              )
            }
          }
          output.flush()
        }
      }
    }
  }

  private suspend fun downloadHlsStream(
    downloadId: String,
    playlistUrl: String,
    referer: String,
    userAgent: String,
    outputFile: File,
    metaFile: File,
  ) {
    val mediaPlaylistUrl = resolveMediaPlaylistUrl(playlistUrl, referer, userAgent)
    val mediaText = fetchText(mediaPlaylistUrl, referer, userAgent)
    val base = URL(mediaPlaylistUrl)
    val segments =
      mediaText
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { line -> URL(base, line).toString() }
        .toList()

    if (segments.isEmpty()) {
      throw IllegalStateException(applicationContext.getString(R.string.download_err_no_hls_segments))
    }

    val startSegmentIndex =
      if (metaFile.exists() && outputFile.exists()) {
        metaFile.readText().trim().toIntOrNull()?.coerceIn(0, segments.size) ?: 0
      } else {
        if (outputFile.exists()) outputFile.delete()
        0
      }

    var downloadedBytes = if (outputFile.exists()) outputFile.length() else 0L

    FileOutputStream(outputFile, startSegmentIndex > 0).use { output ->
      for (index in startSegmentIndex until segments.size) {
        if (isStopped) {
          metaFile.writeText(index.toString())
          throw CancellationException("HLS download paused")
        }

        val segmentBytes = fetchBytes(segments[index], referer, userAgent)
        output.write(segmentBytes)
        output.flush()
        downloadedBytes += segmentBytes.size
        metaFile.writeText((index + 1).toString())

        val percent = (((index + 1) * 100) / segments.size).coerceIn(0, 99)
        val estimatedTotal =
          ((downloadedBytes.toDouble() / (index + 1)) * segments.size).toLong().coerceAtLeast(downloadedBytes)
        setProgress(workDataOf(KEY_PROGRESS to percent))
        downloadDao.updateProgress(
          id = downloadId,
          downloadedBytes = downloadedBytes,
          totalBytes = estimatedTotal,
          progressPercent = percent,
          status = DownloadStatus.DOWNLOADING.raw,
          localFilePath = outputFile.absolutePath,
        )
      }
    }

    if (metaFile.exists()) metaFile.delete()
  }

  private fun resolveMediaPlaylistUrl(
    playlistUrl: String,
    referer: String,
    userAgent: String,
  ): String {
    val text = fetchText(playlistUrl, referer, userAgent)
    val lines = text.lineSequence().map { it.trim() }.toList()
    if (lines.none { it.startsWith("#EXT-X-STREAM-INF") }) {
      return playlistUrl
    }
    val base = URL(playlistUrl)
    val variantPaths = mutableListOf<String>()
    for (i in lines.indices) {
      if (lines[i].startsWith("#EXT-X-STREAM-INF") && i + 1 < lines.size) {
        val next = lines[i + 1]
        if (next.isNotEmpty() && !next.startsWith("#")) {
          variantPaths.add(URL(base, next).toString())
        }
      }
    }
    return variantPaths.firstOrNull() ?: playlistUrl
  }

  private fun fetchText(url: String, referer: String, userAgent: String): String {
    val req =
      Request.Builder()
        .url(url)
        .header("User-Agent", userAgent)
        .apply { if (referer.isNotBlank()) header("Referer", referer) }
        .build()
    okHttpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
      return resp.body?.string().orEmpty()
    }
  }

  private fun fetchBytes(url: String, referer: String, userAgent: String): ByteArray {
    val req =
      Request.Builder()
        .url(url)
        .header("User-Agent", userAgent)
        .apply { if (referer.isNotBlank()) header("Referer", referer) }
        .build()
    okHttpClient.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
      return resp.body?.bytes() ?: ByteArray(0)
    }
  }

  private fun showCompletedNotification(
    animeTitle: String,
    episodeTitle: String,
    notificationId: Int,
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(
          applicationContext,
          Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    val manager =
      applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          applicationContext.getString(R.string.downloads_title),
          NotificationManager.IMPORTANCE_DEFAULT,
        )
      manager.createNotificationChannel(channel)
    }

    val notification =
      NotificationCompat.Builder(applicationContext, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(animeTitle)
        .setContentText("$episodeTitle • ${applicationContext.getString(R.string.downloads_section_completed)}")
        .setAutoCancel(true)
        .build()

    NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
  }

  companion object {
    const val KEY_DOWNLOAD_ID = "key_download_id"
    const val KEY_PROGRESS = "key_progress"
    private const val CHANNEL_ID = "mehr_anime_downloads"
  }
}
