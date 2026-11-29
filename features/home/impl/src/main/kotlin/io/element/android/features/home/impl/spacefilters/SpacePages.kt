/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import dev.zacsweers.metro.Inject
import io.element.android.features.home.impl.datasource.RoomListDataSource
import io.element.android.features.home.impl.datasource.RoomListRoomSummaryFactory
import io.element.android.features.home.impl.model.RoomListRoomSummary
import io.element.android.features.home.impl.roomlist.RoomListContentState
import io.element.android.features.home.impl.roomlist.RoomListEvent
import io.element.android.libraries.androidutils.system.DateTimeObserver
import io.element.android.libraries.core.coroutine.CoroutineDispatchers
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.notificationsettings.NotificationSettingsService
import io.element.android.libraries.matrix.api.roomlist.RoomListFilter
import io.element.android.libraries.matrix.api.roomlist.RoomListService
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter
import io.element.android.services.analytics.api.AnalyticsService
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

/**
 * The rooms of a page of the [SpaceFiltersPager].
 *
 * @property spaceId the top level space of the page, or null for the page with all the rooms.
 * @property summaries the rooms of the page, or null while they are loading.
 */
@Immutable
data class SpacePage(
    val spaceId: RoomId?,
    val summaries: ImmutableList<RoomListRoomSummary>?,
    val onVisibleRangeChange: (IntRange) -> Unit,
)

/**
 * Keeps one room list per page of the [SpaceFiltersPager] (all rooms, then each top level space), so that
 * each page can be displayed straight away while swiping, without waiting for the main room list to be filtered again.
 */
@Inject
class SpacePageRoomLists(
    private val roomListService: RoomListService,
    private val roomListRoomSummaryFactory: RoomListRoomSummaryFactory,
    private val coroutineDispatchers: CoroutineDispatchers,
    private val notificationSettingsService: NotificationSettingsService,
    private val dateTimeObserver: DateTimeObserver,
    private val analyticsService: AnalyticsService,
) {
    @Composable
    fun present(
        spaceFiltersState: SpaceFiltersState,
        chipFilters: List<RoomListFilter>,
    ): ImmutableList<SpacePage> {
        val topLevelFilters = spaceFiltersState.topLevelFilters()
        if (topLevelFilters.isEmpty()) return persistentListOf()
        return (listOf(null) + topLevelFilters)
            .map { filter ->
                key(filter?.spaceRoom?.roomId) {
                    presentPage(filter, chipFilters)
                }
            }
            .toImmutableList()
    }

    @Composable
    private fun presentPage(
        filter: SpaceServiceFilter?,
        chipFilters: List<RoomListFilter>,
    ): SpacePage {
        // The room list is destroyed when the scope is cancelled, i.e. when the page is removed
        val coroutineScope = rememberCoroutineScope()
        val dataSource = remember {
            RoomListDataSource(
                roomListService = roomListService,
                roomListRoomSummaryFactory = roomListRoomSummaryFactory,
                coroutineDispatchers = coroutineDispatchers,
                notificationSettingsService = notificationSettingsService,
                sessionCoroutineScope = coroutineScope,
                dateTimeObserver = dateTimeObserver,
                analyticsService = analyticsService,
            )
        }
        LaunchedEffect(Unit) {
            dataSource.launchIn(this)
        }
        LaunchedEffect(chipFilters, filter?.descendants) {
            dataSource.updateFilter(RoomListFilter.All(chipFilters + listOfNotNull(filter.into())))
        }
        val summaries by produceState<ImmutableList<RoomListRoomSummary>?>(initialValue = null) {
            dataSource.roomSummariesFlow.collect { value = it }
        }
        val onVisibleRangeChange = remember<(IntRange) -> Unit> {
            { range -> coroutineScope.launch { dataSource.updateVisibleRange(range) } }
        }
        return SpacePage(
            spaceId = filter?.spaceRoom?.roomId,
            summaries = summaries,
            onVisibleRangeChange = onVisibleRangeChange,
        )
    }
}

/**
 * Returns the content state to render for the given page, reusing the banners and settings of the main content state.
 */
fun RoomListContentState.forSpacePage(page: SpacePage?): RoomListContentState {
    if (page == null || this !is RoomListContentState.Rooms) return this
    val summaries = page.summaries ?: return RoomListContentState.Skeleton(count = 16)
    return copy(summaries = summaries)
}

/**
 * Routes the visible range of a page to its own room list, and the other events to [eventSink].
 */
fun SpacePage?.wrapEventSink(eventSink: (RoomListEvent) -> Unit): (RoomListEvent) -> Unit {
    if (this == null) return eventSink
    return { event ->
        if (event is RoomListEvent.UpdateVisibleRange) {
            onVisibleRangeChange(event.range)
        } else {
            eventSink(event)
        }
    }
}

/**
 * One [LazyListState] per page, so each page keeps its own scroll position.
 */
@Stable
class SpacePageLazyListStates {
    private val states = mutableMapOf<RoomId?, LazyListState>()

    fun get(spaceId: RoomId?): LazyListState = states.getOrPut(spaceId) { LazyListState() }

    /**
     * The state of the page matching the current selection, or null if the selection does not match a page.
     */
    fun current(spaceFiltersState: SpaceFiltersState, spacePages: List<SpacePage>): LazyListState? {
        if (spacePages.isEmpty()) return null
        val spaceId = when (spaceFiltersState) {
            is SpaceFiltersState.Selected -> spaceFiltersState.selectedFilter.spaceRoom.roomId
            else -> null
        }
        return if (spacePages.any { it.spaceId == spaceId }) get(spaceId) else null
    }
}
