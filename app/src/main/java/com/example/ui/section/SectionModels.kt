package com.example.ui.section

import com.example.domain.model.Anime

/**
 * 1.0.26: state for one full section page ([SectionScreen]). One list,
 * paged 20 at a time ([SECTION_PAGE_SIZE]) — server pages where the
 * source pages, client slices where the source hands over the whole
 * list at once (see [SectionViewModel]). [isLocked] is the adults
 * password gate: the two adults kinds stay locked (and load nothing)
 * until [SectionViewModel.unlock] succeeds. [isUnreachable] is the
 * silent «فیلترشکن بزن» state, like the adults search — never a crash,
 * never fake titles.
 */
data class SectionUiState(
  val items: List<Anime> = emptyList(),
  val isLoading: Boolean = true,
  val isLoadingMore: Boolean = false,
  val hasNextPage: Boolean = false,
  val isUnreachable: Boolean = false,
  val isLocked: Boolean = false,
)

/** One section page — server page size and client slice size alike. */
const val SECTION_PAGE_SIZE = 20
