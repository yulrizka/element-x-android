/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.home.impl.spacefilters

import io.element.android.libraries.matrix.api.core.RoomId

class InMemorySpaceFilterSelectionStore(
    var selectedSpaceId: RoomId? = null,
) : SpaceFilterSelectionStore {
    override suspend fun getSelectedSpaceId(): RoomId? = selectedSpaceId

    override suspend fun setSelectedSpaceId(spaceId: RoomId?) {
        selectedSpaceId = spaceId
    }
}
