package com.example.ui.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.R
import com.example.data.local.SettingsDataStoreRepository
import com.example.data.local.db.MehrAnimeDatabase
import com.example.data.local.db.dao.DownloadDao
import com.example.data.remote.anilist.AniListRemoteDataSource
import com.example.data.remote.anilist.NetworkModule
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.streaming.JsoupStreamingScraper
import com.example.data.remote.streaming.StreamAudioType
import com.example.data.remote.streaming.StreamingFallbackResolver
import com.example.data.repository.AnimeRepositoryImpl
import com.example.data.repository.LibraryRepositoryImpl
import com.example.domain.model.AppLanguage
import com.example.domain.model.ContinueWatchingProgress
import com.example.domain.model.DownloadStatus
import com.example.domain.model.UserSettings
import com.example.ui.home.components.toPersianNumber
import com.example.ui.theme.MehrAnimeTheme
import com.example.ui.webview.WebViewPlayerActivity
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

  private lateinit var exoPlayer: ExoPlayer
  private lateinit var trackSelector: DefaultTrackSelector
  private lateinit var okHttpDataSourceFactory: OkHttpDataSource.Factory
  private lateinit var settingsRepository: SettingsDataStoreRepository
  private lateinit var libraryRepository: LibraryRepositoryImpl
  private lateinit var animeRepository: AnimeRepositoryImpl
  private lateinit var downloadDao: DownloadDao
  private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private var animeId: Int = 0
  private var animeTitle: String = ""
  private var coverImageUrl: String? = null
  private var episodeNumber: Int = 1
  private var episodeTitle by mutableStateOf("")
  private var audioType by mutableStateOf(StreamAudioType.PERSIAN_SUB)
  private var sourceName by mutableStateOf("")
  private var qualityOptions by mutableStateOf<List<PlayerQualityOption>>(emptyList())
  private var preferredQualityLabel: String = "720p"
  private var autoPlayNextEpisode: Boolean = true
  private var dataSaverEnabled: Boolean = false
  private var episodePlaylist: List<Pair<Int, String>> = emptyList()

  private var isPlayingState by mutableStateOf(false)
  private var isBufferingState by mutableStateOf(true)
  private var errorMessageState by mutableStateOf<String?>(null)
  private var currentPositionMsState by mutableLongStateOf(0L)
  private var durationMsState by mutableLongStateOf(0L)
  private var playbackSpeedState by mutableFloatStateOf(1.0f)
  private var isFullscreenState by mutableStateOf(true)
  private var selectedQualityIndexState by mutableIntStateOf(0)
  private var subtitlesEnabledState by mutableStateOf(true)
  private var subtitleStyleState by mutableStateOf(PlayerSubtitleStyle())
  private var upNextState by mutableStateOf<PlayerUpNextState?>(null)

  private var upNextCountdownJob: Job? = null
  private var resolveNextJob: Job? = null
  private var switchAudioJob: Job? = null
  private var isSwitchingAudioState by mutableStateOf(false)
  // M-P9: quality indices that already failed for this playback session, so the
  // auto-fallback on error never retries the same broken stream in a loop.
  private val failedQualityIndices = mutableSetOf<Int>()
  // M-P15: position/episode/quality restored from onSaveInstanceState (preferred
  // over the intent extras), plus whether the intent carried an explicit index.
  private var restoredPositionMs: Long? = null
  private var hasExplicitQualityIndex: Boolean = false

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val appContext = applicationContext
    settingsRepository = SettingsDataStoreRepository(appContext)
    val db = MehrAnimeDatabase.getInstance(appContext)
    downloadDao = db.downloadDao()
    libraryRepository =
      LibraryRepositoryImpl(
        watchlistDao = db.watchlistDao(),
        continueWatchingDao = db.continueWatchingDao(),
        titleMappingDao = db.titleMappingDao(),
      )

    val okHttpClient = NetworkModule.provideOkHttpClient(appContext)
    val moshi = NetworkModule.provideMoshi()
    animeRepository =
      AnimeRepositoryImpl(
        remoteDataSource =
          AniListRemoteDataSource(
            apiService = NetworkModule.provideAniListApiService(okHttpClient, moshi),
            offlineCacheDir = File(appContext.cacheDir, "anilist_offline_cache"),
            moshi = moshi,
          ),
        titleMappingDao = db.titleMappingDao(),
        streamingFallbackResolver =
          StreamingFallbackResolver(
            StreamingFallbackResolver.defaultProviders(
              okHttpClient,
              File(appContext.cacheDir, "streaming"),
            )
          ),
      )

    extractArgs(intent, savedInstanceState)
    applyFullscreenMode(enabled = true)

    okHttpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
    val dataSourceFactory = DefaultDataSource.Factory(this, okHttpDataSourceFactory)
    trackSelector =
      DefaultTrackSelector(this).apply {
        parameters =
          buildUponParameters()
            .apply {
              if (dataSaverEnabled) {
                setMaxVideoSize(854, 480)
              }
              setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabledState)
            }
            .build()
      }

    exoPlayer =
      ExoPlayer.Builder(this)
        .setTrackSelector(trackSelector)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        // M-P6: take audio focus while playing and pause on unplug (becoming noisy).
        .setAudioAttributes(AudioAttributes.DEFAULT, true)
        .setHandleAudioBecomingNoisy(true)
        .build()

    exoPlayer.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          isPlayingState = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          isBufferingState = playbackState == Player.STATE_BUFFERING
          if (playbackState == Player.STATE_READY) {
            errorMessageState = null
            durationMsState = exoPlayer.duration.coerceAtLeast(0L)
          } else if (playbackState == Player.STATE_ENDED) {
            persistContinueWatchingProgress()
            handleEpisodeEnded()
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          isBufferingState = false
          // M-P9: never surface the raw ExoPlayer message (it may embed the
          // stream URL). First try another quality that has not failed yet;
          // only once every quality has failed show the generic error card.
          failedQualityIndices += selectedQualityIndexState
          val nextIndex = qualityOptions.indices.firstOrNull { it !in failedQualityIndices }
          if (nextIndex != null) {
            val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
            selectedQualityIndexState = nextIndex
            loadQualityAtIndex(nextIndex, startPositionMs = resumePos)
          } else {
            errorMessageState = getString(R.string.player_error_default)
          }
        }
      }
    )

    // C7: nothing starts playing until the real settings are known, so Data Saver
    // (480p cap + 480p quality pick) applies from the first seconds, not after
    // playback has already started on the wrong quality.
    lifecycleScope.launch {
      val initialSettings = settingsRepository.settingsFlow.first()
      dataSaverEnabled = initialSettings.dataSaverEnabled
      autoPlayNextEpisode = initialSettings.autoPlayNextEpisode
      preferredQualityLabel =
        if (initialSettings.dataSaverEnabled) "480p" else initialSettings.defaultQuality.label
      if (!hasExplicitQualityIndex) {
        selectedQualityIndexState =
          selectPreferredQualityIndex(
            options = qualityOptions,
            preferredLabel = preferredQualityLabel,
            dataSaver = dataSaverEnabled,
          )
      }
      // M-P14: restore the full subtitle style (font size is already clamped to
      // 14..28sp in SettingsDataStore); unknown stored names fall back safely.
      subtitleStyleState =
        subtitleStyleState.copy(
          fontSizeSp = initialSettings.subtitleFontSizeSp,
          textColor =
            runCatching { SubtitleTextColorOption.valueOf(initialSettings.subtitleTextColorName) }
              .getOrDefault(SubtitleTextColorOption.WHITE),
          background =
            runCatching { SubtitleBackgroundOption.valueOf(initialSettings.subtitleBackgroundName) }
              .getOrDefault(SubtitleBackgroundOption.TRANSLUCENT),
        )
      // M-P5: restore the persisted playback speed.
      playbackSpeedState = initialSettings.playbackSpeed
      exoPlayer.setPlaybackSpeed(playbackSpeedState)
      applySubtitlesEnabled(initialSettings.enableSubtitlesByDefault)
      applyDataSaverTrackLimit()
      // M-P15: a restored instance-state position wins over the intent extra.
      val initialPositionMs =
        restoredPositionMs ?: intent.getLongExtra(EXTRA_INITIAL_POSITION_MS, 0L)
      loadQualityAtIndex(selectedQualityIndexState, startPositionMs = initialPositionMs)
    }

    lifecycleScope.launch {
      while (isActive) {
        if (::exoPlayer.isInitialized) {
          currentPositionMsState = exoPlayer.currentPosition.coerceAtLeast(0L)
          val dur = exoPlayer.duration
          if (dur > 0L) durationMsState = dur
        }
        delay(500L)
      }
    }

    lifecycleScope.launch {
      while (isActive) {
        delay(5_000L)
        if (isPlayingState) {
          persistContinueWatchingProgress()
        }
      }
    }

    setContent {
      val settings by
        settingsRepository.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())

      MehrAnimeTheme(
        themeMode = settings.themeMode,
        fontStyle = settings.fontStyle,
        layoutDirection =
          if (settings.language == AppLanguage.ENGLISH) androidx.compose.ui.unit.LayoutDirection.Ltr
          else androidx.compose.ui.unit.LayoutDirection.Rtl,
        numberFormatMode = settings.numberFormatMode,
        language = settings.language,
      ) {
        PlayerScreen(
          player = exoPlayer,
          animeTitle = animeTitle,
          episodeTitle = episodeTitle,
          sourceName = sourceName,
          audioLabel = stringResource(audioType.labelRes),
          isPlaying = isPlayingState,
          isBuffering = isBufferingState,
          errorMessage = errorMessageState,
          currentPositionMs = currentPositionMsState,
          durationMs = durationMsState,
          playbackSpeed = playbackSpeedState,
          isFullscreen = isFullscreenState,
          subtitlesEnabled = subtitlesEnabledState,
          subtitleStyle = subtitleStyleState,
          qualityOptions = qualityOptions,
          selectedQualityIndex = selectedQualityIndexState,
          audioType = audioType,
          isSwitchingAudio = isSwitchingAudioState,
          upNextState = upNextState,
          onPlayNextNow = { playNextEpisode() },
          onCancelUpNext = { dismissUpNext() },
          onBackClick = {
            persistContinueWatchingProgress()
            finish()
          },
          onPlayPauseToggle = {
            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
          },
          onSeekTo = { position ->
            // M-P8: clamp into [0, duration] so a seek can never overshoot the end.
            val dur = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
            exoPlayer.seekTo(position.coerceIn(0L, dur))
            currentPositionMsState = exoPlayer.currentPosition.coerceAtLeast(0L)
          },
          onSeekBy = { deltaMs ->
            val dur = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
            val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, dur)
            exoPlayer.seekTo(target)
            currentPositionMsState = exoPlayer.currentPosition.coerceAtLeast(0L)
          },
          onSpeedSelected = { speed ->
            playbackSpeedState = speed
            exoPlayer.setPlaybackSpeed(speed)
            // M-P5: persist the speed so the next playback restores it.
            lifecycleScope.launch { settingsRepository.updatePlaybackSpeed(speed) }
          },
          onSubtitlesEnabledChanged = { enabled ->
            applySubtitlesEnabled(enabled)
            lifecycleScope.launch {
              settingsRepository.updateEnableSubtitlesByDefault(enabled)
            }
          },
          onSubtitleStyleChanged = { newStyle ->
            subtitleStyleState = newStyle
            // M-P14: persist colour and background too, not just the font size.
            lifecycleScope.launch {
              settingsRepository.updateSubtitleFontSize(newStyle.fontSizeSp)
              settingsRepository.updateSubtitleTextColor(newStyle.textColor.name)
              settingsRepository.updateSubtitleBackground(newStyle.background.name)
            }
          },
          onQualitySelected = { index ->
            if (index != selectedQualityIndexState) {
              val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
              selectedQualityIndexState = index
              failedQualityIndices.clear()
              loadQualityAtIndex(index, startPositionMs = resumePos)
            }
          },
          onAudioSelected = { newType -> switchAudioType(newType) },
          onToggleFullscreen = {
            val next = !isFullscreenState
            isFullscreenState = next
            applyFullscreenMode(next)
          },
          onRetry = {
            val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
            failedQualityIndices.clear()
            loadQualityAtIndex(selectedQualityIndexState, startPositionMs = resumePos)
          },
        )
      }
    }
  }

  private fun extractArgs(intent: Intent, savedInstanceState: Bundle? = null) {
    animeId = intent.getIntExtra(EXTRA_ANIME_ID, 0)
    animeTitle = intent.getStringExtra(EXTRA_ANIME_TITLE).orEmpty()
    coverImageUrl = intent.getStringExtra(EXTRA_COVER_IMAGE_URL)
    episodeNumber = intent.getIntExtra(EXTRA_EPISODE_NUMBER, 1)
    episodeTitle =
      intent.getStringExtra(EXTRA_EPISODE_TITLE).orEmpty().ifBlank {
        getString(R.string.episode_fallback_title, toPersianNumber(episodeNumber))
      }
    audioType =
      intent.getStringExtra(EXTRA_AUDIO_TYPE)?.let { name ->
        runCatching { StreamAudioType.valueOf(name) }.getOrNull()
      } ?: StreamAudioType.PERSIAN_SUB
    sourceName = intent.getStringExtra(EXTRA_SOURCE_NAME).orEmpty()
    preferredQualityLabel = intent.getStringExtra(EXTRA_PREFERRED_QUALITY).orEmpty().ifBlank { "720p" }
    autoPlayNextEpisode = intent.getBooleanExtra(EXTRA_AUTO_PLAY_NEXT, true)
    subtitlesEnabledState = intent.getBooleanExtra(EXTRA_ENABLE_SUBTITLES, true)
    dataSaverEnabled = intent.getBooleanExtra(EXTRA_DATA_SAVER, false)

    val epNums = intent.getIntArrayExtra(EXTRA_EPISODE_NUMBERS) ?: intArrayOf()
    val epTitles = intent.getStringArrayListExtra(EXTRA_EPISODE_TITLES).orEmpty()
    episodePlaylist =
      epNums.mapIndexed { idx, num ->
        val rawTitle = epTitles.getOrNull(idx).orEmpty()
        num to
          rawTitle.ifBlank {
            getString(R.string.episode_fallback_title, toPersianNumber(num))
          }
      }

    val urls = intent.getStringArrayListExtra(EXTRA_QUALITY_URLS).orEmpty()
    val labels = intent.getStringArrayListExtra(EXTRA_QUALITY_LABELS).orEmpty()
    val referers = intent.getStringArrayListExtra(EXTRA_QUALITY_REFERERS).orEmpty()
    val userAgents = intent.getStringArrayListExtra(EXTRA_QUALITY_USER_AGENTS).orEmpty()

    qualityOptions =
      urls.mapIndexed { idx, url ->
        PlayerQualityOption(
          url = url,
          qualityLabel =
            labels.getOrNull(idx).orEmpty().ifBlank { getString(R.string.player_quality_standard) },
          referer = referers.getOrNull(idx).orEmpty(),
          userAgent =
            userAgents.getOrNull(idx).orEmpty().ifBlank { JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT },
        )
      }

    val explicitIndex = intent.getIntExtra(EXTRA_SELECTED_QUALITY_INDEX, -1)
    hasExplicitQualityIndex = explicitIndex in qualityOptions.indices
    selectedQualityIndexState =
      if (hasExplicitQualityIndex) {
        explicitIndex
      } else {
        selectPreferredQualityIndex(
          options = qualityOptions,
          preferredLabel = preferredQualityLabel,
          dataSaver = dataSaverEnabled,
        )
      }

    // M-P15: a saved instance state (rotation / process recreation) wins over the
    // intent extras for episode, quality and start position.
    if (savedInstanceState != null) {
      episodeNumber = savedInstanceState.getInt(KEY_SAVED_EPISODE_NUMBER, episodeNumber)
      savedInstanceState.getString(KEY_SAVED_EPISODE_TITLE)?.takeIf { it.isNotBlank() }?.let {
        episodeTitle = it
      }
      savedInstanceState.getString(KEY_SAVED_AUDIO_TYPE)?.let { name ->
        runCatching { StreamAudioType.valueOf(name) }.getOrNull()?.let { audioType = it }
      }
      val savedQualityIndex = savedInstanceState.getInt(KEY_SAVED_QUALITY_INDEX, -1)
      if (savedQualityIndex in qualityOptions.indices) {
        selectedQualityIndexState = savedQualityIndex
        hasExplicitQualityIndex = true
      }
      if (savedInstanceState.containsKey(KEY_SAVED_POSITION_MS)) {
        restoredPositionMs = savedInstanceState.getLong(KEY_SAVED_POSITION_MS, 0L)
      }
    }
  }

  private fun selectPreferredQualityIndex(
    options: List<PlayerQualityOption>,
    preferredLabel: String,
    dataSaver: Boolean,
  ): Int {
    if (options.isEmpty()) return 0
    if (dataSaver) {
      val exact480 = options.indexOfFirst { it.qualityLabel.contains("480", ignoreCase = true) }
      if (exact480 >= 0) return exact480
      val lowestIdx =
        options.indices.minByOrNull { idx ->
          Regex("""(\d+)""").find(options[idx].qualityLabel)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: Int.MAX_VALUE
        }
      return lowestIdx ?: 0
    }
    val preferredMatch =
      options.indexOfFirst { it.qualityLabel.contains(preferredLabel, ignoreCase = true) }
    return if (preferredMatch >= 0) preferredMatch else 0
  }

  private fun findNextEpisode(): Pair<Int, String>? {
    if (episodePlaylist.isEmpty()) return null
    val currentIndex = episodePlaylist.indexOfFirst { it.first == episodeNumber }
    if (currentIndex >= 0 && currentIndex + 1 < episodePlaylist.size) {
      return episodePlaylist[currentIndex + 1]
    }
    return episodePlaylist.firstOrNull { it.first > episodeNumber }
  }

  private fun handleEpisodeEnded() {
    val nextEp = findNextEpisode() ?: return
    if (upNextState != null) return

    upNextCountdownJob?.cancel()
    val initialCountdown = if (autoPlayNextEpisode) 5 else 0
    upNextState =
      PlayerUpNextState(
        nextEpisodeNumber = nextEp.first,
        nextEpisodeTitle = nextEp.second,
        coverImageUrl = coverImageUrl,
        countdownSeconds = initialCountdown,
        autoPlayEnabled = autoPlayNextEpisode,
      )

    if (autoPlayNextEpisode) {
      upNextCountdownJob =
        lifecycleScope.launch {
          var remaining = initialCountdown
          while (remaining > 0 && isActive) {
            delay(1_000L)
            remaining -= 1
            upNextState = upNextState?.copy(countdownSeconds = remaining)
          }
          if (isActive && upNextState != null) {
            playNextEpisode()
          }
        }
    }
  }

  private fun dismissUpNext() {
    upNextCountdownJob?.cancel()
    resolveNextJob?.cancel()
    upNextState = null
  }

  private fun playNextEpisode() {
    val target = upNextState ?: return
    if (target.isLoading) return

    upNextCountdownJob?.cancel()
    resolveNextJob?.cancel()
    upNextState = target.copy(isLoading = true, errorMessage = null)

    resolveNextJob =
      lifecycleScope.launch {
        val nextNum = target.nextEpisodeNumber
        val nextTitle = target.nextEpisodeTitle

        // 1. Check offline downloaded file first
        val downloadId = "${animeId}_ep_${nextNum}_${audioType.name}"
        val downloaded = downloadDao.getById(downloadId)
        val localFile = downloaded?.localFilePath?.let(::File)?.takeIf { it.exists() }
        if (downloaded?.status == DownloadStatus.COMPLETED.raw && localFile != null) {
          episodeNumber = nextNum
          episodeTitle = nextTitle
          sourceName = downloaded.sourceName
          qualityOptions =
            listOf(
              PlayerQualityOption(
                url = Uri.fromFile(localFile).toString(),
                qualityLabel = downloaded.qualityLabel,
                referer = "",
                userAgent = downloaded.userAgent,
              )
            )
          selectedQualityIndexState = 0
          upNextState = null
          failedQualityIndices.clear()
          loadQualityAtIndex(0, startPositionMs = 0L)
          return@launch
        }

        // 2. Fetch anime details (memory/disk cached) and resolve streams
        val detailsResult = animeRepository.getAnimeDetails(animeId, forceRefresh = false)
        val anime = (detailsResult as? NetworkResult.Success)?.data
        if (anime == null) {
          upNextState =
            target.copy(
              isLoading = false,
              errorMessage = getString(R.string.player_up_next_error),
            )
          return@launch
        }

        when (
          val streamResult =
            animeRepository.resolveEpisodeStreams(
              anime = anime,
              episodeNumber = nextNum,
              audioType = audioType,
            )
        ) {
          is NetworkResult.Success -> {
            val directLinks = streamResult.data.links.filter { it.isDirectHlsOrVideo }
            if (directLinks.isNotEmpty()) {
              val options =
                directLinks.map { link ->
                  PlayerQualityOption(
                    url = link.url,
                    qualityLabel = link.qualityLabel,
                    referer = link.headers["Referer"].orEmpty(),
                    userAgent =
                      link.headers["User-Agent"].orEmpty().ifBlank {
                        JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT
                      },
                  )
                }
              episodeNumber = nextNum
              episodeTitle = nextTitle
              sourceName = streamResult.data.activeSource.persianName
              qualityOptions = options
              selectedQualityIndexState =
                selectPreferredQualityIndex(
                  options = options,
                  preferredLabel = preferredQualityLabel,
                  dataSaver = dataSaverEnabled,
                )
              upNextState = null
              failedQualityIndices.clear()
              loadQualityAtIndex(selectedQualityIndexState, startPositionMs = 0L)
            } else {
              val embedLink = streamResult.data.links.firstOrNull()
              if (embedLink != null) {
                startActivity(
                  WebViewPlayerActivity.createIntent(
                    context = this@PlayerActivity,
                    url = embedLink.url,
                    title = "$animeTitle - $nextTitle",
                    sourceName = streamResult.data.activeSource.persianName,
                    referer = embedLink.headers["Referer"].orEmpty(),
                  )
                )
                finish()
              } else {
                upNextState =
                  target.copy(
                    isLoading = false,
                    errorMessage = getString(R.string.player_up_next_error),
                  )
              }
            }
          }
          is NetworkResult.Error -> {
            upNextState =
              target.copy(
                isLoading = false,
                errorMessage = streamResult.failure.localizedMessage(this@PlayerActivity),
              )
          }
        }
      }
  }

  /**
   * Mid-playback audio switch: re-resolves the same episode with the other
   * audio type and resumes from the current position. A single stream URL
   * has no alternate audio track, so a plain ExoPlayer track switch cannot
   * do this — the other type's links must be resolved fresh (the source's
   * in-memory episode cache makes the re-resolve cheap). On failure the
   * current audio keeps playing and a toast says so.
   */
  private fun switchAudioType(newType: StreamAudioType) {
    if (newType == audioType || isSwitchingAudioState) return
    switchAudioJob?.cancel()
    isSwitchingAudioState = true
    switchAudioJob =
      lifecycleScope.launch {
        val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val detailsResult = animeRepository.getAnimeDetails(animeId, forceRefresh = false)
        val anime = (detailsResult as? NetworkResult.Success)?.data
        if (anime == null) {
          isSwitchingAudioState = false
          Toast.makeText(
            this@PlayerActivity,
            getString(R.string.audio_switch_not_found, getString(newType.labelRes)),
            Toast.LENGTH_SHORT,
          ).show()
          return@launch
        }
        when (
          val streamResult =
            animeRepository.resolveEpisodeStreams(
              anime = anime,
              episodeNumber = episodeNumber,
              audioType = newType,
            )
        ) {
          is NetworkResult.Success -> {
            val directLinks = streamResult.data.links.filter { it.isDirectHlsOrVideo }
            if (directLinks.isNotEmpty()) {
              val options =
                directLinks.map { link ->
                  PlayerQualityOption(
                    url = link.url,
                    qualityLabel = link.qualityLabel,
                    referer = link.headers["Referer"].orEmpty(),
                    userAgent =
                      link.headers["User-Agent"].orEmpty().ifBlank {
                        JsoupStreamingScraper.DEFAULT_BROWSER_USER_AGENT
                      },
                  )
                }
              audioType = newType
              sourceName = streamResult.data.activeSource.persianName
              qualityOptions = options
              selectedQualityIndexState =
                selectPreferredQualityIndex(
                  options = options,
                  preferredLabel = preferredQualityLabel,
                  dataSaver = dataSaverEnabled,
                )
              failedQualityIndices.clear()
              loadQualityAtIndex(selectedQualityIndexState, startPositionMs = resumePos)
            } else {
              Toast.makeText(
                this@PlayerActivity,
                getString(R.string.audio_switch_not_found, getString(newType.labelRes)),
                Toast.LENGTH_SHORT,
              ).show()
            }
          }
          is NetworkResult.Error -> {
            Toast.makeText(
              this@PlayerActivity,
              getString(R.string.audio_switch_not_found, getString(newType.labelRes)),
              Toast.LENGTH_SHORT,
            ).show()
          }
        }
        isSwitchingAudioState = false
      }
  }

  private fun applySubtitlesEnabled(enabled: Boolean) {
    subtitlesEnabledState = enabled
    if (::trackSelector.isInitialized) {
      trackSelector.parameters =
        trackSelector.buildUponParameters()
          .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
          .build()
    }
  }

  /** Re-applies the Data Saver 480p cap with the current [dataSaverEnabled] value. */
  private fun applyDataSaverTrackLimit() {
    if (!::trackSelector.isInitialized) return
    trackSelector.parameters =
      trackSelector.buildUponParameters()
        .apply {
          if (dataSaverEnabled) {
            setMaxVideoSize(854, 480)
          } else {
            setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
          }
        }
        .build()
  }

  private fun loadQualityAtIndex(index: Int, startPositionMs: Long) {
    val option = qualityOptions.getOrNull(index) ?: return
    errorMessageState = null
    isBufferingState = true

    val headers = buildMap {
      if (option.referer.isNotBlank()) put("Referer", option.referer)
      if (option.userAgent.isNotBlank()) put("User-Agent", option.userAgent)
    }
    okHttpDataSourceFactory.setDefaultRequestProperties(headers)

    val mediaItemBuilder = MediaItem.Builder().setUri(option.url)
    if (option.url.contains(".m3u8", ignoreCase = true)) {
      mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
    }

    exoPlayer.setMediaItem(mediaItemBuilder.build(), startPositionMs.coerceAtLeast(0L))
    exoPlayer.prepare()
    exoPlayer.playWhenReady = true
  }

  private fun applyFullscreenMode(enabled: Boolean) {
    requestedOrientation =
      if (enabled) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    if (enabled) {
      controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
      controller.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  /**
   * Builds the progress row to persist, or null when there is nothing worth saving.
   * M-P2: a position within 5s of the end counts as finished, so continue-watching
   * never resumes at the very end of an episode.
   */
  private fun buildProgressToPersist(): ContinueWatchingProgress? {
    if (animeId <= 0 || !::exoPlayer.isInitialized) return null
    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
    val dur = exoPlayer.duration.coerceAtLeast(0L)
    if (pos <= 0L) return null
    val savePos = if (dur > 0 && pos >= dur - 5_000) 0L else pos
    return ContinueWatchingProgress(
      animeId = animeId,
      animeTitle = animeTitle,
      coverImageUrl = coverImageUrl,
      episodeNumber = episodeNumber,
      episodeTitle = episodeTitle,
      positionMs = savePos,
      durationMs = dur,
      lastAudioType = audioType,
      lastSourceName = sourceName.ifBlank { null },
    )
  }

  private fun persistContinueWatchingProgress() {
    val progress = buildProgressToPersist() ?: return
    persistenceScope.launch { libraryRepository.saveWatchProgress(progress) }
  }

  /** Synchronous last write used from onDestroy, before the scope is cancelled. */
  private fun persistContinueWatchingProgressSync() {
    val progress = buildProgressToPersist() ?: return
    runBlocking { libraryRepository.saveWatchProgress(progress) }
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    // M-P15: rotation / recreation restores exactly where playback was.
    if (::exoPlayer.isInitialized) {
      outState.putLong(KEY_SAVED_POSITION_MS, exoPlayer.currentPosition.coerceAtLeast(0L))
    }
    outState.putInt(KEY_SAVED_EPISODE_NUMBER, episodeNumber)
    outState.putString(KEY_SAVED_EPISODE_TITLE, episodeTitle)
    outState.putInt(KEY_SAVED_QUALITY_INDEX, selectedQualityIndexState)
    outState.putString(KEY_SAVED_AUDIO_TYPE, audioType.name)
  }

  override fun onPause() {
    super.onPause()
    persistContinueWatchingProgress()
    if (::exoPlayer.isInitialized) {
      exoPlayer.pause()
    }
  }

  override fun onStop() {
    super.onStop()
    persistContinueWatchingProgress()
  }

  override fun onDestroy() {
    upNextCountdownJob?.cancel()
    resolveNextJob?.cancel()
    switchAudioJob?.cancel()
    // M-P7: the last progress write runs synchronously, then the scope is cancelled
    // so no coroutine outlives the activity.
    persistContinueWatchingProgressSync()
    persistenceScope.cancel()
    if (::exoPlayer.isInitialized) {
      exoPlayer.release()
    }
    super.onDestroy()
  }

  companion object {
    private const val EXTRA_ANIME_ID = "extra_anime_id"
    private const val EXTRA_ANIME_TITLE = "extra_anime_title"
    private const val EXTRA_COVER_IMAGE_URL = "extra_cover_image_url"
    private const val EXTRA_EPISODE_NUMBER = "extra_episode_number"
    private const val EXTRA_EPISODE_TITLE = "extra_episode_title"
    private const val EXTRA_AUDIO_TYPE = "extra_audio_type"
    private const val EXTRA_SOURCE_NAME = "extra_source_name"
    private const val EXTRA_INITIAL_POSITION_MS = "extra_initial_position_ms"
    private const val EXTRA_SELECTED_QUALITY_INDEX = "extra_selected_quality_index"
    private const val EXTRA_PREFERRED_QUALITY = "extra_preferred_quality"
    private const val EXTRA_AUTO_PLAY_NEXT = "extra_auto_play_next"
    private const val EXTRA_ENABLE_SUBTITLES = "extra_enable_subtitles"
    private const val EXTRA_DATA_SAVER = "extra_data_saver"
    private const val EXTRA_EPISODE_NUMBERS = "extra_episode_numbers"
    private const val EXTRA_EPISODE_TITLES = "extra_episode_titles"
    private const val EXTRA_QUALITY_URLS = "extra_quality_urls"
    private const val EXTRA_QUALITY_LABELS = "extra_quality_labels"
    private const val EXTRA_QUALITY_REFERERS = "extra_quality_referers"
    private const val EXTRA_QUALITY_USER_AGENTS = "extra_quality_user_agents"
    private const val KEY_SAVED_POSITION_MS = "saved_position_ms"
    private const val KEY_SAVED_EPISODE_NUMBER = "saved_episode_number"
    private const val KEY_SAVED_EPISODE_TITLE = "saved_episode_title"
    private const val KEY_SAVED_QUALITY_INDEX = "saved_quality_index"
    private const val KEY_SAVED_AUDIO_TYPE = "saved_audio_type"

    fun createIntent(
      context: Context,
      animeId: Int,
      animeTitle: String,
      coverImageUrl: String?,
      episodeNumber: Int,
      episodeTitle: String,
      audioType: StreamAudioType,
      sourceName: String,
      initialPositionMs: Long,
      qualityOptions: List<PlayerQualityOption>,
      selectedQualityIndex: Int = -1,
      preferredQualityLabel: String = "720p",
      autoPlayNextEpisode: Boolean = true,
      enableSubtitlesByDefault: Boolean = true,
      dataSaverEnabled: Boolean = false,
      episodeNumbers: IntArray = intArrayOf(),
      episodeTitles: ArrayList<String> = arrayListOf(),
    ): Intent =
      Intent(context, PlayerActivity::class.java).apply {
        putExtra(EXTRA_ANIME_ID, animeId)
        putExtra(EXTRA_ANIME_TITLE, animeTitle)
        putExtra(EXTRA_COVER_IMAGE_URL, coverImageUrl)
        putExtra(EXTRA_EPISODE_NUMBER, episodeNumber)
        putExtra(EXTRA_EPISODE_TITLE, episodeTitle)
        putExtra(EXTRA_AUDIO_TYPE, audioType.name)
        putExtra(EXTRA_SOURCE_NAME, sourceName)
        putExtra(EXTRA_INITIAL_POSITION_MS, initialPositionMs)
        putExtra(EXTRA_SELECTED_QUALITY_INDEX, selectedQualityIndex)
        putExtra(EXTRA_PREFERRED_QUALITY, preferredQualityLabel)
        putExtra(EXTRA_AUTO_PLAY_NEXT, autoPlayNextEpisode)
        putExtra(EXTRA_ENABLE_SUBTITLES, enableSubtitlesByDefault)
        putExtra(EXTRA_DATA_SAVER, dataSaverEnabled)
        putExtra(EXTRA_EPISODE_NUMBERS, episodeNumbers)
        putStringArrayListExtra(EXTRA_EPISODE_TITLES, episodeTitles)
        putStringArrayListExtra(EXTRA_QUALITY_URLS, ArrayList(qualityOptions.map { it.url }))
        putStringArrayListExtra(
          EXTRA_QUALITY_LABELS,
          ArrayList(qualityOptions.map { it.qualityLabel }),
        )
        putStringArrayListExtra(EXTRA_QUALITY_REFERERS, ArrayList(qualityOptions.map { it.referer }))
        putStringArrayListExtra(
          EXTRA_QUALITY_USER_AGENTS,
          ArrayList(qualityOptions.map { it.userAgent }),
        )
      }
  }
}
