package com.example.ui.downloads

import android.net.Uri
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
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
import com.example.ui.theme.LocalMehrColors
import java.io.File

@Composable
fun DownloadsScreen(
  viewModel: DownloadsViewModel,
  onDiscoverAnimeClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val toastState = rememberMehrToastState()
  val missingFileMsg = stringResource(R.string.downloads_file_missing_msg)
  val clearedMsg = stringResource(R.string.settings_msg_downloads_cleared)
  val unitMb = stringResource(R.string.unit_mb)
  val unitKb = stringResource(R.string.unit_kb)
  var showClearAllDialog by remember { mutableStateOf(false) }

  fun playDownloadedItem(item: DownloadItem) {
    val file = item.localFilePath?.let(::File)?.takeIf { it.exists() }
    if (file == null) {
      toastState.show(missingFileMsg, isError = true)
      return
    }
    val localUri = Uri.fromFile(file).toString()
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
      )
    )
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    if (uiState.isEmpty) {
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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

        if (uiState.downloading.isNotEmpty()) {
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
              onDelete = { viewModel.deleteDownload(item.id) },
              onPlayCompleted = { playDownloadedItem(item) },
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
              onDelete = { viewModel.deleteDownload(item.id) },
              onPlayCompleted = { playDownloadedItem(item) },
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
              onDelete = { viewModel.deleteDownload(item.id) },
              onPlayCompleted = { playDownloadedItem(item) },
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

    MehrToastHost(
      state = toastState,
      modifier = Modifier.align(Alignment.TopCenter),
    )
  }
}

@Composable
private fun DownloadItemCard(
  item: DownloadItem,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onDelete: () -> Unit,
  onPlayCompleted: () -> Unit,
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

        val progressFraction =
          if (isCompleted) 1f else (item.progressPercent.coerceIn(0, 100) / 100f)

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
              } else {
                stringResource(
                  R.string.percent_format,
                  toPersianNumber(if (isCompleted) 100 else item.progressPercent),
                )
              },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color =
              if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
          )
        }
      }

      // Pause / Resume / Play + Delete Actions
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        when (item.status) {
          DownloadStatus.DOWNLOADING -> {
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
