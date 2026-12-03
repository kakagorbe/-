package com.example.ui.search.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.home.components.toPersianNumber

/**
 * 1.0.23: the shared filter bottom sheet (sample A — bottom sheet,
 * picked by the user on 2026-12-03). Both the normal-search filter
 * and the adults-search genre filter use this exact shell, so the
 * two screens feel like one design:
 *
 * - Modal bottom sheet, full-width, drag handle on top.
 * - Header: title + X (close = Cancel — the draft is discarded).
 * - Scrollable middle: the caller's groups (multi-select chips,
 *   single-select chips, an in-sheet search field).
 * - Footer pinned at the bottom: Reset (clears the draft) + Apply
 *   (copies the draft to the applied filters and closes the sheet).
 * - Dismiss (tap outside / back / X) discards unapplied changes —
 *   the applied filters never change until Apply.
 */

/** One chip inside a [FilterChipFlow]: label, optional count, state, toggle. */
data class FilterSheetItem(
  val key: String,
  val label: String,
  val count: Int? = null,
  val selected: Boolean,
  val onToggle: () -> Unit,
)

/**
 * The bottom-sheet shell. [content] is the scrollable middle
 * (groups built with [FilterSheetGroup] + [FilterChipFlow]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
  title: String,
  onDismiss: () -> Unit,
  onReset: () -> Unit,
  onApply: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    dragHandle = { BottomSheetDefaults.DragHandle() },
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = stringResource(R.string.action_cancel),
          )
        }
      }
      Box(
        modifier =
          Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          content()
          Spacer(modifier = Modifier.height(8.dp))
        }
      }
      HorizontalDivider()
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = onReset,
          modifier = Modifier.weight(1f),
        ) {
          Text(text = stringResource(R.string.search_filter_reset))
        }
        Button(
          onClick = onApply,
          modifier = Modifier.weight(1f),
        ) {
          Text(text = stringResource(R.string.filter_apply))
        }
      }
    }
  }
}

/**
 * One group inside the sheet: a title, an optional in-sheet search
 * field (for long lists — the adults genre list), then the caller's
 * chips. [searchQuery] == null hides the search field.
 */
@Composable
fun FilterSheetGroup(
  title: String,
  searchQuery: String? = null,
  onSearchQueryChange: (String) -> Unit = {},
  searchHint: String = "",
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
    )
    if (searchQuery != null) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(text = searchHint) },
        leadingIcon = {
          Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
          )
        },
        singleLine = true,
      )
      Spacer(modifier = Modifier.height(8.dp))
    }
    content()
  }
}

/** A wrapping row of multi-select (or single-select) filter chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterChipFlow(items: List<FilterSheetItem>) {
  FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items.forEach { item ->
      FilterChip(
        selected = item.selected,
        onClick = item.onToggle,
        label = {
          Text(
            text =
              if (item.count != null) {
                "${item.label} (${toPersianNumber(item.count)})"
              } else {
                item.label
              },
          )
        },
      )
    }
  }
}

/** One removable active-filter chip (shown under the search bar). */
data class ActiveFilterChip(
  val key: String,
  val label: String,
  val onRemove: () -> Unit,
)

/** The row of removable chips for the currently applied filters. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveFilterChips(
  chips: List<ActiveFilterChip>,
  modifier: Modifier = Modifier,
) {
  if (chips.isEmpty()) return
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    chips.forEach { chip ->
      InputChip(
        selected = false,
        onClick = chip.onRemove,
        label = { Text(text = chip.label) },
        trailingIcon = {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = stringResource(R.string.action_cancel),
            modifier = Modifier.size(16.dp),
          )
        },
      )
    }
  }
}

/**
 * An icon button with a count badge (0 = no badge). Used for the
 * filter icon in both search screens: the badge shows how many
 * filters are active. The caller's [icon] carries its own
 * contentDescription, e.g. `Icon(Icons.Default.Tune, ...)` — the
 * icon is the button's content, not a parameter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BadgeIconButton(
  count: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  icon: @Composable () -> Unit,
) {
  BadgedBox(
    badge = {
      if (count > 0) {
        Badge { Text(text = toPersianNumber(count)) }
      }
    },
    modifier = modifier,
  ) {
    IconButton(onClick = onClick, enabled = enabled) {
      Box(contentAlignment = Alignment.Center) { icon() }
    }
  }
}
