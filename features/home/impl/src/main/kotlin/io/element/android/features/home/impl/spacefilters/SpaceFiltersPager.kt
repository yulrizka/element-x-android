/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter

private const val ALL_ROOMS_PAGE = 0

/**
 * What a page of the [SpaceFiltersPager] should render.
 */
sealed interface SpaceFiltersPagerContent {
    /** The main room list, filtered by the current selection. */
    data object CurrentSelection : SpaceFiltersPagerContent

    /** The rooms of the page for the given top level space, or all the rooms if [spaceId] is null. */
    data class Page(val spaceId: RoomId?) : SpaceFiltersPagerContent
}

/**
 * Lets the user swipe horizontally between all the rooms (first page) and each top level space.
 * Swiping selects the matching space filter.
 */
@Composable
fun SpaceFiltersPager(
    state: SpaceFiltersState,
    modifier: Modifier = Modifier,
    content: @Composable (SpaceFiltersPagerContent) -> Unit,
) {
    val topLevelFilters = state.topLevelFilters()
    if (topLevelFilters.isEmpty()) {
        Box(modifier = modifier.fillMaxSize()) { content(SpaceFiltersPagerContent.CurrentSelection) }
        return
    }

    // null when the state does not map to a page, for instance when a sub-space is selected
    val targetPage = when (state) {
        SpaceFiltersState.Disabled,
        is SpaceFiltersState.Unselected -> ALL_ROOMS_PAGE
        is SpaceFiltersState.Selecting -> null
        is SpaceFiltersState.Selected -> topLevelFilters
            .indexOfFirst { it.spaceRoom.roomId == state.selectedFilter.spaceRoom.roomId }
            .takeIf { it >= 0 }
            ?.let { it + 1 }
    }

    val pagerState = rememberPagerState(initialPage = targetPage ?: ALL_ROOMS_PAGE) { topLevelFilters.size + 1 }

    LaunchedEffect(targetPage) {
        if (targetPage != null && targetPage != pagerState.settledPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    val currentState by rememberUpdatedState(state)
    val currentTopLevelFilters by rememberUpdatedState(topLevelFilters)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .collect { page ->
                val filter = if (page == ALL_ROOMS_PAGE) null else currentTopLevelFilters.getOrNull(page - 1)
                currentState.onPageSettled(filter)
            }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxSize(),
        userScrollEnabled = targetPage != null,
        key = { page -> if (page == ALL_ROOMS_PAGE) "all" else topLevelFilters.getOrNull(page - 1)?.spaceRoom?.roomId?.value ?: page },
    ) { page ->
        Box(modifier = Modifier.fillMaxSize()) {
            // A selected sub-space has no page of its own, so the main room list is rendered on the current page instead
            val isSubSpaceSelected = state is SpaceFiltersState.Selected && targetPage == null
            when {
                isSubSpaceSelected -> if (page == pagerState.settledPage) content(SpaceFiltersPagerContent.CurrentSelection)
                page == ALL_ROOMS_PAGE -> content(SpaceFiltersPagerContent.Page(spaceId = null))
                else -> topLevelFilters.getOrNull(page - 1)?.let { content(SpaceFiltersPagerContent.Page(it.spaceRoom.roomId)) }
            }
        }
    }
}

private fun SpaceFiltersState.onPageSettled(filter: SpaceServiceFilter?) {
    when (this) {
        is SpaceFiltersState.Unselected -> {
            if (filter != null) eventSink(SpaceFiltersEvent.Unselected.SelectFilter(filter))
        }
        is SpaceFiltersState.Selected -> {
            when {
                filter == null -> eventSink(SpaceFiltersEvent.Selected.ClearSelection)
                filter.spaceRoom.roomId != selectedFilter.spaceRoom.roomId -> eventSink(SpaceFiltersEvent.Selected.SelectFilter(filter))
            }
        }
        SpaceFiltersState.Disabled,
        is SpaceFiltersState.Selecting -> Unit
    }
}
