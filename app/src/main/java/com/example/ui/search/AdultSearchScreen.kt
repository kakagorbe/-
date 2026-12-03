@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.example.ui.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import com.example.R
import com.example.domain.model.Anime
import com.example.ui.components.MehrLottieEmptyState
import com.example.ui.components.MehrLottieLoadingBadge
import com.example.ui.home.AdultsPasswordError
import com.example.ui.home.components.AdultsPasswordDialog
import com.example.ui.home.components.AnimePosterGridCard
import com.example.ui.home.components.ParallaxOffset
import com.example.ui.home.components.PosterGridShimmerSkeleton
import com.example.ui.search.components.ActiveFilterChip
import com.example.ui.search.components.ActiveFilterChips
import com.example.ui.search.components.BadgeIconButton
import com.example.ui.search.components.FilterBottomSheet
import com.example.ui.search.components.FilterChipFlow
import com.example.ui.search.components.FilterSheetGroup
import com.example.ui.search.components.FilterSheetItem
import com.example.ui.theme.LocalMehrColors

/**
 * 1.0.23: adults search — a separate, locked entry in the Search
 * screen. Tapping a result opens the normal adult details/player
 * path (HANIME ids already dispatch there). Adult titles NEVER leak
 * into main search, home, library, continue-watching or history:
 * this screen has its own ViewModel, its own state and its own
 * results list.
 *
 * Gate: the fixed-password dialog (the same [AdultsPasswordDialog]
 * as the home Adults section). If the section is already unlocked
 * in this session, the dialog is skipped. A wrong password keeps
 * the dialog open with the error; dismissing it goes back.
 * «رمز رو بلد نیستم» goes to the maker on Telegram, like the home
 * section. Unlock lasts the session only (closing the app re-locks).
 *
 * Search: name query (300 ms debounced) + genre bottom sheet
 * (sample A — the same sheet as the normal search filter). Genres
 * are the REAL tags from the live Hanime catalog with per-genre
 * counts, sorted by frequency; the sheet has a quick search field
 * to find a genre, Apply + Reset pinned at the bottom, a count
 * badge on the filter icon, and removable chips under the search
 * bar. Name + genres combine (AND). Blank query + no genres shows
 * the whole catalog by views, 20 titles at a time (end-reached
 * infinite scroll appends the next page). A failed catalog load shows
 * the silent «فیلترشکن بزن» state, like the home section.
 */
