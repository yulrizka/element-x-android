/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.test.notifications

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.push.api.notifications.LocalRoomMuteStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeLocalRoomMuteStore(
    initialMutedRooms: Map<SessionId, Set<RoomId>> = emptyMap(),
) : LocalRoomMuteStore {
    private val mutedRooms = MutableStateFlow(initialMutedRooms)

    override fun mutedRoomIds(sessionId: SessionId): Flow<Set<RoomId>> {
        return mutedRooms.map { it[sessionId].orEmpty() }
    }

    override suspend fun setMuted(sessionId: SessionId, roomId: RoomId, muted: Boolean) {
        val current = mutedRooms.value[sessionId].orEmpty()
        mutedRooms.value += sessionId to if (muted) current + roomId else current - roomId
    }
}
