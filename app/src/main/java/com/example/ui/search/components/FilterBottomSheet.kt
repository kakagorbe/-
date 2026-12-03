package com.example.ui.search.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.home.components.toPersianNumber

/**
 * 1.0.35b: the shared filter popup (sample 3 as a popup, picked by
 * the user on 2026-12-03). It REPLACES the 1.0.23 sheet in both
 * search screens — one filter UI, not two. Both the
 * normal-search filter and the adults-search filter use this exact
 * shell, so the two screens feel like one design:
 *
 * - Anchored [DropdownMenu], the same pattern as the 1.0.19
 *   download menu: a small box anchored to the 🎛️ فیلتر button,
 *   flipping above the button when there is no room below, and
 *   dismissing on an outside tap or back press. 320dp wide (a bit
 *   wider than the download menu's 280dp — filter chips need the
 *   room); 28dp corners (much rounder than the menu default 4dp).
 *   The middle (the groups) is capped at 280dp and scrolls
 *   internally — about 10 chips in view, the rest by scrolling —
 *   so the popup never stretches to the bottom of the screen,
 *   however long the genre/country lists are. Header and footer
 *   stay fixed while the middle scrolls.
 * - Header: title + X (close = Cancel — the draft is discarded).
 * - Middle: the caller's groups (multi-select chips, single-select
 *   chips, an in-popup search field).
 * - Footer: Reset (clears the draft) + Apply (copies the draft to
 *   the applied filters and closes the popup).
 * - Dismiss (tap outside / back / X) discards unapplied changes —
 *   the applied filters never change until Apply.
 *
 * The 1.0.23 sheet shell is gone; the group/chip helpers below
 * ([FilterSheetGroup], [FilterChipFlow], [ActiveFilterChips]) are
 * unchanged and shared by both screens.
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
 * 1.0.35e: max height of the popup's scrollable middle, measured
 * from the live layout — popup width 320dp, 16dp side padding, so
 * the content is 288dp wide. A Material3 FilterChip is 32dp tall
 * and [FilterChipFlow] spaces rows 8dp apart (40dp row pitch);
 * the first (genre) group costs ~104dp for its title + in-popup
 * search field + spacer. 280dp therefore shows the title, the
 * search field and ~4 chip rows — about 10–12 chips — and the
 * rest scrolls. Total popup height stays ~400dp (header + capped
 * middle + footer), compact on any phone. [Modifier.heightIn] only
 * caps: shorter filter sets keep the popup small.
 */
private val FILTER_POPUP_CONTENT_MAX_HEIGHT = 280.dp

/** Corner radius of the popup surface — 28dp (Material3 extraLarge),
 * clearly rounder than the DropdownMenu default (4dp). */
private val FILTER_POPUP_CORNER_RADIUS = 28.dp

/**
 * The popup shell. [content] is the scrollable middle (groups built
 * with [FilterSheetGroup] + [FilterChipFlow]). The caller composes
 * this only while the popup is open; [DropdownMenu] handles the
 * anchoring (below the button, flipping above when there is no
 * room), outside-tap and back-press dismissal.
 *
 * 1.0.35e: the middle is capped at [FILTER_POPUP_CONTENT_MAX_HEIGHT]
 * and scrolls inside it — about 10 chips in view, the rest reached
 * by scrolling — so the popup stays compact no matter how long the
 * genre/country lists are. Header (title + X) and footer (Reset /
 * Apply) stay fixed outside the scroll area. Corners are 28dp,
 * much rounder than the menu default (4dp).
 */
@Composable
fun FilterPopup(
  title: String,
  onDismiss: () -> Unit,
  onReset: () -> Unit,
  onApply: () -> Unit,
  testTag: String = "filter_popup",
  content: @Composable ColumnScope.() -> Unit,
) {
  DropdownMenu(
    expanded = true,
    onDismissRequest = onDismiss,
    modifier = Modifier.width(320.dp).testTag(testTag),
    shape = RoundedCornerShape(FILTER_POPUP_CORNER_RADIUS),
  ) {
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
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(max = FILTER_POPUP_CONTENT_MAX_HEIGHT)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp),
    ) {
      content()
      Spacer(modifier = Modifier.height(8.dp))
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

/**
 * 1.0.35b: the labeled filter button (🎛️ فیلتر) — the same pill in
 * both search screens. The badge counts the active filters (0 = no
 * badge). The caller wraps it in a Box with the [FilterPopup] so
 * the popup anchors to this button, exactly like the 1.0.19
 * download menu anchors to its download button.
 */
@Composable
fun FilterButton(
  count: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  BadgedBox(
    badge = {
      if (count > 0) {
        Badge { Text(text = toPersianNumber(count)) }
      }
    },
    modifier = modifier,
  ) {
    Surface(
      shape = RoundedCornerShape(100.dp),
      color =
        if (count > 0) {
          MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
        } else {
          MaterialTheme.colorScheme.surfaceContainerLow
        },
      border =
        BorderStroke(
          width = 1.dp,
          color =
            if (count > 0) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
      Row(
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick, enabled = enabled)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = stringResource(R.string.search_filter_button),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color =
            if (count > 0) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurface
            },
        )
      }
    }
  }
}

/**
 * One group inside the popup: a title, an optional in-popup search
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
 * An icon button with a count badge (0 = no badge). 1.0.35b: unused
 * since the filter entry became the labeled [FilterButton] pill —
 * kept as a shared helper (the codebase keeps unused helpers, see
 * SearchAdvancedFiltersPanel). The caller's [icon] carries its own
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
