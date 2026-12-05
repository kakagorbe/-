package com.example.ui.downloads

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.download.detectContainerOf
import com.example.domain.model.DownloadExportFailure
import com.example.domain.model.DownloadExportResult
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadStatus
import com.example.ui.components.MehrLottieEmptyState
import com.example.ui.components.MehrToastHost
import com.example.ui.components.localizeQualityLabel
import com.example.ui.components.rememberMehrToastState
import com.example.ui.home.components.HomeSectionHeader
import com.example.ui.home.components.toPersianDigitsString
import com.example.ui.home.components.toPersianNumber
import com.example.ui.player.PlayerActivity
import com.example.ui.player.PlayerQualityOption
import com.example.ui.theme.GlassBackground
import com.example.ui.theme.LocalMehrColors
import com.example.ui.theme.glassBackdropBlur
import java.io.File

@Composable
fun DownloadsScreen(
  viewModel: DownloadsViewModel,
  onDiscoverAnimeClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val exportingIds by viewModel.exportingIds.collectAsStateWithLifecycle()
  val toastState = rememberMehrToastState()
  val missingFileMsg = stringResource(R.string.downloads_file_missing_msg)
  val clearedMsg = stringResource(R.string.settings_msg_downloads_cleared)
  val unitMb = stringResource(R.string.unit_mb)
  val unitKb = stringResource(R.string.unit_kb)
  var showClearAllDialog by remember { mutableStateOf(false) }
  var pendingDeleteItem by remember { mutableStateOf<DownloadItem?>(null) }
  var missingFileItem by remember { mutableStateOf<DownloadItem?>(null) }

  // 1.0.18: "Save to phone" outcomes arrive here as one-shot events and
  // show as toasts — saved (with the file name) or a short reason.
  LaunchedEffect(Unit) {
    viewModel.exportEvents.collect { event ->
      val message =
        when (val result = event.result) {
          is DownloadExportResult.Saved ->
            context.getString(R.string.downloads_export_saved, result.fileName)
          is DownloadExportResult.Failed ->
            context.getString(
              when (result.reason) {
                DownloadExportFailure.SOURCE_MISSING ->
                  R.string.downloads_export_failed_source
                DownloadExportFailure.DESTINATION_UNAVAILABLE ->
                  R.string.downloads_export_failed_destination
                DownloadExportFailure.COPY_FAILED ->
                  R.string.downloads_export_failed_generic
              }
            )
        }
      toastState.show(message)
    }
  }

  fun playDownloadedItem(item: DownloadItem) {
    val file = item.localFilePath?.let(::File)?.takeIf { it.exists() }
    if (file == null) {
      // Missing file: do not just toast and leave a stale COMPLETED row —
      // offer to re-download it or delete the entry.
      missingFileItem = item
      return
    }
    // FileProvider content:// URI, not Uri.fromFile(): file:// URIs must not
    // be handed to another component, and the player reads content URIs
    // through its ExoPlayer data source. The grant flag is set even though
    // the player runs in-process, so the URI stays valid if playback ever
    // moves out of process.
    val localUri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        .toString()
    context.startActivity(
      PlayerActivity.createIntent(
        context = context,
        animeId = item.animeId,
        animeTitle = item.animeTitle,
        coverImageUrl = item.coverImageUrl,
        episodeNumber = item.episodeNumber,
        episodeTitle = item.episodeTitle,
        audioType = item.audioType,
        sourceName = item.sourceName,
        initialPositionMs = 0L,
        qualityOptions =
          listOf(
            PlayerQualityOption(
              url = localUri,
              qualityLabel = item.qualityLabel,
              referer = "",
              userAgent = item.userAgent,
            )
          ),
      ).apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    )
  }

  // 1.0.32: play a finished download in an external player (MX Player
  // / VLC / mpv-android, via the system chooser) — same intent pattern
  // as PlayerActivity.openWithExternalPlayer for a local file: the
  // container is sniffed from the file's own bytes, not its name, and
  // the subtitle track is inside the file, so no "subs" extras. The
  // private file is the source, so this works no matter where the
  // export copy lives (public Downloads or the custom folder).
  fun playWithExternalPlayer(item: DownloadItem) {
    val file = item.localFilePath?.let(::File)?.takeIf { it.exists() }
    if (file == null) {
      missingFileItem = item
      return
    }
    val uri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, detectContainerOf(file)?.mimeType ?: "video/*")
        putExtra("title", "${item.animeTitle} - ${item.episodeTitle}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    try {
      context.startActivity(
        Intent.createChooser(intent, context.getString(R.string.player_external_player))
      )
    } catch (e: ActivityNotFoundException) {
      toastState.show(context.getString(R.string.player_external_player_not_found))
    }
  }

  // 1.0.32: share a finished download (video file) with any app — same
  // private file as the external player, so the custom-folder choice
  // does not matter here either.
  fun shareDownloadedFile(item: DownloadItem) {
    val file = item.localFilePath?.let(::File)?.takeIf { it.exists() }
    if (file == null) {
      missingFileItem = item
      return
    }
    val uri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = detectContainerOf(file)?.mimeType ?: "video/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(
      Intent.createChooser(intent, context.getString(R.string.downloads_share_file))
    )
  }

  // 1.0.20 (Glass): live blurred poster behind downloads — first
  // downloaded cover (completed first, then downloading / paused /
  // failed); null (plain Glass colour) while loading or empty.
  val downloadsPosterUrl =
    uiState.completed.firstOrNull()?.coverImageUrl
      ?: uiState.downloading.firstOrNull()?.coverImageUrl
      ?: uiState.queued.firstOrNull()?.coverImageUrl
      ?: uiState.paused.firstOrNull()?.coverImageUrl
      ?: uiState.failed.firstOrNull()?.coverImageUrl
  GlassBackground(
    posterUrl = downloadsPosterUrl,
    modifier = modifier,
  ) {
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    if (uiState.isLoading) {
      Column(
        modifier = Modifier.align(Alignment.Center),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CircularProgressIndicator()
        Text(
          text = stringResource(R.string.loading_lottie_label),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else if (uiState.isEmpty) {
      MehrLottieEmptyState(
        title = stringResource(R.string.downloads_empty_title),
        subtitle = stringResource(R.string.empty_state_discover_message),
        ctaLabel = stringResource(R.string.empty_state_discover_cta),
        onCtaClick = onDiscoverAnimeClick,
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 520.dp)
            .align(Alignment.Center)
            .testTag("downloads_empty_state"),
      )
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).testTag("downloads_list"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item(key = "downloads_page_title") {
          Text(
            text = stringResource(R.string.downloads_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
        }

        item(key = "downloads_storage_summary") {
          val mehrColors = LocalMehrColors.current
          val formattedStorage = formatStoragePersian(uiState.totalStorageBytes, unitMb, unitKb)
          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                // 1.0.20 (Glass): real 10dp backdrop blur. No-op in other themes.
                .glassBackdropBlur(shape = RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = mehrColors.glassSurface,
            border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.42f)),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.downloads_storage_summary, formattedStorage),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              OutlinedButton(
                onClick = { showClearAllDialog = true },
                shape = RoundedCornerShape(100.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .testTag("downloads_clear_all_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteForever,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = stringResource(R.string.downloads_clear_all),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.padding(start = 4.dp),
                )
              }
            }
          }
        }

        if (uiState.downloading.isNotEmpty() || uiState.queued.isNotEmpty()) {
          item(key = "header_downloading") {
            HomeSectionHeader(
              title = stringResource(R.string.downloads_section_active),
              showSeeAll = false,
            )
          }
          items(items = uiState.downloading, key = { it.id }) { item ->
            DownloadItemCard(
              item = item,
              onPause = { viewModel.pauseDownload(item.id) },
              onResume = { viewModel.resumeDownload(item.id) },
              onDelete = { pendingDeleteItem = item },
              onPlayCompleted = { playDownloadedItem(item) },
              onPlayExternal = { playWithExternalPlayer(item) },
              onShareFile = { shareDownloadedFile(item) },
              onExport = { viewModel.exportDownload(item.id) },
              isExporting = item.id in exportingIds,
            )
          }
        }

        // 1.0.68: waiting rows, in queue order, right under the active
        // download — each shows its place in line (the active download
        // counts as 1, so the first waiter is 2).
        if (uiState.queued.isNotEmpty()) {
          items(items = uiState.queued, key = { it.id }) { index, item ->
            DownloadItemCard(
              item = item,
              // 1.0.68: place in line = active downloads + position
              // among the waiters (1-based).
              queuePosition = uiState.downloading.size + index + 1,
              onPause = { viewModel.pauseDownload(item.id) },
              onResume = { viewModel.resumeDownload(item.id) },
              onDelete = { pendingDeleteItem = item },
              onPlayCompleted = { playDownloadedItem(item) },
              onPlayExternal = { playWithExternalPlayer(item) },
              onShareFile = { shareDownloadedFile(item) },
              onExport = { viewModel.exportDownload(item.id) },
              isExporting = item.id in exportingIds,
            )
          }
        }

        if (uiState.paused.isNotEmpty()) {
          item(key = "header_paused") {
            HomeSectionHeader(
              title = stringResource(R.string.downloads_section_paused),
              showSeeAll = false,
            )
          }
          items(items = uiState.paused, key = { it.id }) { item ->
            DownloadItemCard(
              item = item,
              onPause = { viewModel.pauseDownload(item.id) },
              onResume = { viewModel.resumeDownload(item.id) },
              onDelete = { pendingDeleteItem = item },
              onPlayCompleted = { playDownloadedItem(item) },
              onPlayExternal = { playWithExternalPlayer(item) },
              onShareFile = { shareDownloadedFile(item) },
              onExport = { viewModel.exportDownload(item.id) },
              isExporting = item.id in exportingIds,
            )
          }
        }

        if (uiState.failed.isNotEmpty()) {
          item(key = "header_failed") {
            HomeSectionHeader(
              title = stringResource(R.string.downloads_section_failed),
              showSeeAll = false,
            )
          }
          items(items = uiState.failed, key = { it.id }) { item ->
            DownloadItemCard(
              item = item,
              onPause = { viewModel.pauseDownload(item.id) },
              onResume = { viewModel.resumeDownload(item.id) },
              onDelete = { pendingDeleteItem = item },
              onPlayCompleted = { playDownloadedItem(item) },
              onPlayExternal = { playWithExternalPlayer(item) },
              onShareFile = { shareDownloadedFile(item) },
              onExport = { viewModel.exportDownload(item.id) },
              isExporting = item.id in exportingIds,
            )
          }
        }

        if (uiState.completed.isNotEmpty()) {
          item(key = "header_completed") {
            HomeSectionHeader(
              title = stringResource(R.string.downloads_section_completed),
              showSeeAll = false,
            )
          }
          items(items = uiState.completed, key = { it.id }) { item ->
            DownloadItemCard(
              item = item,
              onPause = { viewModel.pauseDownload(item.id) },
              onResume = { viewModel.resumeDownload(item.id) },
              onDelete = { pendingDeleteItem = item },
              onPlayCompleted = { playDownloadedItem(item) },
              onPlayExternal = { playWithExternalPlayer(item) },
              onShareFile = { shareDownloadedFile(item) },
              onExport = { viewModel.exportDownload(item.id) },
              isExporting = item.id in exportingIds,
            )
          }
        }
      }
    }

    if (showClearAllDialog) {
      val formattedStorage = formatStoragePersian(uiState.totalStorageBytes, unitMb, unitKb)
      AlertDialog(
        onDismissRequest = { showClearAllDialog = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
          Text(
            text = stringResource(R.string.settings_clear_all_downloads_confirm_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Text(
            text =
              stringResource(
                R.string.settings_clear_all_downloads_confirm_msg,
                formattedStorage,
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showClearAllDialog = false
              viewModel.clearAllDownloads()
              toastState.show(clearedMsg)
            },
            shape = RoundedCornerShape(100.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("downloads_clear_all_confirm"),
          ) {
            Text(text = stringResource(R.string.downloads_clear_all))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { showClearAllDialog = false },
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("downloads_clear_all_cancel"),
          ) {
            Text(text = stringResource(R.string.action_cancel))
          }
        },
      )
    }

    // Single-item delete confirmation, like clear-all: deleting removes the
    // downloaded file, so it asks first instead of deleting on one tap.
    pendingDeleteItem?.let { item ->
      AlertDialog(
        onDismissRequest = { pendingDeleteItem = null },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
          Text(
            text = stringResource(R.string.cd_delete_download),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Text(
            text = stringResource(R.string.downloads_delete_confirm_msg, item.animeTitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        confirmButton = {
          Button(
            onClick = {
              pendingDeleteItem = null
              viewModel.deleteDownload(item.id)
            },
            shape = RoundedCornerShape(100.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("download_delete_confirm_${item.id}"),
          ) {
            Text(text = stringResource(R.string.library_action_remove))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { pendingDeleteItem = null },
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("download_delete_cancel_${item.id}"),
          ) {
            Text(text = stringResource(R.string.action_cancel))
          }
        },
      )
    }

    // The row says COMPLETED but the file is gone: offer to download it
    // again or delete the stale entry, instead of only showing a toast.
    // (Marking the row FAILED here needs a repository method that does not
    // exist yet — see fix report.)
    missingFileItem?.let { item ->
      AlertDialog(
        onDismissRequest = { missingFileItem = null },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
          Text(
            text = stringResource(R.string.downloads_status_failed),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Text(
            text = missingFileMsg,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        confirmButton = {
          Button(
            onClick = {
              missingFileItem = null
              viewModel.resumeDownload(item.id)
            },
            shape = RoundedCornerShape(100.dp),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("download_missing_file_retry_${item.id}"),
          ) {
            Text(text = stringResource(R.string.action_retry))
          }
        },
        dismissButton = {
          TextButton(
            onClick = {
              missingFileItem = null
              viewModel.deleteDownload(item.id)
            },
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("download_missing_file_delete_${item.id}"),
          ) {
            Text(
              text = stringResource(R.string.library_action_remove),
              color = MaterialTheme.colorScheme.error,
            )
          }
        },
      )
    }

    MehrToastHost(
      state = toastState,
      modifier = Modifier.align(Alignment.TopCenter),
    )
  }
  }
}

@Composable
private fun DownloadItemCard(
  item: DownloadItem,
  // 1.0.68: place in the download queue (null when not waiting).
  queuePosition: Int? = null,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onDelete: () -> Unit,
  onPlayCompleted: () -> Unit,
  onPlayExternal: () -> Unit,
  onShareFile: () -> Unit,
  onExport: () -> Unit,
  isExporting: Boolean,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current
  val cardShape = RoundedCornerShape(20.dp)
  val isCompleted = item.status == DownloadStatus.COMPLETED

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .clip(cardShape)
        .then(
          if (isCompleted) Modifier.clickable(onClick = onPlayCompleted) else Modifier
        )
        .testTag("download_card_${item.id}"),
        // 1.0.20 (performance): NO backdrop blur here — this row
        // scrolls in a LazyColumn, and a Haze blur pass per visible
        // row per scroll frame is real jank. The translucent
        // glassSurface fill below is the light approximation: still
        // glassy, no live blur.
    shape = cardShape,
    color = mehrColors.glassSurface,
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (item.status == DownloadStatus.FAILED) {
            MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
          } else {
            mehrColors.glassBorder.copy(alpha = 0.42f)
          },
      ),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Poster thumbnail (2:3 ratio)
        Surface(
          modifier = Modifier.width(64.dp).aspectRatio(2f / 3f),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          AsyncImage(
            model = item.coverImageUrl,
            contentDescription = item.animeTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }

        // Details + Progress Bar
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = item.animeTitle,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          val audioLabel = stringResource(item.audioType.labelRes)
          val localizedQuality = localizeQualityLabel(item.qualityLabel)
          val epTitleDisplay =
            item.episodeTitle.ifBlank {
              stringResource(R.string.episode_fallback_title, toPersianNumber(item.episodeNumber))
            }
          Text(
            text = "$epTitleDisplay • $localizedQuality • $audioLabel",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          // Unknown total (contentLength == -1): show an indeterminate bar and
          // bytes-downloaded only — never a fake 0% that later jumps to 100%.
          // 1.0.68: a waiting row shows a still bar with its kept
          // progress, never a spinning "busy" bar for doing nothing.
          val hasKnownTotal =
            isCompleted || item.totalBytes > 0L || item.status == DownloadStatus.QUEUED
          val progressFraction =
            if (isCompleted) 1f else (item.progressPercent.coerceIn(0, 100) / 100f)

          if (hasKnownTotal) {
            LinearProgressIndicator(
              progress = { progressFraction },
              modifier =
                Modifier.fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(100.dp)),
              color =
                if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
          } else {
            LinearProgressIndicator(
              modifier =
                Modifier.fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(100.dp)),
              color = MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val unitMb = stringResource(R.string.unit_mb)
            val sizeText =
              if (item.totalBytes > 0L) {
                "${formatMbPersian(item.downloadedBytes, unitMb)} / ${formatMbPersian(item.totalBytes, unitMb)}"
              } else {
                formatMbPersian(item.downloadedBytes, unitMb)
              }
            Text(
              text = sizeText,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text =
                if (item.status == DownloadStatus.FAILED) {
                  stringResource(R.string.downloads_status_failed)
                } else if (isCompleted) {
                  stringResource(R.string.percent_format, toPersianNumber(100))
                } else if (hasKnownTotal) {
                  stringResource(
                    R.string.percent_format,
                    toPersianNumber(item.progressPercent),
                  )
                } else {
                  ""
                },
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color =
                if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
          }

          // 1.0.68: waiting rows show their place in line.
          if (queuePosition != null) {
            Text(
              text =
                stringResource(
                  R.string.downloads_queued_position,
                  toPersianNumber(queuePosition),
                ),
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
          }

          // Failed cards show why: the stored error message, at most 2 lines.
          if (item.status == DownloadStatus.FAILED && !item.errorMessage.isNullOrBlank()) {
            Text(
              text = item.errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Pause / Resume / Play + Delete Actions
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          when (item.status) {
            // 1.0.68: a waiting row pauses the same way — it leaves the
            // queue and becomes PAUSED.
            DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
              ) {
                IconButton(
                  onClick = onPause,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("download_pause_${item.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Pause,
                    contentDescription = stringResource(R.string.cd_pause_download),
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
            DownloadStatus.PAUSED,
            DownloadStatus.FAILED -> {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
              ) {
                IconButton(
                  onClick = onResume,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("download_resume_${item.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_resume_download),
                    tint = MaterialTheme.colorScheme.onPrimary,
                  )
                }
              }
            }
            DownloadStatus.COMPLETED -> {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
              ) {
                IconButton(
                  onClick = onPlayCompleted,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("download_play_${item.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_downloaded),
                    tint = MaterialTheme.colorScheme.onPrimary,
                  )
                }
              }
            }
          }

          // 1.0.18: "Save to phone" — copies the finished file to the public
          // Downloads folder (local byte copy, never overwrites). Only on
          // completed rows whose file is still there; while a copy runs the
          // button shows a spinner and ignores taps.
          if (isCompleted && !item.localFilePath.isNullOrBlank()) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            ) {
              IconButton(
                onClick = onExport,
                enabled = !isExporting,
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .testTag("download_export_${item.id}"),
              ) {
                if (isExporting) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = stringResource(R.string.downloads_export_save_to_phone),
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }

          IconButton(
            onClick = onDelete,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("download_delete_${item.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Delete,
              contentDescription = stringResource(R.string.cd_delete_download),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
      // 1.0.32: external player + share — only on completed rows whose
      // file is still there. Same private file as the in-app player,
      // so the export location does not matter.
      if (isCompleted && !item.localFilePath.isNullOrBlank()) {
        Row(
          modifier =
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TextButton(
            onClick = onPlayExternal,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("download_play_external_${item.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.OpenInNew,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.downloads_play_external),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(start = 6.dp),
            )
          }
          TextButton(
            onClick = onShareFile,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("download_share_${item.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Share,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.downloads_share_file),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(start = 6.dp),
            )
          }
        }
      }
    }
  }
}

private fun formatMbPersian(bytes: Long, unitMb: String): String {
  val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
  return toPersianDigitsString(String.format(java.util.Locale.US, "%.1f %s", mb, unitMb))
}

private fun formatStoragePersian(bytes: Long, unitMb: String, unitKb: String): String {
  if (bytes <= 0L) return toPersianDigitsString("0 $unitMb")
  val kb = bytes / 1024.0
  val mb = kb / 1024.0
  val formatted =
    if (mb >= 1.0) String.format(java.util.Locale.US, "%.1f %s", mb, unitMb)
    else String.format(java.util.Locale.US, "%.0f %s", kb.coerceAtLeast(1.0), unitKb)
  return toPersianDigitsString(formatted)
}