@Composable
fun AdultSearchScreen(
  viewModel: AdultSearchViewModel,
  onBackClick: () -> Unit,
  onOpenAnimeDetails: (Anime, String) -> Unit,
  onDontKnowPassword: () -> Unit,
  sharedTransitionScope: SharedTransitionScope? = null,
  animatedVisibilityScope: AnimatedVisibilityScope? = null,
  parallaxOffset: ParallaxOffset = ParallaxOffset(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
  var passwordError by remember { mutableStateOf<AdultsPasswordError?>(null) }

  if (!isUnlocked) {
    AdultsPasswordDialog(
      error = passwordError,
      onConfirm = { password ->
        if (viewModel.unlock(password)) {
          passwordError = null
        } else {
          passwordError = AdultsPasswordError.WRONG
        }
      },
      onDismiss = onBackClick,
      onDontKnowPassword = onDontKnowPassword,
    )
  }

  Column(
    modifier =
      Modifier
        .fillMaxSize()
        .statusBarsPadding(),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBackClick) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = stringResource(R.string.cd_back),
        )
      }
      Text(
        text = stringResource(R.string.adult_search_title),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = uiState.query,
        onValueChange = viewModel::onQueryChange,
        modifier = Modifier.weight(1f).testTag("adult_search_field"),
        placeholder = { Text(text = stringResource(R.string.adult_search_hint)) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
          )
        },
        trailingIcon = {
          if (uiState.query.isNotEmpty()) {
            IconButton(onClick = { viewModel.onQueryChange("") }) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.action_cancel),
              )
            }
          }
        },
        singleLine = true,
        enabled = isUnlocked,
      )
      BadgeIconButton(
        count = uiState.activeGenreCount,
        onClick = viewModel::openFilterSheet,
        modifier = Modifier.testTag("adult_search_filter_button"),
        enabled = isUnlocked,
      ) {
        Icon(
          imageVector = Icons.Default.Tune,
          contentDescription = stringResource(R.string.search_advanced_filters),
        )
      }
    }

    if (uiState.selectedGenres.isNotEmpty()) {
      ActiveFilterChips(
        chips =
          uiState.selectedGenres.sorted().map { tag ->
            ActiveFilterChip(
              key = tag,
              label = tag,
              onRemove = { viewModel.removeGenre(tag) },
            )
          },
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
      )
    }

    Box(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentAlignment = Alignment.TopCenter,
    ) {
      when {
        !isUnlocked -> {
          // The password dialog is on top; behind it a locked hint.
          Text(
            text = stringResource(R.string.adult_search_locked_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
          )
        }

        uiState.isCatalogLoading && uiState.results.isEmpty() -> {
          Column(modifier = Modifier.fillMaxWidth()) {
            MehrLottieLoadingBadge()
            PosterGridShimmerSkeleton(rows = 3)
          }
        }

        uiState.isUnreachable && uiState.results.isEmpty() -> {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(100.dp),
              color = LocalMehrColors.current.goldAccent.copy(alpha = 0.12f),
              border =
                BorderStroke(
                  width = 1.dp,
                  color = LocalMehrColors.current.goldAccent.copy(alpha = 0.5f),
                ),
            ) {
              Text(
                text = stringResource(R.string.adults_vpn_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              )
            }
            Button(onClick = viewModel::retry) {
              Text(text = stringResource(R.string.action_retry))
            }
          }
        }

        uiState.results.isEmpty() -> {
          MehrLottieEmptyState(
            title = stringResource(R.string.search_empty_title),
            subtitle = stringResource(R.string.search_empty_subtitle),
            ctaLabel =
              if (uiState.selectedGenres.isNotEmpty()) {
                stringResource(R.string.search_filter_reset)
              } else {
                null
              },
            onCtaClick =
              if (uiState.selectedGenres.isNotEmpty()) {
                viewModel::clearAllGenres
              } else {
                null
              },
          )
        }

        else -> {
          val listState = rememberLazyListState()

          // The scroll watcher is keyed only on listState: keying it on result
          // size / paging flags restarted it on every page load. Live state is
          // read from the ViewModel inside the collector instead of a stale
          // composition capture. Same pattern as SearchScreen — appending is
          // instant local slicing, so there is no loading spinner at the end.
          LaunchedEffect(listState) {
            snapshotFlow {
              val layoutInfo = listState.layoutInfo
              val totalItems = layoutInfo.totalItemsCount
              val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
              lastVisible to totalItems
            }
              .distinctUntilChanged()
              .collect { (lastVisible, totalItems) ->
                val state = viewModel.uiState.value
                if (
                  totalItems > 0 &&
                    lastVisible >= totalItems - 3 &&
                    state.hasMoreResults &&
                    !state.isLoading
                ) {
                  viewModel.loadMore()
                }
              }
          }

          // 1.0.32: scroll back to the top on a new search or a genre
          // change — same pattern as SearchScreen/BrowseScreen. The
          // query changes on every keystroke (300 ms debounce), so a
          // new search always lands on the first row.
          LaunchedEffect(uiState.query, uiState.selectedGenres) {
            listState.scrollToItem(0)
          }

          LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).testTag("adult_search_results_list"),
            contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            if (uiState.isLoading) {
              item(key = "adult_search_loading") { MehrLottieLoadingBadge() }
            }
            val rows = uiState.results.chunked(3)
            itemsIndexed(
              items = rows,
              key = { _, row -> "adult_search_grid_${row.first().id}_${row.sumOf { it.id }}" },
            ) { _, rowItems ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                rowItems.forEach { anime ->
                  val sharedKey = "adult_search_poster_${anime.id}"
                  AnimePosterGridCard(
                    anime = anime,
                    showEpisodeBadge = false,
                    sharedKey = sharedKey,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    parallaxOffset = parallaxOffset,
                    onClick = { onOpenAnimeDetails(anime, sharedKey) },
                    modifier = Modifier.weight(1f),
                  )
                }
                repeat(3 - rowItems.size) {
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }
          }
        }
      }
    }
  }

  if (uiState.isFilterSheetOpen) {
    val genreQuery = uiState.genreSearchQuery.trim()
    val visibleGenres =
      uiState.genreCounts.filter { genre ->
        genreQuery.isBlank() ||
          genre.tag.contains(genreQuery, ignoreCase = true)
      }
    FilterBottomSheet(
      title = stringResource(R.string.adult_search_filter_title),
      onDismiss = viewModel::closeFilterSheet,
      onReset = viewModel::resetFilterSheet,
      onApply = viewModel::applyFilterSheet,
    ) {
      FilterSheetGroup(
        title = stringResource(R.string.search_filter_genre),
        searchQuery = uiState.genreSearchQuery,
        onSearchQueryChange = viewModel::setGenreSearchQuery,
        searchHint = stringResource(R.string.adult_search_filter_search_hint),
      ) {
        if (visibleGenres.isEmpty()) {
          Text(
            text = stringResource(R.string.adult_search_no_genres),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        } else {
          FilterChipFlow(
            items =
              visibleGenres.map { genre ->
                FilterSheetItem(
                  key = genre.tag,
                  label = genre.tag,
                  count = genre.count,
                  selected = genre.tag in uiState.draftGenres,
                  onToggle = { viewModel.toggleDraftGenre(genre.tag) },
                )
              },
          )
        }
      }
    }
  }
}
