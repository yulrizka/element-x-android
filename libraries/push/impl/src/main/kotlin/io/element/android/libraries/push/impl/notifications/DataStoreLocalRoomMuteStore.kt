/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.impl.notifications

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import io.element.android.libraries.androidutils.hash.hash
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.preferences.api.store.PreferenceDataStoreFactory
import io.element.android.libraries.push.api.notifications.LocalRoomMuteStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import timber.log.Timber

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class DataStoreLocalRoomMuteStore(
    preferenceDataStoreFactory: PreferenceDataStoreFactory,
) : LocalRoomMuteStore {
    private val store = preferenceDataStoreFactory.create("elementx_local_room_mute")

    private fun mutedRoomsKey(sessionId: SessionId) = stringSetPreferencesKey("muted_rooms_${sessionId.value.hash().take(16)}")

    override fun mutedRoomIds(sessionId: SessionId): Flow<Set<RoomId>> {
        val key = mutedRoomsKey(sessionId)
        return store.data
            .map { prefs -> prefs[key].orEmpty().map(::RoomId).toSet() }
            .catch {
                Timber.e(it, "Failed to read the locally muted rooms")
                emit(emptySet())
            }
            .distinctUntilChanged()
    }

    override suspend fun setMuted(sessionId: SessionId, roomId: RoomId, muted: Boolean) {
        val key = mutedRoomsKey(sessionId)
        runCatchingExceptions {
            store.edit { prefs ->
                val current = prefs[key].orEmpty()
                prefs[key] = if (muted) current + roomId.value else current - roomId.value
            }
        }.onFailure {
            Timber.e(it, "Failed to update the locally muted rooms")
        }
    }
}
