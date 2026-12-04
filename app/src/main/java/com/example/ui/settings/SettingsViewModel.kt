package com.example.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.example.R
import com.example.data.remote.common.ConnectivityProbe
import com.example.data.remote.common.ConnectivityProbeResult
import com.example.data.remote.common.NetworkModule
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.common.ProxyEndpoint
import com.example.data.remote.common.ProxyTester
import com.example.data.remote.common.ProxyTestOutcome
import com.example.data.remote.common.ZeusProxyList
import kotlinx.coroutines.Job
import com.example.domain.model.AppAudioLanguage
import com.example.domain.model.AppFontStyle
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeMode
import com.example.domain.model.DefaultStreamQuality
import com.example.domain.model.DownloadLocation
import com.example.domain.model.NumberFormatMode
import com.example.domain.model.UserSettings
import com.example.domain.repository.AnimeRepository
import com.example.domain.repository.DownloadRepository
import com.example.domain.repository.LibraryRepository
import com.example.domain.repository.SettingsRepository
import com.example.ui.player.PlayerSubtitleStyle
import com.example.ui.player.PlayerSubtitleStyleStore
import com.example.ui.player.migrateSubtitleExtrasToSharedStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(
  private val appContext: Context,
  private val settingsRepository: SettingsRepository,
  private val libraryRepository: LibraryRepository,
  private val animeRepository: AnimeRepository,
  private val downloadRepository: DownloadRepository? = null,
) : ViewModel() {

  val settings: StateFlow<UserSettings> =
    settingsRepository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = UserSettings(),
    )

  private val _imageCacheSizeBytes = MutableStateFlow(0L)
  val imageCacheSizeBytes: StateFlow<Long> = _imageCacheSizeBytes.asStateFlow()

  private val _downloadedStorageBytes = MutableStateFlow(0L)
  val downloadedStorageBytes: StateFlow<Long> = _downloadedStorageBytes.asStateFlow()

  private val _isRefreshingIndex = MutableStateFlow(false)
  val isRefreshingIndex: StateFlow<Boolean> = _isRefreshingIndex.asStateFlow()

  // 1.0.4: connectivity-test results live in the ViewModel, so a rotation
  // does not wipe them. Null = never tested since the app started.
  private val _connectivityResults = MutableStateFlow<List<ConnectivityProbeResult>?>(null)
  val connectivityResults: StateFlow<List<ConnectivityProbeResult>?> =
    _connectivityResults.asStateFlow()

  private val _isTestingConnectivity = MutableStateFlow(false)
  val isTestingConnectivity: StateFlow<Boolean> = _isTestingConnectivity.asStateFlow()

  // 1.0.41: ZEUS backup-proxy list for the picked country (cached
  // list first, refreshed on demand). Empty = not loaded yet.
  private val _backupProxies = MutableStateFlow<List<ProxyEndpoint>>(emptyList())
  val backupProxies: StateFlow<List<ProxyEndpoint>> = _backupProxies.asStateFlow()

  private val _isLoadingBackupList = MutableStateFlow(false)
  val isLoadingBackupList: StateFlow<Boolean> = _isLoadingBackupList.asStateFlow()

  private val _backupListError = MutableStateFlow(false)
  val backupListError: StateFlow<Boolean> = _backupListError.asStateFlow()

  // 1.0.41: best-proxy test result. 1.0.62: the test NO LONGER
  // auto-applies anything — it fills bestProxies (top 3, see below)
  // and the user taps a row to apply it (Amin's call, 2026-12-05,
  // reversing the 1.0.41 "only the winner" call).
  sealed interface ProxyTestUiState {
    data object Idle : ProxyTestUiState

    data object Testing : ProxyTestUiState

    data class Done(val message: String, val success: Boolean) : ProxyTestUiState
  }

  private val _proxyTestState = MutableStateFlow<ProxyTestUiState>(ProxyTestUiState.Idle)
  val proxyTestState: StateFlow<ProxyTestUiState> = _proxyTestState.asStateFlow()

  private var proxyTestJob: Job? = null

  // 1.0.62: top-3 healthy backups from the last best-proxy test,
  // excluding the currently active proxy. Empty = no test yet, or
  // no healthy backup. Cleared when a new test starts; a row leaves
  // the list once the user applies it.
  private val _bestProxies = MutableStateFlow<List<ProxyTestOutcome>>(emptyList())
  val bestProxies: StateFlow<List<ProxyTestOutcome>> = _bestProxies.asStateFlow()

  // 1.0.45: single-proxy test result — the same Idle/Testing/Done
  // shape as the best-proxy test, but a SEPARATE state, so the two
  // buttons never overwrite each other's result line.
  private val _singleProxyTestState =
    MutableStateFlow<ProxyTestUiState>(ProxyTestUiState.Idle)
  val singleProxyTestState: StateFlow<ProxyTestUiState> =
    _singleProxyTestState.asStateFlow()

  private var singleProxyTestJob: Job? = null

  // M-P11: one slot of buffer so an event emitted before the screen starts
  // collecting (e.g. right after a rotation) is not lost.
  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 1)
  val events: SharedFlow<String> = _events.asSharedFlow()

  init {
    // 1.0.60: one-time subtitle migration (player-local store ->
    // shared store) so the Settings popup shows the values the
    // player panel already saved. Idempotent; see
    // migrateSubtitleExtrasToSharedStore.
    viewModelScope.launch {
      migrateSubtitleExtrasToSharedStore(
        settingsRepository,
        PlayerSubtitleStyleStore(appContext),
      )
    }
    refreshImageCacheSize()
    refreshDownloadedStorageSize()
    downloadRepository?.let { repo ->
      viewModelScope.launch {
        repo.observeAllDownloads().collect {
          _downloadedStorageBytes.value =
            withContext(Dispatchers.IO) { repo.getTotalDownloadedBytes() }
        }
      }
    }
  }

  fun setThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { settingsRepository.updateThemeMode(mode) }
  }

  fun setFontStyle(style: AppFontStyle) {
    viewModelScope.launch { settingsRepository.updateFontStyle(style) }
  }

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch { settingsRepository.updateLanguage(language) }
  }

  fun setNumberFormatMode(mode: NumberFormatMode) {
    viewModelScope.launch { settingsRepository.updateNumberFormatMode(mode) }
  }

  fun setDefaultQuality(quality: DefaultStreamQuality) {
    viewModelScope.launch { settingsRepository.updateDefaultQuality(quality) }
  }

  // 1.0.11: preferred anime audio language (Japanese original by default).
  fun setAudioLanguage(language: AppAudioLanguage) {
    viewModelScope.launch { settingsRepository.updateAudioLanguage(language) }
  }

  fun setAutoPlayNextEpisode(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updateAutoPlayNextEpisode(enabled) }
  }

  fun setEnableSubtitlesByDefault(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updateEnableSubtitlesByDefault(enabled) }
  }

  // 1.0.60: the Settings subtitle popup saves the whole style in one
  // call — the same eight fields the player panel writes one by one
  // (see PlayerActivity.onSubtitleStyleChanged). One shared store, so
  // the two UIs always agree.
  fun setSubtitleStyle(style: PlayerSubtitleStyle) {
    viewModelScope.launch {
      settingsRepository.updateSubtitleFontSize(style.fontSizeSp)
      settingsRepository.updateSubtitleTextColor(style.textColor.name)
      settingsRepository.updateSubtitleBackground(style.background.name)
      settingsRepository.updateSubtitleFontFamily(style.fontFamily.name)
      settingsRepository.updateSubtitleBold(style.bold)
      settingsRepository.updateSubtitleVerticalPosition(style.verticalPosition.name)
      settingsRepository.updateSubtitleOffsetMs(style.subtitleOffsetMs)
      settingsRepository.updateSubtitleMaxLineMs(style.maxLineDurationMs)
    }
  }

  fun setDataSaverEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updateDataSaverEnabled(enabled) }
  }

  // 1.0.18: where finished downloads are placed (private by default).
  fun setDownloadLocation(location: DownloadLocation) {
    viewModelScope.launch { settingsRepository.updateDownloadLocation(location) }
  }

  /**
   * 1.0.18: the user picked a custom folder with the system picker (the
   * screen already took the persistable URI permission). Saving the URI
   * also switches the location to CUSTOM_FOLDER, so picking a folder is
   * one tap, not two.
   */
  fun setCustomDownloadFolder(uriString: String) {
    viewModelScope.launch {
      settingsRepository.updateCustomDownloadFolderUri(uriString)
      settingsRepository.updateDownloadLocation(DownloadLocation.CUSTOM_FOLDER)
    }
  }

  // 1.0.5 (group H): generic playback-source toggles.
  fun setPlaybackSource1Enabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updatePlaybackSource1Enabled(enabled) }
  }

  fun setPlaybackSource2Enabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updatePlaybackSource2Enabled(enabled) }
  }

  fun setPlaybackSource3Enabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updatePlaybackSource3Enabled(enabled) }
  }

  // 1.0.25: source 4 = AniVault.
  fun setPlaybackSource4Enabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updatePlaybackSource4Enabled(enabled) }
  }

  // 1.0.41: adult proxy (Adults section only) — toggle + address.
  fun setAdultProxyEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updateAdultProxyEnabled(enabled) }
  }

  fun setAdultProxyAddress(address: String) {
    viewModelScope.launch { settingsRepository.updateAdultProxyAddress(address) }
  }

  // 1.0.41: ZEUS backup proxies — country + pinned backup ("" = Auto).
  // MainShell picks a new country/selection up into the holder (and
  // the WebView override) automatically; the list itself is pushed
  // to the holder by loadBackupList below.
  fun setBackupCountry(country: String) {
    viewModelScope.launch {
      val code = country.trim().uppercase()
      settingsRepository.updateBackupProxyCountry(code)
      loadBackupList(code, refresh = true)
    }
  }

  fun setBackupSelection(selection: String) {
    viewModelScope.launch { settingsRepository.updateBackupProxySelection(selection.trim()) }
  }

  // 1.0.43: automatic VPN detection — MainShell picks the flip up
  // into the holder (and clears the bypass when it turns OFF).
  fun setAutoDetectVpn(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.updateAutoDetectVpn(enabled) }
  }

  /**
   * 1.0.41: loads the picked country's backup list — the cached file
   * first (instant, offline), then a network refresh when asked or
   * when there is no cache. A failed refresh keeps the cached list
   * (if any) and flags the error; the user can retry. Never throws.
   */
  fun loadBackupList(country: String, refresh: Boolean) {
    viewModelScope.launch {
      if (_isLoadingBackupList.value) return@launch
      _isLoadingBackupList.value = true
      _backupListError.value = false
      try {
        val cached = withContext(Dispatchers.IO) { ZeusProxyList.loadCached(appContext, country) }
        if (cached != null) {
          _backupProxies.value = cached
          NetworkModule.updateBackupProxies(cached)
        }
        if (refresh || cached == null) {
          val fresh =
            ZeusProxyList.fetchCountry(
              appContext,
              country,
              NetworkModule.provideStreamingOkHttpClient(),
            )
          _backupProxies.value = fresh
          NetworkModule.updateBackupProxies(fresh)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        _backupListError.value = true
      } finally {
        _isLoadingBackupList.value = false
      }
    }
  }

  fun refreshBackupList() {
    loadBackupList(settings.value.backupProxyCountry, refresh = true)
  }

  @OptIn(ExperimentalCoilApi::class)
  fun clearImageCache() {
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        val loader = appContext.imageLoader
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
      }
      refreshImageCacheSize()
      _events.emit(appContext.getString(R.string.settings_msg_image_cache_cleared))
    }
  }

  fun clearWatchHistory() {
    viewModelScope.launch {
      libraryRepository.clearContinueWatching()
      _events.emit(appContext.getString(R.string.settings_msg_history_cleared))
    }
  }

  fun refreshAnimeIndex() {
    if (_isRefreshingIndex.value) return
    viewModelScope.launch {
      _isRefreshingIndex.value = true
      try {
        // M-P17: a failed list (or a throw) must report failure, not success.
        // 1.0.10: the home feeds are one source call now — refreshing the
        // index re-fetches them. (DESIGN §2: getSourceHomeFeeds takes
        // forceRefresh; the repo's 5-min cache is bypassed for a manual
        // refresh.)
        val result = animeRepository.getSourceHomeFeeds(forceRefresh = true)
        if (result is NetworkResult.Success) {
          _events.emit(appContext.getString(R.string.settings_msg_index_refreshed))
        } else {
          _events.emit(appContext.getString(R.string.settings_msg_index_refresh_failed))
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _events.emit(appContext.getString(R.string.settings_msg_index_refresh_failed))
      } finally {
        _isRefreshingIndex.value = false
      }
    }
  }

  /**
   * 1.0.4: probes the info server + the 4 playback servers in parallel
   * (see ConnectivityProbe). A second tap while a test is running is
   * ignored. Previous results stay visible until the new ones arrive.
   */
  fun runConnectivityTest() {
    if (_isTestingConnectivity.value) return
    viewModelScope.launch {
      _isTestingConnectivity.value = true
      try {
        _connectivityResults.value = ConnectivityProbe.runAll()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Individual probes never throw (each failure is a result), so
        // reaching here means something unexpected broke the whole run.
        // Keep the previous results; the button stays usable for a retry.
      } finally {
        _isTestingConnectivity.value = false
      }
    }
  }

  /**
   * 1.0.41: best-proxy test. Tests the primary + the picked
   * country's list concurrently (a real request through each proxy,
   * 4 s each). The primary wins ties. When nothing works, the
   * previous active proxy stays and the failure is reported honestly.
   * A second tap while testing is ignored; leaving the screen cancels
   * the job (onCleared).
   * 1.0.62: the test NO LONGER applies anything itself. It fills
   * [bestProxies] with the 3 fastest healthy backups except the
   * currently active proxy ([ProxyTester.pickTop3]) and the user taps
   * a row to apply it ([applyBestProxy]). The "primary is fastest"
   * message stays, but the selection is left untouched.
   */
  fun runBestProxyTest() {
    if (_proxyTestState.value == ProxyTestUiState.Testing) return
    proxyTestJob?.cancel()
    proxyTestJob =
      viewModelScope.launch {
        _proxyTestState.value = ProxyTestUiState.Testing
        _bestProxies.value = emptyList()
        try {
          val s = settings.value
          val primary = ProxyEndpoint.parse(s.adultProxyAddress)
          var list = _backupProxies.value
          if (list.isEmpty()) {
            list =
              runCatching {
                ZeusProxyList.fetchCountry(
                  appContext,
                  s.backupProxyCountry,
                  NetworkModule.provideStreamingOkHttpClient(),
                )
              }.getOrNull()
                ?: withContext(Dispatchers.IO) {
                  ZeusProxyList.loadCached(appContext, s.backupProxyCountry)
                }
                ?: emptyList()
            if (list.isNotEmpty()) {
              _backupProxies.value = list
              NetworkModule.updateBackupProxies(list)
            }
          }
          val candidates = listOfNotNull(primary) + list
          if (candidates.isEmpty()) {
            _proxyTestState.value =
              ProxyTestUiState.Done(
                appContext.getString(R.string.settings_backup_test_none),
                false,
              )
            return@launch
          }
          val outcomes = ProxyTester.testProxies(candidates)
          val best = ProxyTester.pickBest(primary, outcomes)
          if (best == null) {
            _proxyTestState.value =
              ProxyTestUiState.Done(
                appContext.getString(R.string.settings_backup_test_none),
                false,
              )
            return@launch
          }
          // 1.0.62: the test only MEASURES — the active proxy is left
          // untouched until the user taps a row (see applyBestProxy).
          val active = ProxyEndpoint.parse(s.backupProxySelection) ?: primary
          _bestProxies.value = ProxyTester.pickTop3(active, outcomes)
          val latency = outcomes.firstOrNull { it.endpoint == best }?.latencyMs ?: 0L
          if (best == primary) {
            _proxyTestState.value =
              ProxyTestUiState.Done(
                appContext.getString(R.string.settings_backup_test_primary, latency),
                true,
              )
          } else {
            _proxyTestState.value =
              ProxyTestUiState.Done(
                appContext.getString(
                  R.string.settings_backup_test_top,
                  ZeusProxyList.countryName(s.backupProxyCountry),
                  latency,
                ),
                true,
              )
          }
        } catch (e: CancellationException) {
          _proxyTestState.value = ProxyTestUiState.Idle
          throw e
        } catch (_: Exception) {
          _proxyTestState.value =
            ProxyTestUiState.Done(
              appContext.getString(R.string.settings_backup_test_none),
              false,
            )
        }
      }
  }

  /**
   * 1.0.62: applies one of the top-3 rows the user tapped. A backup
   * endpoint is pinned first in the chain; tapping the primary
   * switches back to Auto (primary first). The tapped row leaves the
   * list, and the result line confirms the apply. This is the ONLY
   * place a best-proxy test result changes the active proxy — the
   * test itself never applies anything anymore.
   */
  fun applyBestProxy(outcome: ProxyTestOutcome) {
    val primary = ProxyEndpoint.parse(settings.value.adultProxyAddress)
    if (outcome.endpoint == primary) {
      setBackupSelection("")
    } else {
      setBackupSelection(outcome.endpoint.toUrl())
    }
    _bestProxies.value = _bestProxies.value.filter { it.endpoint != outcome.endpoint }
    _proxyTestState.value =
      ProxyTestUiState.Done(
        appContext.getString(
          R.string.settings_backup_applied,
          outcome.endpoint.masked(),
          outcome.latencyMs ?: 0L,
        ),
        true,
      )
  }

  /**
   * 1.0.45: tests the proxy address AS TYPED in the field — what
   * the user sees is what gets tested, even before it is saved.
   * An unparsable draft reports the invalid-address message and
   * never runs a test. This never changes the saved address or
   * the active proxy; it only reports working + ms, or failed.
   * A second tap while testing is ignored; leaving the screen
   * cancels the job (onCleared).
   */
  fun runSingleProxyTest(draftAddress: String) {
    if (_singleProxyTestState.value == ProxyTestUiState.Testing) return
    val endpoint = ProxyEndpoint.parse(draftAddress.trim())
    if (endpoint == null) {
      _singleProxyTestState.value =
        ProxyTestUiState.Done(
          appContext.getString(R.string.settings_adult_proxy_address_invalid),
          false,
        )
      return
    }
    singleProxyTestJob?.cancel()
    singleProxyTestJob =
      viewModelScope.launch {
        _singleProxyTestState.value = ProxyTestUiState.Testing
        try {
          // 1.0.64: the probe MUST run on Dispatchers.IO — testOne
          // does a BLOCKING OkHttp execute(); on viewModelScope's
          // Main it threw NetworkOnMainThreadException on EVERY tap
          // (a RuntimeException, so testOne's generic catch reported
          // it as "unreachable"). The best test never hit this:
          // testProxies runs each probe in async(Dispatchers.IO).
          val outcome = withContext(Dispatchers.IO) { ProxyTester.testSingle(endpoint) }
          _singleProxyTestState.value =
            if (outcome.latencyMs != null) {
              ProxyTestUiState.Done(
                appContext.getString(
                  R.string.settings_proxy_test_single_ok,
                  endpoint.masked(),
                  outcome.latencyMs,
                ),
                true,
              )
            } else {
              ProxyTestUiState.Done(
                appContext.getString(
                  R.string.settings_proxy_test_single_failed,
                  endpoint.masked(),
                  outcome.error ?: "unreachable",
                ),
                false,
              )
            }
        } catch (e: CancellationException) {
          _singleProxyTestState.value = ProxyTestUiState.Idle
          throw e
        } catch (_: Exception) {
          _singleProxyTestState.value =
            ProxyTestUiState.Done(
              appContext.getString(
                R.string.settings_proxy_test_single_failed,
                endpoint.masked(),
                "unreachable",
              ),
              false,
            )
        }
      }
  }

  override fun onCleared() {
    proxyTestJob?.cancel()
    singleProxyTestJob?.cancel()
    super.onCleared()
  }

  @OptIn(ExperimentalCoilApi::class)
  fun refreshImageCacheSize() {
    viewModelScope.launch(Dispatchers.IO) {
      val size = appContext.imageLoader.diskCache?.size ?: 0L
      _imageCacheSizeBytes.value = size
    }
  }

  fun refreshDownloadedStorageSize() {
    val repo = downloadRepository ?: return
    viewModelScope.launch(Dispatchers.IO) {
      _downloadedStorageBytes.value = repo.getTotalDownloadedBytes()
    }
  }

  fun clearAllDownloads() {
    val repo = downloadRepository ?: return
    viewModelScope.launch {
      withContext(Dispatchers.IO) { repo.clearAllDownloads() }
      refreshDownloadedStorageSize()
      _events.emit(appContext.getString(R.string.settings_msg_downloads_cleared))
    }
  }

  class Factory(
    private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val libraryRepository: LibraryRepository,
    private val animeRepository: AnimeRepository,
    private val downloadRepository: DownloadRepository? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
        return SettingsViewModel(
          appContext.applicationContext,
          settingsRepository,
          libraryRepository,
          animeRepository,
          downloadRepository,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
