package com.example.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.remote.common.NetworkResult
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
            if (cachedSeasonTabs.isEmpty() || cachedSeasonTabs.none { it.animeId == anime.id }) {
              cachedSeasonTabs = buildSeasonTabs(anime)
            }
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
                .mapValues { (_, items) ->
                  items.maxByOrNull { it.updatedAtEpochMs }!!
                }
            Triple(inWatchlist, progress, animeDownloads)
          }
          .collect { (inWatchlist, progress, animeDownloads) ->
            _uiState.update { current ->
              if (current is DetailsUiState.Success && current.anime.id == animeId) {
                current.copy(
                  isInWatchlist = inWatchlist,
                  continueProgress = progress,
                  selectedAudioType = progress?.lastAudioType ?: current.selectedAudioType,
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
    viewModelScope.launch { libraryRepository.toggleWatchlist(current.anime) }
  }

  fun selectAudioType(audioType: StreamAudioType) {
    _uiState.update { current ->
      if (current is DetailsUiState.Success) current.copy(selectedAudioType = audioType)
      else current
    }
  }

  fun selectSeason(seasonAnimeId: Int) {
    if (seasonAnimeId == activeAnimeId) return
    loadAnimeDetails(animeId = seasonAnimeId, forceRefresh = false)
  }

  fun retry() {
    loadAnimeDetails(animeId = activeAnimeId, forceRefresh = true)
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

  fun resolveAndDownload(
    episode: Episode,
    audioType: StreamAudioType,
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
            audioType = audioType,
          )
        when (
          val res =
            animeRepository.resolveEpisodeStreams(
              anime = anime,
              episodeNumber = episode.episodeNumber,
              audioType = audioType,
            )
        ) {
          is NetworkResult.Success -> {
            val directLinks = res.data.links.filter { it.isDirectHlsOrVideo }
            val chosenLink =
              directLinks.firstOrNull {
                it.qualityLabel.contains(preferredQualityLabel, ignoreCase = true)
              } ?: directLinks.firstOrNull()

            if (chosenLink != null) {
              repo.enqueueDownload(anime = anime, episode = episode, streamLink = chosenLink)
              _streamResolutionState.value = StreamResolutionState.Idle
              _downloadFeedback.emit(DownloadFeedbackEvent.Started(episode.episodeNumber))
            } else {
              _streamResolutionState.value = StreamResolutionState.Idle
              _downloadFeedback.emit(DownloadFeedbackEvent.NoDirectLink)
            }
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

  fun clearResolutionState() {
    resolveStreamJob?.cancel()
    _streamResolutionState.value = StreamResolutionState.Idle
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
