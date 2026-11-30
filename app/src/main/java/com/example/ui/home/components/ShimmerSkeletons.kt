package com.example.ui.home.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMehrColors

/**
 * Applies a soft diagonal glass-sheen shimmer animation matching the card's clipped shape.
 */
fun Modifier.diagonalGlassShimmer(): Modifier = composed {
  val mehrColors = LocalMehrColors.current
  val transition = rememberInfiniteTransition(label = "glass_shimmer")
  val progress by
    transition.animateFloat(
      initialValue = -0.6f,
      targetValue = 1.6f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1350, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "shimmer_progress",
    )

  this.background(
    brush =
      Brush.linearGradient(
        colors =
          listOf(
            mehrColors.shimmerBase,
            mehrColors.shimmerHighlight.copy(alpha = 0.85f),
            Color.White.copy(alpha = 0.08f),
            mehrColors.shimmerHighlight.copy(alpha = 0.85f),
            mehrColors.shimmerBase,
          ),
        start = Offset(progress * 600f, progress * 350f),
        end = Offset((progress + 0.55f) * 600f, (progress + 0.55f) * 350f),
      )
  )
}

@Composable
fun HeroShimmerSkeleton(modifier: Modifier = Modifier) {
  val mehrColors = LocalMehrColors.current
  val cardShape = RoundedCornerShape(24.dp)

  Surface(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).height(238.dp),
    shape = cardShape,
    color = mehrColors.glassSurface,
    border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // 40% Right-side 2:3 Poster Skeleton
      Box(
        modifier =
          Modifier.weight(0.40f)
            .fillMaxHeight()
            .aspectRatio(2f / 3f, matchHeightConstraintsFirst = true)
            .clip(RoundedCornerShape(18.dp))
            .diagonalGlassShimmer()
      )

      // 60% Left-side Metadata Skeleton
      Column(
        modifier = Modifier.weight(0.60f).fillMaxHeight(),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Box(
            modifier =
              Modifier.width(96.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(100.dp))
                .diagonalGlassShimmer()
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(0.92f)
                .height(22.dp)
                .clip(RoundedCornerShape(8.dp))
                .diagonalGlassShimmer()
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(0.65f)
                .height(18.dp)
                .clip(RoundedCornerShape(8.dp))
                .diagonalGlassShimmer()
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
              modifier =
                Modifier.width(74.dp)
                  .height(22.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .diagonalGlassShimmer()
            )
            Box(
              modifier =
                Modifier.width(78.dp)
                  .height(22.dp)
                  .clip(RoundedCornerShape(8.dp))
                  .diagonalGlassShimmer()
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier =
              Modifier.weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(100.dp))
                .diagonalGlassShimmer()
          )
          Box(
            modifier =
              Modifier.width(48.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(100.dp))
                .diagonalGlassShimmer()
          )
        }
      }
    }
  }
}

@Composable
fun GenreChipsShimmerSkeleton(modifier: Modifier = Modifier) {
  val chipWidths = listOf(64.dp, 76.dp, 86.dp, 78.dp, 96.dp, 72.dp)
  LazyRow(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    userScrollEnabled = false,
  ) {
    items(chipWidths.size) { idx ->
      Box(
        modifier =
          Modifier.width(chipWidths[idx])
            .height(40.dp)
            .clip(RoundedCornerShape(100.dp))
            .diagonalGlassShimmer()
      )
    }
  }
}

@Composable
fun PosterGridShimmerSkeleton(
  rows: Int = 2,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Section Header Skeleton
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.width(4.dp)
              .height(20.dp)
              .clip(RoundedCornerShape(100.dp))
              .diagonalGlassShimmer()
        )
        Box(
          modifier =
            Modifier.width(120.dp)
              .height(20.dp)
              .clip(RoundedCornerShape(8.dp))
              .diagonalGlassShimmer()
        )
      }
      Box(
        modifier =
          Modifier.width(72.dp)
            .height(16.dp)
            .clip(RoundedCornerShape(8.dp))
            .diagonalGlassShimmer()
      )
    }

    repeat(rows) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        repeat(3) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(2f / 3f)
                  .clip(RoundedCornerShape(16.dp))
                  .diagonalGlassShimmer()
            )
            Box(
              modifier =
                Modifier.fillMaxWidth(0.9f)
                  .height(14.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .diagonalGlassShimmer()
            )
            Box(
              modifier =
                Modifier.fillMaxWidth(0.45f)
                  .height(12.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .diagonalGlassShimmer()
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
    }
  }
}

@Composable
fun PosterCarouselShimmerSkeleton(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.width(4.dp)
              .height(20.dp)
              .clip(RoundedCornerShape(100.dp))
              .diagonalGlassShimmer()
        )
        Box(
          modifier =
            Modifier.width(120.dp)
              .height(20.dp)
              .clip(RoundedCornerShape(8.dp))
              .diagonalGlassShimmer()
        )
      }
      Box(
        modifier =
          Modifier.width(72.dp)
            .height(16.dp)
            .clip(RoundedCornerShape(8.dp))
            .diagonalGlassShimmer()
      )
    }

    LazyRow(
      modifier = Modifier.fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      userScrollEnabled = false,
    ) {
      items(4) {
        Column(
          modifier = Modifier.width(124.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .diagonalGlassShimmer()
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(0.9f)
                .height(14.dp)
                .clip(RoundedCornerShape(6.dp))
                .diagonalGlassShimmer()
          )
          Box(
            modifier =
              Modifier.fillMaxWidth(0.45f)
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .diagonalGlassShimmer()
          )
        }
      }
    }
  }
}
