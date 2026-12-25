/*
 * Copyright (C) 2026 Kevin Buzeau
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.smartklicker.app.core.common.actions.internal

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build

import com.smartklicker.app.core.common.actions.internal.gesture.GestureExecutor
import com.smartklicker.app.core.common.actions.internal.notification.NotificationRequestExecutor
import com.smartklicker.app.core.common.actions.internal.text.TextExecutor
import com.smartklicker.app.core.common.actions.model.BuiltGesture

import kotlinx.coroutines.runBlocking

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class AndroidActionExecutorImplTests {

    private val intent = Intent(Intent.ACTION_BOOT_COMPLETED)

    private lateinit var service: AccessibilityService
    private lateinit var gestureExecutor: GestureExecutor
    private lateinit var executor: AndroidActionExecutorImpl

    @Before
    fun setUp() {
        service = mock(AccessibilityService::class.java)
        gestureExecutor = mock(GestureExecutor::class.java)
        executor = AndroidActionExecutorImpl(
            gestureExecutor = gestureExecutor,
            notificationRequestExecutor = mock(NotificationRequestExecutor::class.java),
            textExecutor = mock(TextExecutor::class.java),
        )
        executor.init(service)
    }

    @Test
    fun sendBroadcast_sent() {
        executor.sendBroadcast(intent)

        verify(service).sendBroadcast(intent)
    }

    @Test
    fun sendBroadcast_protectedAction_doesNotThrow() {
        doThrow(SecurityException("Permission Denial")).`when`(service).sendBroadcast(intent)

        executor.sendBroadcast(intent)

        verify(service).sendBroadcast(intent)
    }

    @Test
    fun tryDispatchBuiltGesture_returnsTheResultOfTheGesture() = runBlocking {
        val completedGesture = mock(BuiltGesture::class.java)
        val cancelledGesture = mock(BuiltGesture::class.java)
        `when`(gestureExecutor.dispatchBuiltGesture(service, completedGesture)).thenReturn(true)
        `when`(gestureExecutor.dispatchBuiltGesture(service, cancelledGesture)).thenReturn(false)

        assertTrue(executor.tryDispatchBuiltGesture(completedGesture))
        assertFalse(executor.tryDispatchBuiltGesture(cancelledGesture))
    }

    @Test
    fun tryDispatchBuiltGesture_noService_returnsFalse() = runBlocking {
        val gesture = mock(BuiltGesture::class.java)
        executor.clear()

        assertFalse(executor.tryDispatchBuiltGesture(gesture))
        verify(gestureExecutor, never()).dispatchBuiltGesture(service, gesture)
        Unit
    }
}
