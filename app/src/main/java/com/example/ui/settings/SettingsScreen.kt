package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.CrashLogger
import com.example.R
import com.example.data.remote.common.AdultProxyConfigHolder
import com.example.data.remote.common.ConnectivityProbe
import com.example.data.remote.common.ConnectivityProbeResult
import com.example.data.remote.common.DiagLogger
import com.example.data.remote.common.ProbeErrorKind
import com.example.data.remote.common.ProxyEndpoint
import com.example.data.remote.common.VpnDetector
import com.example.data.remote.common.ZeusProxyList
import com.example.domain.model.AppAudioLanguage
import com.example.domain.model.AppFontStyle
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.DefaultStreamQuality
import com.example.domain.model.DownloadLocation
import com.example.domain.model.NumberFormatMode
import com.example.ui.components.MehrAnimeLogo
import com.example.ui.components.MehrAnimeLogoSize
import com.example.ui.components.MehrToastHost
import com.example.ui.components.rememberMehrToastState
import com.example.ui.home.components.HomeSectionHeader
import com.example.ui.home.components.toPersianDigitsString
import com.example.ui.player.PlayerSubtitleStyle
import com.example.ui.player.SubtitleStyleEditor
import com.example.ui.player.toPlayerSubtitleStyle
import com.example.ui.theme.LocalMehrColors
import com.example.ui.theme.themePreviewAccent
import com.example.ui.theme.themePreviewSecondary
import com.example.ui.theme.toFontFamily
import java.io.File

