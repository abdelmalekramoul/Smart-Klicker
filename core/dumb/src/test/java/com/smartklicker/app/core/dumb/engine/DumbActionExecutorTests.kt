/*
 * Copyright (C) 2026 Smart Klicker contributors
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
package com.smartklicker.app.core.dumb.engine

import android.graphics.Point
import android.os.Build

import com.smartklicker.app.core.base.identifier.Identifier
import com.smartklicker.app.core.common.actions.AndroidActionExecutor
import com.smartklicker.app.core.dumb.domain.model.DumbAction

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

import java.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class DumbActionExecutorTests {

    private val testDispatcher = StandardTestDispatcher()

    /** Time taken by the system to execute a gesture. */
    private var dispatchDurationMs: Long = CLICK_DURATION_MS
    private val mockAndroidExecutor: AndroidActionExecutor = mockk {
        coEvery { dispatchBuiltGesture(any()) } answers {
            ShadowSystemClock.advanceBy(Duration.ofMillis(dispatchDurationMs))
        }
    }

    private val executor = DumbActionExecutor(mockAndroidExecutor)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `pause lasts exactly its duration`() = runTest(testDispatcher) {
        executor.executeDumbAction(CLICK, randomize = false)

        assertEquals(500L, executePause(500L))
    }

    @Test
    fun `pause catches up the time lost by the gestures before it`() = runTest(testDispatcher) {
        dispatchDurationMs = CLICK_DURATION_MS + 12L

        executor.executeDumbAction(CLICK, randomize = false)
        executor.executeDumbAction(CLICK, randomize = false)

        assertEquals(476L, executePause(500L))
        assertEquals(500L, executePause(500L))
    }

    @Test
    fun `pause catches up the time lost by each repeat of a gesture`() = runTest(testDispatcher) {
        dispatchDurationMs = CLICK_DURATION_MS + 12L

        executor.executeDumbAction(CLICK.copy(repeatCount = 3), randomize = false)

        assertEquals(464L, executePause(500L))
    }

    @Test
    fun `lateness of a short pause is caught up by the next one`() = runTest(testDispatcher) {
        dispatchDurationMs = CLICK_DURATION_MS + 12L

        executor.executeDumbAction(CLICK, randomize = false)

        assertEquals(0L, executePause(10L))
        assertEquals(498L, executePause(500L))
    }

    @Test
    fun `lateness is limited when the system is too slow`() = runTest(testDispatcher) {
        dispatchDurationMs = 3_000L

        executor.executeDumbAction(CLICK, randomize = false)

        assertEquals(400L, executePause(500L))
    }

    @Test
    fun `lateness is not kept for the next scenario`() = runTest(testDispatcher) {
        dispatchDurationMs = CLICK_DURATION_MS + 12L
        executor.executeDumbAction(CLICK, randomize = false)

        executor.onScenarioStarted()

        assertEquals(500L, executePause(500L))
    }

    @Test
    fun `recorded action is dispatched once with its result`() = runTest(testDispatcher) {
        coEvery { mockAndroidExecutor.tryDispatchBuiltGesture(any()) } returnsMany listOf(true, false)

        assertTrue(executor.executeRecordedAction(CLICK.copy(repeatCount = 3)))
        assertFalse(executor.executeRecordedAction(CLICK))

        coVerify(exactly = 2) { mockAndroidExecutor.tryDispatchBuiltGesture(any()) }
    }

    @Test
    fun `recorded pause has nothing to dispatch`() = runTest(testDispatcher) {
        assertTrue(executor.executeRecordedAction(pause(500L)))

        coVerify(exactly = 0) { mockAndroidExecutor.tryDispatchBuiltGesture(any()) }
    }

    /** @return how long the pause really lasts. */
    private suspend fun TestScope.executePause(durationMs: Long): Long {
        val startMs = currentTime
        executor.executeDumbAction(pause(durationMs), randomize = false)
        return currentTime - startMs
    }

    private fun pause(durationMs: Long): DumbAction =
        DumbAction.DumbPause(id = ID, scenarioId = ID, name = "Pause", pauseDurationMs = durationMs)

    private companion object {
        const val CLICK_DURATION_MS = 50L

        val ID = Identifier(databaseId = 1L)
        val CLICK = DumbAction.DumbClick(
            id = ID,
            scenarioId = ID,
            name = "Click",
            repeatCount = 1,
            isRepeatInfinite = false,
            repeatDelayMs = 0L,
            position = Point(10, 20),
            pressDurationMs = CLICK_DURATION_MS,
        )
    }
}
