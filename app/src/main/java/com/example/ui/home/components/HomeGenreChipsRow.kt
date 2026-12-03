package com.example.ui.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.home.AnimeGenreOption
import com.example.ui.theme.CutCornerShape
import com.example.ui.theme.isMangaTheme
import com.example.ui.theme.isNeonTheme
import com.example.ui.theme.mangaHardShadow

@Composable
fun HomeGenreChipsRow(
  genres: List<AnimeGenreOption>,
  selectedGenre: AnimeGenreOption,
  onSelectGenre: (AnimeGenreOption) -> Unit,
  modifier: Modifier = Modifier,
) {
  HomeGenreChipsRowContent(
    genres = genres,
    isSelected = { genre -> genre == selectedGenre },
    onGenreClick = onSelectGenre,
    modifier = modifier,
  )
}

/**
 * 1.0.2 — multi-select variant for Browse: several genres can be selected
 * at once; tapping a selected genre again deselects it, and tapping the
 * "All" chip (genreName == null) clears the whole selection. An empty
 * set means "all genres". The single-select overload above is unchanged
 * and still used by the home genre row.
 */
@Composable
fun HomeGenreChipsRow(
  genres: List<AnimeGenreOption>,
  selectedGenres: Set<AnimeGenreOption>,
  onToggleGenre: (AnimeGenreOption) -> Unit,
  modifier: Modifier = Modifier,
) {
  HomeGenreChipsRowContent(
    genres = genres,
    isSelected = { genre -> genre in selectedGenres },
    onGenreClick = onToggleGenre,
    modifier = modifier,
  )
}

@Composable
private fun HomeGenreChipsRowContent(
  genres: List<AnimeGenreOption>,
  isSelected: (AnimeGenreOption) -> Boolean,
  onGenreClick: (AnimeGenreOption) -> Unit,
  modifier: Modifier = Modifier,
) {
  val pulseAlpha = rememberNeonPulseAlpha(minAlpha = 0.50f, maxAlpha = 0.95f)
  val isManga = isMangaTheme()
  val rowState = rememberLazyListState()
  val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = rowState)

  LazyRow(
    state = rowState,
    flingBehavior = snapFlingBehavior,
    modifier = modifier.fillMaxWidth().testTag("home_genre_chips_row"),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    items(items = genres, key = { it.genreName ?: "all" }) { genre ->
      val selected = isSelected(genre)
      // 1.0.20: the ACTIVE segment takes the Neon 10px chamfer; in
      // Manga it takes the 2px 2px 0 #e62e2e hard shadow (placed
      // BEFORE .clip() below, or the offset part is clipped away).
      val chipShape =
        if (selected && isNeonTheme()) CutCornerShape(10.dp)
        else RoundedCornerShape(100.dp)

      val containerColor by
        animateColorAsState(
          targetValue =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceContainerLow,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "genre_chip_bg",
        )

      val textColor by
        animateColorAsState(
          targetValue =
            if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "genre_chip_text",
        )

      Surface(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .heightIn(min = 40.dp)
            .then(
              if (selected && isManga) {
                Modifier.mangaHardShadow(chipShape, offset = 2.dp)
              } else {
                Modifier
              }
            )
            .clip(chipShape)
            .then(
              if (selected) {
                Modifier.neonEdgeGlow(
                  shape = chipShape,
                  enabled = true,
                  accentColor = MaterialTheme.colorScheme.primary,
                  pulseAlpha = pulseAlpha,
                  borderWidth = 1.dp,
                )
              } else {
                Modifier
              }
            )
            .clickable { onGenreClick(genre) }
            .testTag("genre_chip_${genre.genreName ?: "all"}"),
        shape = chipShape,
        color = containerColor,
        border =
          if (selected) null
          else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Box(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            // Server-fetched genres carry the Persian name itself
            // (customLabel); the static list uses its string resource.
            text = genre.customLabel ?: genre.labelRes?.let { stringResource(it) }.orEmpty(),
            style =
              MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
              ),
            color = textColor,
            maxLines = 1,
          )
        }
      }
    }
  }
}