private enum class SettingsLegalDialog {
  ABOUT_US,
  TERMS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel,
  modifier: Modifier = Modifier,
) {
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val imageCacheSizeBytes by viewModel.imageCacheSizeBytes.collectAsStateWithLifecycle()
  val downloadedStorageBytes by viewModel.downloadedStorageBytes.collectAsStateWithLifecycle()
  val isRefreshingIndex by viewModel.isRefreshingIndex.collectAsStateWithLifecycle()
  val connectivityResults by viewModel.connectivityResults.collectAsStateWithLifecycle()
  val isTestingConnectivity by viewModel.isTestingConnectivity.collectAsStateWithLifecycle()
  // 1.0.41: ZEUS backup proxies — list, load state, best-proxy test.
  val backupProxies by viewModel.backupProxies.collectAsStateWithLifecycle()
  val isLoadingBackupList by viewModel.isLoadingBackupList.collectAsStateWithLifecycle()
  val backupListError by viewModel.backupListError.collectAsStateWithLifecycle()
  val proxyTestState by viewModel.proxyTestState.collectAsStateWithLifecycle()
  // 1.0.62: top-3 fastest healthy backups from the last test.
  val bestProxies by viewModel.bestProxies.collectAsStateWithLifecycle()
  // 1.0.45: single-proxy test + live proxy status (IP country + bypass).
  val singleProxyTestState by viewModel.singleProxyTestState.collectAsStateWithLifecycle()
  val proxyBypassActive by AdultProxyConfigHolder.bypassActiveFlow.collectAsStateWithLifecycle()
  val ipCountryCode by VpnDetector.countryCodeFlow.collectAsStateWithLifecycle()
  var countryMenuExpanded by remember { mutableStateOf(false) }
  val toastState = rememberMehrToastState()
  var activeLegalDialog by remember { mutableStateOf<SettingsLegalDialog?>(null) }
  var showClearDownloadsDialog by remember { mutableStateOf(false) }
  // 1.0.60: subtitle style dialog (draft edited in the dialog, saved
  // only on confirm — same editor + same shared store as the player
  // sheet).
  var showSubtitleSettingsDialog by remember { mutableStateOf(false) }
  var subtitleDraft by remember { mutableStateOf(PlayerSubtitleStyle()) }
  var showClearHistoryDialog by remember { mutableStateOf(false) }
  val unitMb = stringResource(R.string.unit_mb)
  val unitKb = stringResource(R.string.unit_kb)
  val context = LocalContext.current
  val folderSavedMsg = stringResource(R.string.settings_download_location_folder_saved)
  val folderFailedMsg = stringResource(R.string.settings_download_location_folder_failed)
  val proxyAddressSavedMsg = stringResource(R.string.settings_adult_proxy_address_saved)
  val crashLogEmptyMsg = stringResource(R.string.settings_crash_log_empty)
  val diagLogEmptyMsg = stringResource(R.string.settings_diag_log_empty)
  // 1.0.31: crash-logger toggle (default OFF) — read synchronously;
  // the flag lives in CrashLogger's SharedPreferences.
  var crashLogEnabled by remember { mutableStateOf(CrashLogger.isEnabled(context)) }
  // 1.0.46: diagnostics-logger toggle (default OFF) — same agreement
  // as the crash logger: only on while debugging.
  var diagLogEnabled by remember { mutableStateOf(DiagLogger.isEnabled(context)) }

  // 1.0.41: adult proxy address draft — the text field edits the draft;
  // Done saves it only when it parses (ProxyEndpoint.parse), so an
  // invalid address is never persisted. The draft resets whenever the
  // persisted address changes (e.g. after a save).
  var proxyAddressText by remember(settings.adultProxyAddress) {
    mutableStateOf(settings.adultProxyAddress)
  }
  var proxyAddressInvalid by remember { mutableStateOf(false) }

  fun saveProxyAddress() {
    if (ProxyEndpoint.parse(proxyAddressText) == null) {
      proxyAddressInvalid = true
      return
    }
    proxyAddressInvalid = false
    viewModel.setAdultProxyAddress(proxyAddressText.trim())
    // 1.0.45: confirm the save — the old silent save (keyboard Done
    // only) left the user guessing whether the address stuck.
    toastState.show(proxyAddressSavedMsg)
  }

  // 1.0.18: system folder picker for a custom download location. The
  // persistable permission is taken here (the UI layer owns the platform
  // permission dance); the ViewModel only persists the URI string.
  val folderPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
      if (uri == null) return@rememberLauncherForActivityResult
      val granted =
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
          )
          true
        }.getOrDefault(false)
      if (granted) {
        viewModel.setCustomDownloadFolder(uri.toString())
        toastState.show(folderSavedMsg)
      } else {
        toastState.show(folderFailedMsg)
      }
    }

  // 1.0.30: share the latest crash log so Amin can send the stack
  // trace without Developer options. CrashLogger writes it to the
  // public Downloads folder at crash time (timestamped file, since
  // 1.0.30); the MediaStore Uri is shared directly when one exists.
  // Otherwise the internal latest log is copied into the FileProvider
  // downloads/ dir and shared from there. No log yet -> toast, no
  // chooser. Never throws.
  fun shareCrashLog() {
    val shared =
      runCatching {
        val publicUri = CrashLogger.latestPublicLogUri(context)
        if (publicUri != null) {
          val intent =
            Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_STREAM, publicUri)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.settings_crash_log_title))
          )
          return@runCatching true
        }
        val source = CrashLogger.logFile(context).takeIf { it.exists() } ?: return@runCatching false
        val dir = File(context.filesDir, "downloads").apply { mkdirs() }
        val copy = File(dir, CrashLogger.FILE_NAME)
        source.copyTo(copy, overwrite = true)
        val uri =
          FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copy)
        val intent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
        context.startActivity(
          Intent.createChooser(intent, context.getString(R.string.settings_crash_log_title))
        )
        true
      }.getOrDefault(false)
    if (!shared) toastState.show(crashLogEmptyMsg)
  }

  // 1.0.46: writes the buffered diagnostics events to Downloads
  // (timestamped file, latest 3 kept) and toasts the file name.
  fun saveDiagLog() {
    val fileName = DiagLogger.saveToDownloads(context)
    if (fileName != null) {
      toastState.show(context.getString(R.string.settings_diag_log_saved, fileName))
    } else {
      toastState.show(diagLogEmptyMsg)
    }
  }

  // 1.0.46: share the latest diagnostics log (public Downloads file
  // first, internal latest copy as fallback) — same shape as the
  // crash-log share above.
  fun shareDiagLog() {
    val shared =
      runCatching {
        val publicUri = DiagLogger.latestPublicLogUri(context)
        if (publicUri != null) {
          val intent =
            Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_STREAM, publicUri)
              addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
          context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.settings_diag_log_title))
          )
          return@runCatching true
        }
        val source = DiagLogger.logFile(context).takeIf { it.exists() } ?: return@runCatching false
        val dir = File(context.filesDir, "downloads").apply { mkdirs() }
        val copy = File(dir, DiagLogger.FILE_NAME)
        source.copyTo(copy, overwrite = true)
        val uri =
          FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copy)
        val intent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
        context.startActivity(
          Intent.createChooser(intent, context.getString(R.string.settings_diag_log_title))
        )
        true
      }.getOrDefault(false)
    if (!shared) toastState.show(diagLogEmptyMsg)
  }

  LaunchedEffect(Unit) {
    viewModel.events.collect { message ->
      toastState.show(message)
    }
  }

  // 1.0.41: load the picked country's backup list when the screen
  // opens or the country changes (cache first, network when needed).
  LaunchedEffect(settings.backupProxyCountry) {
    viewModel.loadBackupList(settings.backupProxyCountry, refresh = false)
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).testTag("settings_list"),
      contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      item(key = "settings_page_header") {
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
      }

      // 1. Language & Display
      item(key = "section_language_display") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HomeSectionHeader(
            title = stringResource(R.string.settings_section_language_display),
            showSeeAll = false,
          )
          SettingsGroupCard {
            // 1.0.12: seven themes now — a single segmented row would
            // squeeze each label to ~1/7 of the width, so themes use a
            // 1.0.13: eleven themes now, same grid.
            // wrapping chip grid (each chip with its accent dot) instead.
            SettingsThemeGrid(
              title = stringResource(R.string.settings_label_theme),
              options =
                listOf(
                  AppThemeMode.EMERALD to stringResource(R.string.settings_theme_emerald),
                  AppThemeMode.CRIMSON to stringResource(R.string.settings_theme_crimson),
                  AppThemeMode.BLEND to stringResource(R.string.settings_theme_blend),
                  AppThemeMode.GOLD to stringResource(R.string.settings_theme_gold),
                  AppThemeMode.EMERALD_CINEMA to stringResource(R.string.settings_theme_emerald_cinema),
                  AppThemeMode.VIOLET_NIGHT to stringResource(R.string.settings_theme_violet),
                  AppThemeMode.OCEAN_CALM to stringResource(R.string.settings_theme_ocean),
                  // 1.0.13 (Phase 3): the four sample directions.
                  AppThemeMode.ROYAL_CINEMA to
                    stringResource(R.string.settings_theme_royal_cinema),
                  AppThemeMode.NEON_TOKYO to
                    stringResource(R.string.settings_theme_neon_tokyo),
                  AppThemeMode.GLASS_LIGHT to
                    stringResource(R.string.settings_theme_glass_light),
                  AppThemeMode.MANGA to stringResource(R.string.settings_theme_manga),
                ),
              selected = settings.themeMode,
              onSelect = viewModel::setThemeMode,
            )

            SettingsGroupDivider()

            SettingsSegmentedRow(
              title = stringResource(R.string.settings_label_font),
              options =
                listOf(
                  AppFontStyle.VAZIRMATN to stringResource(R.string.font_vazirmatn_title),
                  AppFontStyle.SHABNAM to stringResource(R.string.font_shabnam_title),
                  AppFontStyle.YEKAN to stringResource(R.string.font_yekan_title),
                ),
              selected = settings.fontStyle,
              onSelect = viewModel::setFontStyle,
              testTagPrefix = "settings_font",
              // 1.0.11: each option label renders in its own font, so the
              // difference is visible right here in the picker (the three
              // Persian fonts look close at a glance in body text).
              labelFontFamily = { it.toFontFamily() },
            )

            SettingsGroupDivider()

            SettingsSegmentedRow(
              title = stringResource(R.string.settings_label_language),
              options =
                listOf(
                  AppLanguage.PERSIAN to stringResource(R.string.settings_lang_persian),
                  AppLanguage.ENGLISH to stringResource(R.string.settings_lang_english),
                ),
              selected = settings.language,
              onSelect = viewModel::setLanguage,
              testTagPrefix = "settings_lang",
            )

            SettingsGroupDivider()

            SettingsSegmentedRow(
              title = stringResource(R.string.settings_label_numbers),
              options =
                listOf(
                  NumberFormatMode.AUTO to stringResource(R.string.settings_num_auto),
                  NumberFormatMode.PERSIAN to stringResource(R.string.settings_num_persian),
                  NumberFormatMode.LATIN to stringResource(R.string.settings_num_latin),
                ),
              selected = settings.numberFormatMode,
              onSelect = viewModel::setNumberFormatMode,
              testTagPrefix = "settings_numbers",
            )
          }
        }
      }

      // 2. Playback & Quality
      item(key = "section_playback_quality") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HomeSectionHeader(
            title = stringResource(R.string.settings_section_playback_quality),
            showSeeAll = false,
          )
          SettingsGroupCard {
            SettingsSegmentedRow(
              title = stringResource(R.string.settings_label_default_quality),
              options =
                listOf(
                  DefaultStreamQuality.Q480P to stringResource(R.string.settings_quality_480),
                  DefaultStreamQuality.Q720P to stringResource(R.string.settings_quality_720),
                  DefaultStreamQuality.Q1080P to stringResource(R.string.settings_quality_1080),
                ),
              selected = settings.defaultQuality,
              onSelect = viewModel::setDefaultQuality,
              testTagPrefix = "settings_quality",
            )

            SettingsGroupDivider()

            // 1.0.11: audio language — the anime's original audio is
            // Japanese; some files also carry an English audio track.
            // The choice applies in the player (preferred audio track);
            // when the chosen language is not in the file, the available
            // audio plays instead. Persian dub is not offered (removed
            // in 1.0.2).
            SettingsSegmentedRow(
              title = stringResource(R.string.settings_label_audio_language),
              subtitle = stringResource(R.string.settings_audio_language_desc),
              options =
                listOf(
                  AppAudioLanguage.JAPANESE to stringResource(R.string.settings_audio_japanese),
                  AppAudioLanguage.ENGLISH to stringResource(R.string.settings_audio_english),
                ),
              selected = settings.audioLanguage,
              onSelect = viewModel::setAudioLanguage,
              testTagPrefix = "settings_audio_language",
            )

            SettingsGroupDivider()

            SettingsToggleRow(
              icon = Icons.Rounded.FastForward,
              title = stringResource(R.string.settings_autoplay_next),
              subtitle = stringResource(R.string.settings_autoplay_next_desc),
              checked = settings.autoPlayNextEpisode,
              onCheckedChange = viewModel::setAutoPlayNextEpisode,
              testTag = "settings_toggle_autoplay",
            )

            SettingsGroupDivider()

            SettingsToggleRow(
              icon = Icons.Rounded.ClosedCaption,
              title = stringResource(R.string.settings_enable_subtitles),
              subtitle = stringResource(R.string.settings_enable_subtitles_desc),
              checked = settings.enableSubtitlesByDefault,
              onCheckedChange = viewModel::setEnableSubtitlesByDefault,
              testTag = "settings_toggle_subtitles",
            )

            SettingsGroupDivider()

            // 1.0.60: subtitle style popup (same editor as the player
            // sheet) — opens a dialog, saves on confirm.
            SettingsActionRow(
              icon = Icons.Rounded.Settings,
              title = stringResource(R.string.settings_subtitle_style),
              subtitle = stringResource(R.string.settings_subtitle_style_desc),
              onClick = {
                subtitleDraft = settings.toPlayerSubtitleStyle()
                showSubtitleSettingsDialog = true
              },
              testTag = "settings_action_subtitle_style",
            )

            SettingsGroupDivider()

            SettingsToggleRow(
              icon = Icons.Rounded.DataSaverOn,
              title = stringResource(R.string.settings_data_saver),
              subtitle = stringResource(R.string.settings_data_saver_desc),
              checked = settings.dataSaverEnabled,
              onCheckedChange = viewModel::setDataSaverEnabled,
              testTag = "settings_toggle_data_saver",
            )

          }
        }
      }

      // 3. Cache & Index
      item(key = "section_cache_index") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HomeSectionHeader(
            title = stringResource(R.string.settings_section_cache_index),
            showSeeAll = false,
          )
          SettingsGroupCard {
            SettingsActionRow(
              icon = Icons.Outlined.CleaningServices,
              title = stringResource(R.string.settings_clear_image_cache),
              subtitle =
                stringResource(
                  R.string.settings_clear_image_cache_desc,
                  formatBytesPersian(imageCacheSizeBytes, unitMb, unitKb),
                ),
              onClick = viewModel::clearImageCache,
              testTag = "settings_action_clear_cache",
            )

            SettingsGroupDivider()

            SettingsActionRow(
              icon = Icons.Outlined.DeleteSweep,
              title = stringResource(R.string.settings_clear_history),
              subtitle = stringResource(R.string.settings_clear_history_desc),
              // M-P13: confirm first, like clearing downloads.
              onClick = { showClearHistoryDialog = true },
              testTag = "settings_action_clear_history",
            )

            SettingsGroupDivider()

            SettingsActionRow(
              icon = Icons.Outlined.DeleteForever,
              title = stringResource(R.string.settings_clear_all_downloads),
              subtitle =
                stringResource(
                  R.string.settings_clear_all_downloads_desc,
                  formatBytesPersian(downloadedStorageBytes, unitMb, unitKb),
                ),
              onClick = { showClearDownloadsDialog = true },
              testTag = "settings_action_clear_downloads",
            )

            SettingsGroupDivider()

            SettingsActionRow(
              icon = Icons.Outlined.Cached,
              title = stringResource(R.string.settings_refresh_index),
              subtitle = stringResource(R.string.settings_refresh_index_desc),
              isLoading = isRefreshingIndex,
              onClick = viewModel::refreshAnimeIndex,
              testTag = "settings_action_refresh_index",
            )
          }
        }
      }

      // 3c. Download location (1.0.18): where finished downloads go.
      // Private (in-app) stays the default; new downloads only — old
      // downloads stay where they are, nothing is moved or re-downloaded.
      item(key = "section_download_location") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HomeSectionHeader(
            title = stringResource(R.string.settings_section_download_location),
            showSeeAll = false,
          )
          SettingsGroupCard {
            SettingsSegmentedRow(
              title = stringResource(R.string.settings_section_download_location),
              subtitle = stringResource(R.string.settings_download_location_desc),
              options =
                listOf(
                  DownloadLocation.PRIVATE to
                    stringResource(R.string.settings_download_location_private),
                  DownloadLocation.PUBLIC_DOWNLOADS to
                    stringResource(R.string.settings_download_location_public),
                  DownloadLocation.CUSTOM_FOLDER to
                    stringResource(R.string.settings_download_location_custom),
                ),
              selected = settings.downloadLocation,
              onSelect = viewModel::setDownloadLocation,
              testTagPrefix = "settings_download_location",
            )

            SettingsGroupDivider()

            SettingsActionRow(
              icon = Icons.Outlined.Folder,
              title = stringResource(R.string.settings_download_location_choose_folder),
              subtitle =
                settings.customDownloadFolderUri?.let { uriString ->
                  stringResource(
                    R.string.settings_download_location_current_folder,
                    displayNameForTreeUri(uriString),
                  )
                } ?: stringResource(R.string.settings_download_location_choose_folder_desc),
              onClick = { folderPickerLauncher.launch(null) },
              testTag = "settings_action_choose_download_folder",
            )
          }
        }
      }

      // 3a. Connectivity test (1.0.4): info server + 3 playback servers.
      item(key = "section_connectivity_test") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HomeSectionHeader(
            title = stringResource(R.string.settings_connectivity_title),
            showSeeAll = false,
          )
          SettingsGroupCard {
            ConnectivityTestSection(
              results = connectivityResults,
              isTesting = isTestingConnectivity,
              onRunTest = viewModel::runConnectivityTest,
            )
          }
        }
      }

      // 3b. Playback sources (1.0.5): generic on/off per source, brand-free
      // labels. 1.0.10: these toggles are wired into the playback
      // resolver — turning one off removes that source from probing.
      item(key = "section_playback_sources") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HomeSectionHeader(
            title = stringResource(R.string.settings_section_playback_sources),
            showSeeAll = false,
          )
          SettingsGroupCard {
            SettingsToggleRow(
              icon = Icons.Rounded.PlayArrow,
              title = stringResource(R.string.settings_playback_source_1),
              subtitle = stringResource(R.string.settings_playback_source_1_desc),
              checked = settings.playbackSource1Enabled,
              onCheckedChange = viewModel::setPlaybackSource1Enabled,
              testTag = "settings_toggle_playback_source_1",
            )

            SettingsGroupDivider()

            SettingsToggleRow(
              icon = Icons.Rounded.PlayArrow,
              title = stringResource(R.string.settings_playback_source_2),
              subtitle = stringResource(R.string.settings_playback_source_2_desc),
              checked = settings.playbackSource2Enabled,
              onCheckedChange = viewModel::setPlaybackSource2Enabled,
              testTag = "settings_toggle_playback_source_2",
            )

            SettingsGroupDivider()

            SettingsToggleRow(
              icon = Icons.Rounded.PlayArrow,
              title = stringResource(R.string.settings_playback_source_3),
              subtitle = stringResource(R.string.settings_playback_source_3_desc),
              checked = settings.playbackSource3Enabled,
              onCheckedChange = viewModel::setPlaybackSource3Enabled,
              testTag = "settings_toggle_playback_source_3",
            )

            SettingsGroupDivider()

            // 1.0.25: source 4 = AniVault (English-sub fallback).
            SettingsToggleRow(
              icon = Icons.Rounded.PlayArrow,
              title = stringResource(R.string.settings_playback_source_4),
              subtitle = stringResource(R.string.settings_playback_source_4_desc),
              checked = settings.playbackSource4Enabled,
              onCheckedChange = viewModel::setPlaybackSource4Enabled,
              testTag = "settings_toggle_playback_source_4",
            )
          }
        }
      }

      // 3c. Adult proxy (1.0.41): in-app proxy for the Adults section
      // ONLY — normal anime stays direct. Toggle + editable address
      // (host:port); the Save button (or keyboard Done) saves only a
      // parsable address, an invalid one shows an inline error and
      // is never saved.
      item(key = "section_adult_proxy") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HomeSectionHeader(
            title = stringResource(R.string.settings_section_adult_proxy),
            showSeeAll = false,
          )
          SettingsGroupCard {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              SettingsToggleRow(
                icon = Icons.Outlined.VpnLock,
                title = stringResource(R.string.settings_adult_proxy_title),
                subtitle = stringResource(R.string.settings_adult_proxy_subtitle),
                checked = settings.adultProxyEnabled,
                onCheckedChange = viewModel::setAdultProxyEnabled,
                testTag = "settings_toggle_adult_proxy",
              )

              SettingsGroupDivider()

              // 1.0.43: automatic VPN detection — when the public IP
              // is not Iranian (a VPN is on), the in-app proxy turns
              // off and adult traffic goes direct through the VPN.
              SettingsToggleRow(
                icon = Icons.Outlined.Public,
                title = stringResource(R.string.settings_auto_detect_vpn_title),
                subtitle = stringResource(R.string.settings_auto_detect_vpn_subtitle),
                checked = settings.autoDetectVpn,
                onCheckedChange = viewModel::setAutoDetectVpn,
                testTag = "settings_toggle_auto_detect_vpn",
              )

              SettingsGroupDivider()

              // 1.0.45: live proxy status — which IP country the
              // detector sees and whether the in-app proxy is
              // actually in use right now, so a "VPN on but proxy
              // still active" state is visible at a glance instead
              // of guessable only from black posters.
              val ipCode = ipCountryCode
              Text(
                text =
                  when {
                    !settings.adultProxyEnabled ->
                      stringResource(R.string.settings_proxy_status_off)
                    proxyBypassActive ->
                      stringResource(
                        R.string.settings_proxy_status_bypass,
                        ipCode ?: "?",
                      )
                    ipCode != null ->
                      stringResource(R.string.settings_proxy_status_on, ipCode)
                    else -> stringResource(R.string.settings_proxy_status_unknown)
                  },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              SettingsGroupDivider()

              OutlinedTextField(
                value = proxyAddressText,
                onValueChange = {
                  proxyAddressText = it
                  proxyAddressInvalid = false
                },
                modifier = Modifier.fillMaxWidth().testTag("settings_input_adult_proxy"),
                label = { Text(text = stringResource(R.string.settings_adult_proxy_address_label)) },
                placeholder = {
                  Text(text = stringResource(R.string.settings_adult_proxy_address_hint))
                },
                supportingText = {
                  if (proxyAddressInvalid) {
                    Text(
                      text = stringResource(R.string.settings_adult_proxy_address_invalid),
                      color = MaterialTheme.colorScheme.error,
                    )
                  }
                },
                isError = proxyAddressInvalid,
                singleLine = true,
                keyboardOptions =
                  KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                  ),
                keyboardActions =
                  KeyboardActions(
                    onDone = { saveProxyAddress() },
                  ),
              )

              // 1.0.45: explicit Save button — the address used to
              // save ONLY on keyboard Done, so typing it and leaving
              // the page lost the draft (the field reset to the old
              // saved value). The button saves the draft as typed,
              // and the "saved" note shows when the field matches
              // the saved address.
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { saveProxyAddress() },
                  modifier = Modifier.testTag("settings_save_adult_proxy"),
                ) {
                  Text(text = stringResource(R.string.settings_adult_proxy_save_button))
                }
                if (proxyAddressText.trim() == settings.adultProxyAddress) {
                  Text(
                    text = stringResource(R.string.settings_adult_proxy_saved),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }

              // 1.0.45: test THIS proxy — the address as typed (even
              // unsaved), with a real request through it. Reports
              // working + ms, or failed. Separate result state from
              // the best-proxy test below, so the two never overwrite
              // each other's line.
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedButton(
                  onClick = { viewModel.runSingleProxyTest(proxyAddressText) },
                  enabled =
                    singleProxyTestState !is SettingsViewModel.ProxyTestUiState.Testing,
                  modifier = Modifier.testTag("settings_test_single_proxy"),
                ) {
                  Text(text = stringResource(R.string.settings_proxy_test_single_button))
                }
                if (singleProxyTestState is SettingsViewModel.ProxyTestUiState.Testing) {
                  CircularProgressIndicator(modifier = Modifier.size(20.dp))
                  Text(
                    text = stringResource(R.string.settings_backup_testing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              val singleTestDone =
                singleProxyTestState as? SettingsViewModel.ProxyTestUiState.Done
              if (singleTestDone != null) {
                Text(
                  text = singleTestDone.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color =
                    if (singleTestDone.success) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
              }

              SettingsGroupDivider()

              // 1.0.41: ZEUS backup proxies — country picker (all 62
              // countries the repo has; default DE).
              Text(
                text = stringResource(R.string.settings_backup_country_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              ExposedDropdownMenuBox(
                expanded = countryMenuExpanded,
                onExpandedChange = { countryMenuExpanded = it },
              ) {
                OutlinedTextField(
                  value =
                    "${ZeusProxyList.countryName(settings.backupProxyCountry)} " +
                      "(${settings.backupProxyCountry})",
                  onValueChange = {},
                  readOnly = true,
                  modifier = Modifier.fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .testTag("settings_backup_country"),
                  trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = countryMenuExpanded)
                  },
                  singleLine = true,
                )
                ExposedDropdownMenu(
                  expanded = countryMenuExpanded,
                  onDismissRequest = { countryMenuExpanded = false },
                ) {
                  ZeusProxyList.COUNTRIES.forEach { code ->
                    DropdownMenuItem(
                      text = {
                        Text(text = "${ZeusProxyList.countryName(code)} ($code)")
                      },
                      onClick = {
                        countryMenuExpanded = false
                        viewModel.setBackupCountry(code)
                      },
                    )
                  }
                }
              }

              Text(
                text = stringResource(R.string.settings_backup_public_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              // 1.0.41: backup list — Auto first, then the country's
              // proxies (masked: the password never appears). Tapping
              // a row pins it as the ACTIVE proxy (first in the
              // chain); Auto leaves the primary first.
              Text(
                text = stringResource(R.string.settings_backup_list_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (isLoadingBackupList && backupProxies.isEmpty()) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  CircularProgressIndicator(modifier = Modifier.size(20.dp))
                  Text(
                    text = stringResource(R.string.settings_backup_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              } else {
                Column(
                  modifier = Modifier.fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState()),
                ) {
                  val selectedUrl = settings.backupProxySelection
                  Row(
                    modifier = Modifier.fillMaxWidth()
                      .clickable { viewModel.setBackupSelection("") }
                      .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    RadioButton(
                      selected = selectedUrl.isBlank(),
                      onClick = { viewModel.setBackupSelection("") },
                    )
                    Text(
                      text = stringResource(R.string.settings_backup_auto),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  backupProxies.forEach { endpoint ->
                    val url = endpoint.toUrl()
                    Row(
                      modifier = Modifier.fillMaxWidth()
                        .clickable { viewModel.setBackupSelection(url) }
                        .padding(vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      RadioButton(
                        selected = selectedUrl == url,
                        onClick = { viewModel.setBackupSelection(url) },
                      )
                      Text(
                        text = endpoint.masked(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                    }
                  }
                  if (backupProxies.isEmpty()) {
                    Text(
                      text = stringResource(R.string.settings_backup_empty),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
              if (backupListError) {
                Text(
                  text = stringResource(R.string.settings_backup_error),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
              TextButton(
                onClick = viewModel::refreshBackupList,
                enabled = !isLoadingBackupList,
                modifier = Modifier.testTag("settings_backup_refresh"),
              ) {
                Text(text = stringResource(R.string.settings_backup_refresh))
              }

              SettingsGroupDivider()

              // 1.0.41: best-proxy test — tests the primary + the
              // picked country's list and pins the fastest working
              // one. Only the winner is shown (no per-proxy rows).
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = viewModel::runBestProxyTest,
                  enabled = proxyTestState !is SettingsViewModel.ProxyTestUiState.Testing,
                  modifier = Modifier.testTag("settings_backup_test"),
                ) {
                  Text(text = stringResource(R.string.settings_backup_test_button))
                }
                if (proxyTestState is SettingsViewModel.ProxyTestUiState.Testing) {
                  CircularProgressIndicator(modifier = Modifier.size(20.dp))
                  Text(
                    text = stringResource(R.string.settings_backup_testing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              val testDone = proxyTestState as? SettingsViewModel.ProxyTestUiState.Done
              if (testDone != null) {
                Text(
                  text = testDone.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color =
                    if (testDone.success) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
              }
              // 1.0.62: top-3 fastest healthy backups from the last
              // test (never the active proxy). Tapping a row applies
              // it; the test itself applies nothing anymore. Only the
              // MASKED address + ping are shown — never credentials.
              if (bestProxies.isNotEmpty()) {
                Text(
                  text = stringResource(R.string.settings_backup_top_title),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = stringResource(R.string.settings_backup_top_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                bestProxies.forEachIndexed { index, outcome ->
                  Row(
                    modifier = Modifier.fillMaxWidth()
                      .clickable { viewModel.applyBestProxy(outcome) }
                      .padding(vertical = 4.dp)
                      .testTag("settings_best_proxy_$index"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = outcome.endpoint.masked(),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = "${outcome.latencyMs ?: 0L}ms",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 4. About (with MehrAnimeLogo MEDIUM)
      item(key = "section_about") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          HomeSectionHeader(
            title = stringResource(R.string.settings_section_about),
            showSeeAll = false,
          )
          SettingsGroupCard {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              MehrAnimeLogo(size = MehrAnimeLogoSize.MEDIUM)

              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  shape = RoundedCornerShape(100.dp),
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                  border =
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.AutoAwesome,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text =
                        stringResource(
                          R.string.settings_about_version,
                          toPersianDigitsString(BuildConfig.VERSION_NAME),
                        ),
                      style =
                        MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }

              Text(
                text = stringResource(R.string.settings_about_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              // 1.0.21: maker credit row in the About card.
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.settings_about_maker),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "Amin mehraban",
                  style =
                    MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              SettingsGroupDivider()

              SettingsActionRow(
                icon = Icons.Outlined.Info,
                title = stringResource(R.string.settings_about_us_title),
                subtitle = stringResource(R.string.settings_about_us_subtitle),
                onClick = { activeLegalDialog = SettingsLegalDialog.ABOUT_US },
                testTag = "settings_action_about_us",
              )

              SettingsGroupDivider()

              SettingsActionRow(
                icon = Icons.Outlined.Description,
                title = stringResource(R.string.settings_terms_title),
                subtitle = stringResource(R.string.settings_terms_subtitle),
                onClick = { activeLegalDialog = SettingsLegalDialog.TERMS },
                testTag = "settings_action_terms",
              )

              SettingsGroupDivider()

              // 1.0.31: crash-logger toggle (default OFF). ON installs the
              // handler immediately, OFF uninstalls it immediately — no
              // restart. When off, a crash creates no log file at all.
              SettingsToggleRow(
                icon = Icons.Outlined.BugReport,
                title = stringResource(R.string.settings_crash_log_enabled_title),
                subtitle = stringResource(R.string.settings_crash_log_enabled_subtitle),
                checked = crashLogEnabled,
                onCheckedChange = { enabled ->
                  CrashLogger.setEnabled(context, enabled)
                  crashLogEnabled = enabled
                },
                testTag = "settings_toggle_crash_log",
              )

              SettingsGroupDivider()

              // 1.0.30: share the latest crash log.
              SettingsActionRow(
                icon = Icons.Outlined.BugReport,
                title = stringResource(R.string.settings_crash_log_title),
                subtitle = stringResource(R.string.settings_crash_log_subtitle),
                onClick = { shareCrashLog() },
                testTag = "settings_action_crash_log",
              )

              SettingsGroupDivider()

              // 1.0.46: diagnostics-logger toggle (default OFF). ON
              // records proxy, image and feed events into a ring
              // buffer; OFF auto-saves the buffer to Downloads
              // first. Nothing is recorded while off.
              SettingsToggleRow(
                icon = Icons.Outlined.BugReport,
                title = stringResource(R.string.settings_diag_log_enabled_title),
                subtitle = stringResource(R.string.settings_diag_log_enabled_subtitle),
                checked = diagLogEnabled,
                onCheckedChange = { enabled ->
                  DiagLogger.setEnabled(context, enabled)
                  diagLogEnabled = enabled
                },
                testTag = "settings_toggle_diag_log",
              )

              SettingsGroupDivider()

              // 1.0.46: save the recorded diagnostics log to Downloads.
              SettingsActionRow(
                icon = Icons.Outlined.Description,
                title = stringResource(R.string.settings_diag_log_save_title),
                subtitle = stringResource(R.string.settings_diag_log_save_subtitle),
                onClick = { saveDiagLog() },
                testTag = "settings_action_diag_log_save",
              )

              SettingsGroupDivider()

              // 1.0.46: share the latest saved diagnostics log.
              SettingsActionRow(
                icon = Icons.Outlined.BugReport,
                title = stringResource(R.string.settings_diag_log_title),
                subtitle = stringResource(R.string.settings_diag_log_subtitle),
                onClick = { shareDiagLog() },
                testTag = "settings_action_diag_log",
              )
            }
          }
        }
      }
    }

    activeLegalDialog?.let { dialogType ->
      AlertDialog(
        onDismissRequest = { activeLegalDialog = null },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
          Text(
            text =
              when (dialogType) {
                SettingsLegalDialog.ABOUT_US -> stringResource(R.string.settings_about_us_title)
                SettingsLegalDialog.TERMS -> stringResource(R.string.settings_terms_title)
              },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Text(
            text =
              when (dialogType) {
                SettingsLegalDialog.ABOUT_US -> stringResource(R.string.settings_about_us_body)
                SettingsLegalDialog.TERMS -> stringResource(R.string.settings_terms_body)
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        confirmButton = {
          Button(
            onClick = { activeLegalDialog = null },
            shape = RoundedCornerShape(100.dp),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("settings_dialog_close"),
          ) {
            Text(text = stringResource(R.string.action_close))
          }
        },
      )
    }

    if (showClearHistoryDialog) {
      AlertDialog(
        onDismissRequest = { showClearHistoryDialog = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
          Text(
            text = stringResource(R.string.settings_clear_history),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Text(
            text = stringResource(R.string.settings_clear_history_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showClearHistoryDialog = false
              viewModel.clearWatchHistory()
            },
            shape = RoundedCornerShape(100.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("settings_clear_history_confirm"),
          ) {
            Text(text = stringResource(R.string.downloads_clear_all))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { showClearHistoryDialog = false },
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("settings_clear_history_cancel"),
          ) {
            Text(text = stringResource(R.string.action_cancel))
          }
        },
      )
    }

    if (showClearDownloadsDialog) {
      AlertDialog(
        onDismissRequest = { showClearDownloadsDialog = false },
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
                formatBytesPersian(downloadedStorageBytes, unitMb, unitKb),
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showClearDownloadsDialog = false
              viewModel.clearAllDownloads()
            },
            shape = RoundedCornerShape(100.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("settings_clear_downloads_confirm"),
          ) {
            Text(text = stringResource(R.string.downloads_clear_all))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { showClearDownloadsDialog = false },
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("settings_clear_downloads_cancel"),
          ) {
            Text(text = stringResource(R.string.action_cancel))
          }
        },
      )
    }

    // 1.0.60: subtitle style dialog — the draft is edited here and
    // saved only on confirm (same editor + same shared store as the
    // player sheet).
    if (showSubtitleSettingsDialog) {
      AlertDialog(
        onDismissRequest = { showSubtitleSettingsDialog = false },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
          Text(
            text = stringResource(R.string.settings_subtitle_style),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        },
        text = {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
          ) {
            SubtitleStyleEditor(
              style = subtitleDraft,
              onStyleChanged = { subtitleDraft = it },
            )
          }
        },
        confirmButton = {
          Button(
            onClick = {
              viewModel.setSubtitleStyle(subtitleDraft)
              showSubtitleSettingsDialog = false
            },
            shape = RoundedCornerShape(100.dp),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("settings_subtitle_style_save"),
          ) {
            Text(text = stringResource(R.string.action_save))
          }
        },
        dismissButton = {
          TextButton(
            onClick = { showSubtitleSettingsDialog = false },
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("settings_subtitle_style_cancel"),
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
private fun SettingsGroupCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val mehrColors = LocalMehrColors.current
  Surface(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    shape = RoundedCornerShape(24.dp),
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.42f)),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      content = content,
    )
  }
}

@Composable
private fun SettingsGroupDivider() {
  HorizontalDivider(
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
    thickness = 1.dp,
  )
}

@Composable
private fun <T> SettingsSegmentedRow(
  title: String,
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
  testTagPrefix: String,
  // 1.0.11: optional hint line under the title, and an optional per-option
  // font family — the font row renders each label in its own font so the
  // difference is visible in the picker itself.
  subtitle: String? = null,
  labelFontFamily: ((T) -> FontFamily)? = null,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )

    if (subtitle != null) {
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(100.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        options.forEachIndexed { index, (value, label) ->
          val isSelected = value == selected
          val bgColor by
            animateColorAsState(
              targetValue =
                if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0f),
              label = "segment_bg_$index",
            )
          val textColor by
            animateColorAsState(
              targetValue =
                if (isSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              label = "segment_text_$index",
            )

          Box(
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(100.dp))
                .background(bgColor)
                .clickable { onSelect(value) }
                .padding(horizontal = 8.dp, vertical = 10.dp)
                .testTag("${testTagPrefix}_$index"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = label,
              style =
                MaterialTheme.typography.labelMedium.copy(
                  fontFamily = labelFontFamily?.invoke(value)
                    ?: MaterialTheme.typography.labelMedium.fontFamily,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
              color = textColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

/**
 * 1.0.12: theme picker as a wrapping chip grid (seven themes — a
 * segmented row would squeeze each label). 1.0.13: eleven themes now,
 * each chip shows the theme's accent + accent2 dots, so the choice is
 * visible at a glance. Switching applies
 * app-wide immediately through the same ThemeViewModel/settings flow
 * as before (MainActivity reads `settings.themeMode`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsThemeGrid(
  title: String,
  options: List<Pair<AppThemeMode, String>>,
  selected: AppThemeMode,
  onSelect: (AppThemeMode) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      options.forEachIndexed { index, (value, label) ->
        val isSelected = value == selected
        val bgColor by
          animateColorAsState(
            targetValue =
              if (isSelected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.surfaceContainerLow,
            label = "theme_chip_bg_$index",
          )
        val textColor by
          animateColorAsState(
            targetValue =
              if (isSelected) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            label = "theme_chip_text_$index",
          )
        Surface(
          shape = RoundedCornerShape(100.dp),
          color = bgColor,
          border =
            BorderStroke(
              1.dp,
              if (isSelected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            ),
        ) {
          Row(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(100.dp))
                .clickable { onSelect(value) }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("settings_theme_$index"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            // 1.0.13: two dots — the theme's accent + its accent2 —
            // so the choice reads at a glance (e.g. emerald + crimson
            // for Royal, cyan + pink for Neon).
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(10.dp)
                    .clip(CircleShape)
                    .background(themePreviewAccent(value)),
              )
              Box(
                modifier =
                  Modifier.size(7.dp)
                    .clip(CircleShape)
                    .background(themePreviewSecondary(value)),
              )
            }
            Text(
              text = label,
              style =
                MaterialTheme.typography.labelMedium.copy(
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
              color = textColor,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 4.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(10.dp).size(20.dp),
      )
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
    )
  }
}

@Composable
private fun SettingsActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String,
  isLoading: Boolean = false,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .clickable(enabled = !isLoading, onClick = onClick)
        .padding(vertical = 4.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          modifier = Modifier.padding(10.dp).size(20.dp),
          strokeWidth = 2.dp,
          color = MaterialTheme.colorScheme.primary,
        )
      } else {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(10.dp).size(20.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(modifier = Modifier.width(4.dp))
  }
}

@Composable
private fun ConnectivityTestSection(
  results: List<ConnectivityProbeResult>?,
  isTesting: Boolean,
  onRunTest: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = stringResource(R.string.settings_connectivity_desc),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Button(
      onClick = onRunTest,
      enabled = !isTesting,
      shape = RoundedCornerShape(100.dp),
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .testTag("settings_connectivity_test_button"),
    ) {
      if (isTesting) {
        CircularProgressIndicator(
          modifier = Modifier.size(18.dp),
          strokeWidth = 2.dp,
          color = MaterialTheme.colorScheme.onPrimary,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.settings_connectivity_testing))
      } else {
        Text(text = stringResource(if (results == null) R.string.settings_connectivity_start else R.string.settings_connectivity_retest))
      }
    }

    if (isTesting && results == null) {
      Text(
        text = stringResource(R.string.settings_connectivity_testing_servers),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    results?.forEach { result ->
      SettingsGroupDivider()
      ConnectivityTestResultRow(result = result)
    }
  }
}

@Composable
private fun ConnectivityTestResultRow(result: ConnectivityProbeResult) {
  val label =
    when (result.targetId) {
      ConnectivityProbe.TARGET_INFO -> stringResource(R.string.settings_connectivity_info_server)
      ConnectivityProbe.TARGET_STREAM_1 -> stringResource(R.string.settings_connectivity_stream_1)
      ConnectivityProbe.TARGET_STREAM_2 -> stringResource(R.string.settings_connectivity_stream_2)
      ConnectivityProbe.TARGET_STREAM_3 -> stringResource(R.string.settings_connectivity_stream_3)
      ConnectivityProbe.TARGET_STREAM_4 -> stringResource(R.string.settings_connectivity_stream_4)
      else -> stringResource(R.string.settings_connectivity_server)
    }
  val statusColor =
    if (result.isOk) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.error
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .padding(vertical = 4.dp)
        .testTag("settings_connectivity_result_${result.targetId}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier.size(10.dp)
          .clip(CircleShape)
          .background(statusColor),
    )
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = connectivityResultDetail(result),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/**
 * One detail line per probe: status first, then the IP from DNS, the HTTP
 * code and the elapsed time when known. The IP keeps Latin digits (it is
 * an address, not a number to localise); codes and times use Persian digits
 * like the rest of Settings.
 */
@Composable
private fun connectivityResultDetail(result: ConnectivityProbeResult): String {
  val status =
    if (result.isOk) {
      stringResource(R.string.settings_connectivity_ok)
    } else {
      when (result.errorKind) {
        ProbeErrorKind.DNS -> stringResource(R.string.settings_connectivity_err_dns)
        ProbeErrorKind.TIMEOUT -> stringResource(R.string.settings_connectivity_err_timeout)
        ProbeErrorKind.TLS -> stringResource(R.string.settings_connectivity_err_tls)
        ProbeErrorKind.HTTP -> stringResource(R.string.settings_connectivity_err_http)
        ProbeErrorKind.NETWORK -> stringResource(R.string.settings_connectivity_err_network)
        ProbeErrorKind.UNKNOWN, null -> stringResource(R.string.settings_connectivity_err_unknown)
      }
    }
  val parts =
    mutableListOf(status).apply {
      result.resolvedIp?.let { add("IP: $it") }
      result.httpCode?.let { add(stringResource(R.string.settings_connectivity_code, toPersianDigitsString(it.toString()))) }
      add(stringResource(R.string.settings_connectivity_duration, toPersianDigitsString(result.durationMs.toString())))
      // 1.0.14: the host the app actually uses for this server, and a
      // marker when it is a failover host rather than the primary.
      result.activeHost?.let { add(stringResource(R.string.settings_connectivity_host, it)) }
      if (result.failoverActive) add(stringResource(R.string.settings_connectivity_failover))
    }
  return parts.joinToString(" • ")
}

/**
 * 1.0.18: a readable name for a SAF tree URI, for the Settings subtitle.
 * Tree URIs look like
 * `content://com.android.externalstorage.documents/tree/primary%3ADownload%2FMehrAnime`
 * (decoded: `.../tree/primary:Download/MehrAnime`) — show the last
 * segment without the `primary:` volume prefix ("MehrAnime", or
 * "Download" for the Downloads root itself).
 */
private fun displayNameForTreeUri(uriString: String): String {
  val decoded = runCatching { Uri.decode(uriString) }.getOrNull() ?: uriString
  val last = decoded.substringAfterLast('/', decoded).ifBlank { decoded }
  return last.substringAfter(':', last).ifBlank { last }
}

private fun formatBytesPersian(bytes: Long, unitMb: String, unitKb: String): String {
  if (bytes <= 0L) return toPersianDigitsString("0 $unitMb")
  val kb = bytes / 1024.0
  val mb = kb / 1024.0
  val formatted =
    if (mb >= 1.0) String.format(java.util.Locale.US, "%.1f %s", mb, unitMb)
    else String.format(java.util.Locale.US, "%.0f %s", kb.coerceAtLeast(1.0), unitKb)
  return toPersianDigitsString(formatted)
}
