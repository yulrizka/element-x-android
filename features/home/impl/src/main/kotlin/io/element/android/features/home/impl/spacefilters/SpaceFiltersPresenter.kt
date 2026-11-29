/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import dev.zacsweers.metro.Inject
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.matrix.api.MatrixClient
import io.element.android.libraries.matrix.api.spaces.SpaceServiceFilter
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

private val RESTORE_SELECTION_TIMEOUT = 10.seconds

@Inject
class SpaceFiltersPresenter(
    private val matrixClient: MatrixClient,
    private val selectionStore: SpaceFilterSelectionStore,
) : Presenter<SpaceFiltersState> {
    @Composable
    override fun present(): SpaceFiltersState {
        val coroutineScope = rememberCoroutineScope()
        val availableFilters by remember {
            matrixClient.spaceService.spaceFiltersFlow.map { it.toImmutableList() }
        }.collectAsState(initial = persistentListOf())

        if (availableFilters.isEmpty()) {
            return SpaceFiltersState.Disabled
        }

        var selectionMode by remember { mutableStateOf<SelectionMode>(SelectionMode.Unselected) }
        val topLevelFilters = remember(availableFilters) {
            availableFilters.filter { it.level == 0 }.toImmutableList()
        }

        // Restore the persisted selection, unless the user has already changed it.
        var isRestorePending by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) {
            val savedSpaceId = selectionStore.getSelectedSpaceId()
            val savedFilter = savedSpaceId?.let {
                withTimeoutOrNull(RESTORE_SELECTION_TIMEOUT) {
                    snapshotFlow { availableFilters }
                        .mapNotNull { filters -> filters.firstOrNull { it.spaceRoom.roomId == savedSpaceId } }
                        .first()
                }
            }
            if (isRestorePending && savedFilter != null && selectionMode == SelectionMode.Unselected) {
                selectionMode = SelectionMode.Selected(savedFilter)
            }
            isRestorePending = false
        }

        fun select(filter: SpaceServiceFilter?) {
            isRestorePending = false
            selectionMode = if (filter == null) SelectionMode.Unselected else SelectionMode.Selected(filter)
            coroutineScope.launch {
                selectionStore.setSelectedSpaceId(filter?.spaceRoom?.roomId)
            }
        }

        fun handleUnselectedEvent(event: SpaceFiltersEvent.Unselected) {
            when (event) {
                SpaceFiltersEvent.Unselected.ShowFilters -> {
                    selectionMode = SelectionMode.Selecting
                }
                is SpaceFiltersEvent.Unselected.SelectFilter -> select(event.spaceFilter)
            }
        }

        fun handleSelectingEvent(event: SpaceFiltersEvent.Selecting) {
            when (event) {
                SpaceFiltersEvent.Selecting.Cancel -> {
                    selectionMode = SelectionMode.Unselected
                }
                is SpaceFiltersEvent.Selecting.SelectFilter -> select(event.spaceFilter)
            }
        }

        fun handleSelectedEvent(event: SpaceFiltersEvent.Selected) {
            when (event) {
                SpaceFiltersEvent.Selected.ClearSelection -> select(null)
                is SpaceFiltersEvent.Selected.SelectFilter -> select(event.spaceFilter)
            }
        }

        return when (val mode = selectionMode) {
            SelectionMode.Unselected -> SpaceFiltersState.Unselected(
                eventSink = ::handleUnselectedEvent,
                topLevelFilters = topLevelFilters,
            )
            SelectionMode.Selecting -> {
                val searchQuery = rememberTextFieldState()
                SpaceFiltersState.Selecting(
                    availableFilters = availableFilters,
                    searchQuery = searchQuery,
                    eventSink = ::handleSelectingEvent,
                )
            }
            is SelectionMode.Selected -> {
                // Keyed on the space id, so switching from a space to another one (e.g. by swiping) updates the selection
                var selectedFilter by remember(mode.filter.spaceRoom.roomId) { mutableStateOf(mode.filter) }
                // Makes sure the selectedFilter stays in sync with the available filters
                LaunchedEffect(availableFilters, mode.filter.spaceRoom.roomId) {
                    val upToDateFilter = availableFilters
                        .firstOrNull { it.spaceRoom.roomId == mode.filter.spaceRoom.roomId }
                    if (upToDateFilter == null) {
                        selectionMode = SelectionMode.Unselected
                    } else {
                        selectedFilter = upToDateFilter
                    }
                }
                SpaceFiltersState.Selected(
                    selectedFilter = selectedFilter,
                    eventSink = ::handleSelectedEvent,
                    topLevelFilters = topLevelFilters,
                )
            }
        }
    }
}

private sealed interface SelectionMode {
    data object Unselected : SelectionMode
    data object Selecting : SelectionMode
    data class Selected(val filter: SpaceServiceFilter) : SelectionMode
}
