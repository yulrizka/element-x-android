/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import com.google.common.truth.Truth.assertThat
import io.element.android.features.home.impl.FakeDateTimeObserver
import io.element.android.features.home.impl.datasource.aRoomListRoomSummaryFactory
import io.element.android.libraries.architecture.Presenter
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.roomlist.RoomListFilter
import io.element.android.libraries.matrix.test.notificationsettings.FakeNotificationSettingsService
import io.element.android.libraries.matrix.test.roomlist.FakeDynamicRoomList
import io.element.android.libraries.matrix.test.roomlist.FakeRoomListService
import io.element.android.services.analytics.test.FakeAnalyticsService
import io.element.android.tests.testutils.awaitLastSequentialItem
import io.element.android.tests.testutils.test
import io.element.android.tests.testutils.testCoroutineDispatchers
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SpacePageRoomListsTest {
    private val work = aSpaceServiceFilter(
        displayName = "Work",
        roomId = RoomId("!work:example.com"),
        descendants = listOf(RoomId("!room:example.com")),
    )

    @Test
    fun `present - no page when there is no space`() = runTest {
        val createdRoomLists = mutableListOf<FakeDynamicRoomList>()
        val spacePageRoomLists = createSpacePageRoomLists(createdRoomLists)
        Presenter { spacePageRoomLists.present(SpaceFiltersState.Disabled, emptyList()) }.test {
            assertThat(awaitLastSequentialItem()).isEmpty()
        }
    }

    @Test
    fun `present - one filtered room list per page, including the chip filters`() = runTest {
        val createdRoomLists = mutableListOf<FakeDynamicRoomList>()
        val spacePageRoomLists = createSpacePageRoomLists(createdRoomLists)
        val spaceFiltersState = SpaceFiltersState.Unselected(eventSink = {}, topLevelFilters = persistentListOf(work))
        Presenter { spacePageRoomLists.present(spaceFiltersState, listOf(RoomListFilter.Unread)) }.test {
            val pages = awaitLastSequentialItem()
            assertThat(pages.map { it.spaceId }).containsExactly(null, work.spaceRoom.roomId).inOrder()
            assertThat(createdRoomLists.map { it.currentFilter.value }).containsExactly(
                RoomListFilter.All(listOf(RoomListFilter.Unread)),
                RoomListFilter.All(listOf(RoomListFilter.Unread, RoomListFilter.Identifiers(work.descendants))),
            ).inOrder()
        }
    }

    private fun TestScope.createSpacePageRoomLists(createdRoomLists: MutableList<FakeDynamicRoomList>): SpacePageRoomLists {
        return SpacePageRoomLists(
            roomListService = FakeRoomListService(
                createRoomListLambda = { pageSize ->
                    FakeDynamicRoomList(pageSize = pageSize).also { createdRoomLists += it }
                },
                allRooms = FakeDynamicRoomList(),
            ),
            roomListRoomSummaryFactory = aRoomListRoomSummaryFactory(),
            coroutineDispatchers = testCoroutineDispatchers(),
            notificationSettingsService = FakeNotificationSettingsService(),
            dateTimeObserver = FakeDateTimeObserver(),
            analyticsService = FakeAnalyticsService(),
        )
    }
}
