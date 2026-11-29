/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.libraries.push.impl.push

import android.app.Notification
import io.element.android.libraries.matrix.test.A_ROOM_ID
import io.element.android.libraries.matrix.test.A_SESSION_ID
import io.element.android.libraries.push.impl.notifications.createDefaultNotificationDrawerManager
import io.element.android.libraries.push.impl.notifications.fake.FakeNotificationDisplayer
import io.element.android.libraries.push.impl.notifications.fixtures.aFallbackNotifiableEvent
import io.element.android.libraries.push.test.notifications.FakeLocalRoomMuteStore
import io.element.android.tests.testutils.lambda.lambdaRecorder
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class DefaultOnNotifiableEventReceivedTest {
    @Test
    fun `events of a room muted on this device are not displayed`() = runTest {
        val showNotificationResult = lambdaRecorder<String?, Int, Notification, Boolean> { _, _, _ -> true }
        val sut = DefaultOnNotifiableEventReceived(
            defaultNotificationDrawerManager = createDefaultNotificationDrawerManager(
                notificationDisplayer = FakeNotificationDisplayer(showNotificationResult = showNotificationResult),
            ),
            coroutineScope = this,
            localRoomMuteStore = FakeLocalRoomMuteStore(mapOf(A_SESSION_ID to setOf(A_ROOM_ID))),
        )
        sut.onNotifiableEventsReceived(listOf(aFallbackNotifiableEvent(sessionId = A_SESSION_ID, roomId = A_ROOM_ID)))
        runCurrent()
        showNotificationResult.assertions().isNeverCalled()
    }

    @Test
    fun `events of a room not muted on this device are displayed`() = runTest {
        val showNotificationResult = lambdaRecorder<String?, Int, Notification, Boolean> { _, _, _ -> true }
        val sut = DefaultOnNotifiableEventReceived(
            defaultNotificationDrawerManager = createDefaultNotificationDrawerManager(
                notificationDisplayer = FakeNotificationDisplayer(showNotificationResult = showNotificationResult),
            ),
            coroutineScope = this,
            localRoomMuteStore = FakeLocalRoomMuteStore(),
        )
        sut.onNotifiableEventsReceived(listOf(aFallbackNotifiableEvent(sessionId = A_SESSION_ID, roomId = A_ROOM_ID)))
        runCurrent()
        showNotificationResult.assertions().isCalledOnce()
    }
}
