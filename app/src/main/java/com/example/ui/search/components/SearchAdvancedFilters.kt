package com.example.ui.search.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.home.components.toPersianNumber
import com.example.ui.search.SearchFormatFilter
import com.example.ui.search.SearchStatusFilter
import com.example.ui.search.SearchUiState
import com.example.ui.theme.LocalMehrColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchAdvancedFiltersPanel(
  visible: Boolean,
  selectedFormat: SearchFormatFilter,
  selectedStatus: SearchStatusFilter,
  selectedYear: Int?,
  onSelectFormat: (SearchFormatFilter) -> Unit,
  onSelectStatus: (SearchStatusFilter) -> Unit,
  onSelectYear: (Int?) -> Unit,
  onResetFilters: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mehrColors = LocalMehrColors.current

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
    modifier = modifier.fillMaxWidth(),
  ) {
    Surface(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp)
          .testTag("search_advanced_filters_panel"),
      shape = RoundedCornerShape(20.dp),
      color = mehrColors.glassSurface,
      border = BorderStroke(1.dp, mehrColors.glassBorder.copy(alpha = 0.45f)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.search_advanced_filters),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (
            selectedFormat != SearchFormatFilter.ALL ||
              selectedStatus != SearchStatusFilter.ALL ||
              selectedYear != null
          ) {
            TextButton(
              onClick = onResetFilters,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("search_filters_reset"),
            ) {
              Text(
                text = stringResource(R.string.search_filter_reset),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        // Format Filter Row
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.search_filter_format),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SearchFormatFilter.entries.forEach { format ->
              FilterOptionPill(
                label = stringResource(format.labelRes),
                selected = format == selectedFormat,
                onClick = { onSelectFormat(format) },
                testTag = "filter_format_${format.name.lowercase()}",
              )
            }
          }
        }

        // Status Filter Row
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.search_filter_status),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SearchStatusFilter.entries.forEach { status ->
              FilterOptionPill(
                label = stringResource(status.labelRes),
                selected = status == selectedStatus,
                onClick = { onSelectStatus(status) },
                testTag = "filter_status_${status.name.lowercase()}",
              )
            }
          }
        }

        // Year Filter Row
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.search_filter_year),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterOptionPill(
              label = stringResource(R.string.filter_all),
              selected = selectedYear == null,
              onClick = { onSelectYear(null) },
              testTag = "filter_year_all",
            )
            SearchUiState.availableYears.forEach { year ->
              FilterOptionPill(
                label = toPersianNumber(year),
                selected = selectedYear == year,
                onClick = { onSelectYear(year) },
                testTag = "filter_year_$year",
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FilterOptionPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val shape = RoundedCornerShape(100.dp)
  Surface(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = shape,
    color =
      if (selected) MaterialTheme.colorScheme.primary
      else MaterialTheme.colorScheme.surfaceContainerLow,
    border =
      if (selected) null
      else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style =
          MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
          ),
        color =
          if (selected) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
