package com.example.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.common.NetworkResult
import com.example.data.remote.streaming.ResolvedStreamsResult
import com.example.data.remote.streaming.StreamAudioType
import com.example.domain.model.Anime
import com.example.domain.model.DownloadItem
import com.example.domain.model.Episode
import com.example.domain.model.TitleMapping
import com.example.domain.repository.AnimeRepository
import com.example.domain.repository.DownloadRepository
import com.example.domain.repository.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DetailsViewModel(
  private val initialAnimeId: Int,
  private val animeRepository: AnimeRepository,
  private val libraryRepository: LibraryRepository,
  private val downloadRepository: DownloadRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow<DetailsUiState>(DetailsUiState.Loading)
  val uiState: StateFlow<DetailsUiState> = _uiState.asStateFlow()

  private val _streamResolutionState =
    MutableStateFlow<StreamResolutionState>(StreamResolutionState.Idle)
  val streamResolutionState: StateFlow<StreamResolutionState> =
    _streamResolutionState.asStateFlow()

  private val _downloadFeedback = MutableSharedFlow<DownloadFeedbackEvent>()
  val downloadFeedback: SharedFlow<DownloadFeedbackEvent> = _downloadFeedback.asSharedFlow()

  // M-P10: emits the authoritative result of a watchlist toggle (true = now in
  // the watchlist) so the UI toasts only what really happened.
  private val _watchlistToggled = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
  val watchlistToggled: SharedFlow<Boolean> = _watchlistToggled.asSharedFlow()

  private var activeAnimeId: Int = initialAnimeId
  private var cachedSeasonTabs: List<SeasonTabOption> = emptyList()
  private var detailsJob: Job? = null
  private var libraryObserverJob: Job? = null
  private var resolveStreamJob: Job? = null

  init {
    loadAnimeDetails(animeId = initialAnimeId, forceRefresh = false)
  }

  fun loadAnimeDetails(animeId: Int = activeAnimeId, forceRefresh: Boolean = false) {
    activeAnimeId = animeId
    detailsJob?.cancel()
    detailsJob =
      viewModelScope.launch {
        _uiState.value = DetailsUiState.Loading

        when (val result = animeRepository.getAnimeDetails(animeId, forceRefresh = forceRefresh)) {
          is NetworkResult.Error -> {
            _uiState.value = DetailsUiState.Error(result.failure.persianMessage)
          }
          is NetworkResult.Success -> {
            val anime = result.data
            // M-P1: season tabs are derived from this anime's relations, so they
            // must be rebuilt for every anime, not reused from a previous one.
            cachedSeasonTabs = buildSeasonTabs(anime)
            _uiState.value =
              DetailsUiState.Success(
                anime = anime,
                seasonTabs = cachedSeasonTabs,
                selectedSeasonAnimeId = anime.id,
              )
            observeLibraryForAnime(anime.id)
          }
        }
      }
  }

  private fun observeLibraryForAnime(animeId: Int) {
    libraryObserverJob?.cancel()
    libraryObserverJob =
      viewModelScope.launch {
        val downloadsFlow = downloadRepository?.observeAllDownloads() ?: flowOf(emptyList())
        combine(
            libraryRepository.observeIsInWatchlist(animeId),
            libraryRepository.observeAnimeProgress(animeId),
            downloadsFlow,
          ) { inWatchlist, progress, allDownloads ->
            val animeDownloads =
              allDownloads
                .filter { it.animeId == animeId }
                .groupBy { it.episodeNumber }
                // m-P1: no `!!` — an empty group simply contributes no entry.
                .mapNotNull { (episodeNumber, items) ->
                  items.maxByOrNull { it.updatedAtEpochMs }?.let { episodeNumber to it }
                }
                .toMap()
            Triple(inWatchlist, progress, animeDownloads)
          }
          .collect { (inWatchlist, progress, animeDownloads) ->
            _uiState.update { current ->
              if (current is DetailsUiState.Success && current.anime.id == animeId) {
                current.copy(
                  isInWatchlist = inWatchlist,
                  continueProgress = progress,
                  episodeDownloads = animeDownloads,
                )
              } else {
                current
              }
            }
          }
      }
  }

  fun toggleWatchlist() {
    val current = _uiState.value as? DetailsUiState.Success ?: return
    viewModelScope.launch {
      val nowInWatchlist = libraryRepository.toggleWatchlist(current.anime)
      _watchlistToggled.emit(nowInWatchlist)
    }
  }

  fun selectSeason(seasonAnimeId: Int) {
    if (seasonAnimeId == activeAnimeId) return
    loadAnimeDetails(animeId = seasonAnimeId, forceRefresh = false)
  }

  fun retry() {
    loadAnimeDetails(animeId = activeAnimeId, forceRefresh = true)
  }

  /**
   * 1-based position of the currently open anime among its season chain
   * (prequels + self + sequels). Sources with per-season catalogues filter
   * on it, so e.g. the Mugen Train Arc resolves to its own season instead of
   * season 1 of the series. Null when the tabs do not contain this anime.
   */
  private fun currentSeasonNumber(): Int? {
    val index = cachedSeasonTabs.indexOfFirst { it.animeId == activeAnimeId }
    return if (index >= 0) index + 1 else null
  }

  /**
   * Episode tap: default is Persian subtitle. Both audio types are probed
   * (subtitle first, then dub — the second probe reuses the source's
   * in-memory episode cache, so it costs almost nothing). If only one exists
   * it plays directly; if both exist the audio-choice dialog is shown; if
   * neither exists the failure state carries the honest "no link found"
   * message.
   */
  fun askAndPlay(episode: Episode) {
    val current = _uiState.value as? DetailsUiState.Success ?: return
    val anime = current.anime
    resolveStreamJob?.cancel()
    resolveStreamJob =
      viewModelScope.launch {
        _streamResolutionState.value =
          StreamResolutionState.Resolving(
            episodeNumber = episode.episodeNumber,
            audioType = StreamAudioType.PERSIAN_SUB,
          )
        val subResult =
          animeRepository.resolveEpisodeStreams(
            anime = anime,
            episodeNumber = episode.episodeNumber,
            audioType = StreamAudioType.PERSIAN_SUB,
            seasonNumber = currentSeasonNumber(),
          )
        val dubResult =
          animeRepository.resolveEpisodeStreams(
            anime = anime,
            episodeNumber = episode.episodeNumber,
            audioType = StreamAudioType.PERSIAN_DUB,
            seasonNumber = currentSeasonNumber(),
          )
        val subLinks = (subResult as? NetworkResult.Success)?.data
        val dubLinks = (dubResult as? NetworkResult.Success)?.data
        when {
          subLinks != null && dubLinks != null -> {
            _streamResolutionState.value = StreamResolutionState.Idle
            _uiState.update { state ->
              if (state is DetailsUiState.Success) {
                state.copy(
                  audioChoiceDialog =
                    AudioChoiceDialog(
                      episode = episode,
                      subResult = subLinks,
                      dubResult = dubLinks,
                    )
                )
              } else {
                state
              }
            }
          }
          subLinks != null -> {
            playResolved(
              episode = episode,
              audioType = StreamAudioType.PERSIAN_SUB,
              result = subLinks,
            )
          }
          dubLinks != null -> {
            playResolved(
              episode = episode,
              audioType = StreamAudioType.PERSIAN_DUB,
              result = dubLinks,
            )
          }
          else -> {
            val message =
              (subResult as? NetworkResult.Error)?.failure?.persianMessage
                ?: (dubResult as? NetworkResult.Error)?.failure?.persianMessage
                ?: "برای این قسمت لینک پخشی پیدا نشد."
            _streamResolutionState.value =
              StreamResolutionState.Failed(
                message = message,
                anime = anime,
                episode = episode,
                audioType = StreamAudioType.PERSIAN_SUB,
              )
          }
        }
      }
  }

  fun dismissAudioChoice() {
    _uiState.update { current ->
      if (current is DetailsUiState.Success) current.copy(audioChoiceDialog = null)
      else current
    }
  }

  /** Plays the already-resolved links the user picked in the audio dialog. */
  fun playAudioChoice(audioType: StreamAudioType) {
    val current = _uiState.value as? DetailsUiState.Success ?: return
    val dialog = current.audioChoiceDialog ?: return
    dismissAudioChoice()
    val result =
      if (audioType == StreamAudioType.PERSIAN_DUB) dialog.dubResult else dialog.subResult
    playResolved(episode = dialog.episode, audioType = audioType, result = result)
  }

  /** Emits an already-resolved result straight to the player (no re-resolve). */
  fun playResolved(
    episode: Episode,
    audioType: StreamAudioType,
    result: ResolvedStreamsResult,
  ) {
    val current = _uiState.value as? DetailsUiState.Success ?: return
    _streamResolutionState.value =
      StreamResolutionState.Resolved(
        anime = current.anime,
        episode = episode,
        audioType = audioType,
        result = result,
      )
  }

  fun resolveAndPlay(episode: Episode, audioType: StreamAudioType) {
    val current = _uiState.value as? DetailsUiState.Success ?: return
    val anime = current.anime
    resolveStreamJob?.cancel()
    resolveStreamJob =
      viewModelScope.launch {
        _streamResolutionState.value =
          StreamResolutionState.Resolving(
            episodeNumber = episode.episodeNumber,
            audioType = audioType,
          )
        when (
          val res =
            animeRepository.resolveEpisodeStreams(
              anime = anime,
              episodeNumber = episode.episodeNumber,
              audioType = audioType,
              seasonNumber = currentSeasonNumber(),
            )
        ) {
          is NetworkResult.Success -> {
            _streamResolutionState.value =
              StreamResolutionState.Resolved(
                anime = anime,
                episode = episode,
                audioType = audioType,
                result = res.data,
              )
          }
          is NetworkResult.Error -> {
            _streamResolutionState.value =
              StreamResolutionState.Failed(
                message = res.failure.persianMessage,
                anime = anime,
                episode = episode,
                audioType = audioType,
              )
          }
        }
      }
  }

  fun saveCustomTitleMapping(
    anime: Anime,
    persianTitle: String,
    sourceQuery: String,
    retryEpisode: Episode?,
    retryAudioType: StreamAudioType?,
  ) {
    val cleanQuery = sourceQuery.trim()
    val cleanPersian = persianTitle.trim().ifBlank { anime.displayTitle }
    if (cleanQuery.isBlank() && cleanPersian.isBlank()) return

    viewModelScope.launch {
      libraryRepository.saveTitleMapping(
        TitleMapping(
          animeId = anime.id,
          persianTitle = cleanPersian,
          englishTitle = anime.englishTitle,
          romajiTitle = anime.romajiTitle,
          preferredSourceQuery = cleanQuery.ifBlank { null },
        )
      )
      if (retryEpisode != null && retryAudioType != null) {
        resolveAndPlay(episode = retryEpisode, audioType = retryAudioType)
      }
    }
  }

  /**
   * Download: subtitle first (the default), dub only when no subtitle link
   * exists. Uses the source's preferred download URL when one is provided.
   */
  fun resolveAndDownload(
    episode: Episode,
    preferredQualityLabel: String = "720p",
  ) {
    val current = _uiState.value as? DetailsUiState.Success ?: return
    val anime = current.anime
    val repo = downloadRepository ?: return
    resolveStreamJob?.cancel()
    resolveStreamJob =
      viewModelScope.launch {
        _streamResolutionState.value =
          StreamResolutionState.Resolving(
            episodeNumber = episode.episodeNumber,
            audioType = StreamAudioType.PERSIAN_SUB,
          )
        val subResult =
          animeRepository.resolveEpisodeStreams(
            anime = anime,
            episodeNumber = episode.episodeNumber,
            audioType = StreamAudioType.PERSIAN_SUB,
            seasonNumber = currentSeasonNumber(),
          )
        val chosen =
          pickDownloadable(subResult, preferredQualityLabel)
            ?: animeRepository
              .resolveEpisodeStreams(
                anime = anime,
                episodeNumber = episode.episodeNumber,
                audioType = StreamAudioType.PERSIAN_DUB,
                seasonNumber = currentSeasonNumber(),
              )
              .let { pickDownloadable(it, preferredQualityLabel) }

        if (chosen != null) {
          repo.enqueueDownload(anime = anime, episode = episode, streamLink = chosen)
          _streamResolutionState.value = StreamResolutionState.Idle
          _downloadFeedback.emit(DownloadFeedbackEvent.Started(episode.episodeNumber))
        } else {
          _streamResolutionState.value = StreamResolutionState.Idle
          _downloadFeedback.emit(DownloadFeedbackEvent.NoDirectLink)
        }
      }
  }

  /**
   * Picks the best direct link from a resolve result, swapping in the
   * source's preferred download URL when one is provided.
   */
  private fun pickDownloadable(
    result: NetworkResult<ResolvedStreamsResult>,
    preferredQualityLabel: String,
  ): com.example.data.remote.streaming.StreamLink? {
    val data = (result as? NetworkResult.Success)?.data ?: return null
    val directLinks = data.links.filter { it.isDirectHlsOrVideo }
    val chosen =
      directLinks.firstOrNull {
        it.qualityLabel.contains(preferredQualityLabel, ignoreCase = true)
      } ?: directLinks.firstOrNull()
    return chosen?.let { link ->
      link.downloadUrl?.takeIf { it.isNotBlank() }?.let { link.copy(url = it) } ?: link
    }
  }

  fun clearResolutionState() {
    resolveStreamJob?.cancel()
    _streamResolutionState.value = StreamResolutionState.Idle
  }

  /**
   * C8: a resolved episode with zero links must surface as a failure (so the
   * StreamFailedDialog shows) instead of silently clearing the state.
   */
  fun failResolution(resolved: StreamResolutionState.Resolved, message: String) {
    _streamResolutionState.value =
      StreamResolutionState.Failed(
        message = message,
        anime = resolved.anime,
        episode = resolved.episode,
        audioType = resolved.audioType,
      )
  }

  private fun buildSeasonTabs(anime: Anime): List<SeasonTabOption> {
    val prequels =
      anime.relations.filter { it.relationType.equals("PREQUEL", ignoreCase = true) }
    val sequels =
      anime.relations.filter { it.relationType.equals("SEQUEL", ignoreCase = true) }

    val orderedIds = buildList {
      prequels.forEach { add(it.id to it.title) }
      add(anime.id to anime.displayTitle)
      sequels.forEach { add(it.id to it.title) }
    }.distinctBy { it.first }

    return orderedIds.mapIndexed { index, (id, title) ->
      SeasonTabOption(animeId = id, seasonIndex = index, subtitle = title)
    }
  }

  class Factory(
    private val animeId: Int,
    private val animeRepository: AnimeRepository,
    private val libraryRepository: LibraryRepository,
    private val downloadRepository: DownloadRepository? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(DetailsViewModel::class.java)) {
        return DetailsViewModel(animeId, animeRepository, libraryRepository, downloadRepository)
          as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
