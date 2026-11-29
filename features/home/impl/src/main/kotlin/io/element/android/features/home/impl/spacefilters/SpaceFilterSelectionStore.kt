/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import io.element.android.libraries.androidutils.hash.hash
import io.element.android.libraries.core.extensions.runCatchingExceptions
import io.element.android.libraries.di.SessionScope
import io.element.android.libraries.matrix.api.core.RoomId
import io.element.android.libraries.matrix.api.core.SessionId
import io.element.android.libraries.preferences.api.store.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import timber.log.Timber

/**
 * Persists the space filter selected in the room list, so it survives app restarts.
 */
interface SpaceFilterSelectionStore {
    /** The id of the selected space, or null if no space is selected. */
    suspend fun getSelectedSpaceId(): RoomId?

    suspend fun setSelectedSpaceId(spaceId: RoomId?)
}

@SingleIn(SessionScope::class)
@ContributesBinding(SessionScope::class)
class PreferencesSpaceFilterSelectionStore(
    preferenceDataStoreFactory: PreferenceDataStoreFactory,
    sessionId: SessionId,
) : SpaceFilterSelectionStore {
    private val store = preferenceDataStoreFactory.create("space_filter_${sessionId.value.hash().take(16)}")
    private val selectedSpaceIdKey = stringPreferencesKey("selected_space_id")

    override suspend fun getSelectedSpaceId(): RoomId? = runCatchingExceptions {
        store.data.first()[selectedSpaceIdKey]?.let(::RoomId)
    }.onFailure {
        Timber.e(it, "Failed to read the selected space filter")
    }.getOrNull()

    override suspend fun setSelectedSpaceId(spaceId: RoomId?) {
        runCatchingExceptions {
            store.edit { prefs ->
                if (spaceId == null) {
                    prefs.remove(selectedSpaceIdKey)
                } else {
                    prefs[selectedSpaceIdKey] = spaceId.value
                }
            }
        }.onFailure {
            Timber.e(it, "Failed to store the selected space filter")
        }
    }
}
