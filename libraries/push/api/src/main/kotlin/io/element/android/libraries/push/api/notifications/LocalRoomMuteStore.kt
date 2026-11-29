/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.api.notifications

import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import kotlinx.coroutines.flow.Flow

/**
 * Rooms whose notifications are muted on this device only. Unlike the room notification mode,
 * this is never synced to the homeserver, so other devices and bridged networks are not affected.
 */
interface LocalRoomMuteStore {
    fun mutedRoomIds(sessionId: SessionId): Flow<Set<RoomId>>

    suspend fun setMuted(sessionId: SessionId, roomId: RoomId, muted: Boolean)
}
