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
package com.smartklicker.app.feature.overlay.config.dumb.ui.recorder

import android.content.Context
import android.graphics.Point
import android.graphics.PointF
import android.os.Build
import android.os.SystemClock

import com.smartklicker.app.core.display.config.DisplayConfigManager
import com.smartklicker.app.core.dumb.domain.model.DumbAction
import com.smartklicker.app.core.dumb.domain.model.DumbScenario
import com.smartklicker.app.core.dumb.engine.DumbActionExecutor
import com.smartklicker.app.core.ui.model.RecordedGesture
import com.smartklicker.app.core.ui.model.RecordedTouch
import com.smartklicker.app.feature.overlay.config.dumb.TEST_SCENARIO_ID
import com.smartklicker.app.feature.overlay.config.dumb.domain.DumbEditionRepository
import com.smartklicker.app.feature.overlay.config.dumb.domain.EditedDumbActionsBuilder
import com.smartklicker.app.feature.overlay.config.dumb.testDumbClick
import com.smartklicker.app.feature.overlay.config.dumb.testDumbScenario

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

import java.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class DumbScenarioRecorderViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val editedScenario = MutableStateFlow<DumbScenario?>(testDumbScenario(actions = emptyList()))
    private var savedActions: List<DumbAction>? = null
    private val executedActions: MutableList<DumbAction> = mutableListOf()

    private val mockDisplayConfigManager: DisplayConfigManager = mockk(relaxed = true)
    private val mockEditionRepository: DumbEditionRepository = mockk {
        every { dumbActionBuilder } returns
                EditedDumbActionsBuilder(mockDisplayConfigManager).apply { startEdition(TEST_SCENARIO_ID) }
        every { editedDumbScenario } returns editedScenario
        every { updateDumbActions(any()) } answers { savedActions = firstArg() }
    }
    private val mockActionExecutor: DumbActionExecutor = mockk {
        coEvery { executeRecordedAction(any()) } answers {
            executedActions.add(firstArg())
            true
        }
    }

    private lateinit var context: Context
    private lateinit var viewModel: DumbScenarioRecorderViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = RuntimeEnvironment.getApplication()
        viewModel = DumbScenarioRecorderViewModel(mockEditionRepository, mockActionExecutor)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun saveRecording_nothingRecorded_doesNotChangeTheScenario() {
        viewModel.saveRecording(context, replaceActions = true)

        verify(exactly = 0) { mockEditionRepository.updateDumbActions(any()) }
    }

    @Test
    fun saveRecording_writesTheTouchesAndTheTimeBetweenThem() {
        record(click(startTimeMs = 10_000L, x = 100.4f, y = 200.6f, durationMs = 60L))
        record(click(startTimeMs = 11_060L, x = 300f, y = 400f, durationMs = 60L))
        record(click(startTimeMs = 11_120L, x = 500f, y = 600f, durationMs = 60L))

        viewModel.saveRecording(context, replaceActions = true)

        val actions = savedActions!!
        assertEquals(4, actions.size)
        actions[0].assertIsClick(Point(100, 201), 60L)
        assertEquals(1_000L, (actions[1] as DumbAction.DumbPause).pauseDurationMs)
        actions[2].assertIsClick(Point(300, 400), 60L)
        // No time between the last two
        actions[3].assertIsClick(Point(500, 600), 60L)
        assertTrue(actions.all(DumbAction::isValid))
        assertEquals("Each action needs its own id", 4, actions.map { it.id }.distinct().size)
    }

    @Test
    fun saveRecording_replacesTheActions() {
        editedScenario.value = testDumbScenario(actions = listOf(testDumbClick(id = 42L)))
        record(click(startTimeMs = 0L))

        viewModel.saveRecording(context, replaceActions = true)

        assertEquals(1, savedActions!!.size)
        savedActions!![0].assertIsClick(Point(1, 2), 50L)
    }

    @Test
    fun saveRecording_addsTheRecordingAfterTheActions() {
        val existingAction = testDumbClick(id = 42L)
        editedScenario.value = testDumbScenario(actions = listOf(existingAction))
        record(click(startTimeMs = 0L))

        viewModel.saveRecording(context, replaceActions = false)

        assertEquals(2, savedActions!!.size)
        assertEquals(existingAction, savedActions!![0])
        savedActions!![1].assertIsClick(Point(1, 2), 50L)
    }

    @Test
    fun touch_isExecutedOnTheApplication() {
        record(click(startTimeMs = 0L, durationMs = 700L))
        testDispatcher.scheduler.advanceUntilIdle()

        executedActions.single().assertIsClick(Point(1, 2), 700L)
    }

    @Test
    fun systemGesture_isRecordedButNotExecutedAgain() {
        record(click(startTimeMs = 0L).copy(isAlreadyPerformed = true))
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { mockActionExecutor.executeRecordedAction(any()) }
        viewModel.saveRecording(context, replaceActions = true)
        assertEquals(1, savedActions!!.size)
    }

    @Test
    fun uiState_countsTheTouches() {
        assertEquals(DumbScenarioRecorderUiState(), viewModel.uiState.value)

        record(click(startTimeMs = 0L))
        record(click(startTimeMs = 1_000L), click(startTimeMs = 1_050L))
        record()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(DumbScenarioRecorderUiState(touchCount = 3, disturbedTouchCount = 0), viewModel.uiState.value)
    }

    @Test
    fun touchThroughTheOverlay_isRecordedButNotExecutedAgain() {
        viewModel.onFingerPressed(PointF(100.4f, 200.6f), isFirst = true, pressTimeMs = SystemClock.uptimeMillis())
        viewModel.onTouchEnded(context, touches = emptyList(), pressTimeMs = 0L, endTimeMs = 0L)
        viewModel.onTouchThroughOverlay(context, isInjected = false, pressTimeMs = 1_000L)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 0) { mockActionExecutor.executeRecordedAction(any()) }
        viewModel.saveRecording(context, replaceActions = true)
        savedActions!!.single().assertIsClick(Point(100, 201), 50L)
    }

    @Test
    fun touchCancelledByAnInjection_isRecordedAsATap() {
        coEvery { mockActionExecutor.executeRecordedAction(any()) } coAnswers { awaitCancellation() }
        record(click(startTimeMs = 10_000L))
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onFingerPressed(PointF(300f, 400f), isFirst = true, pressTimeMs = 11_050L)
        viewModel.onTouchEnded(context, touches = emptyList(), pressTimeMs = 11_050L, endTimeMs = 11_060L)
        viewModel.saveRecording(context, replaceActions = true)

        val actions = savedActions!!
        assertEquals(3, actions.size)
        assertEquals(1_000L, (actions[1] as DumbAction.DumbPause).pauseDurationMs)
        actions[2].assertIsClick(Point(300, 400), 50L)
    }

    @Test
    fun overlay_isOpenWhereTheFingerIsPressed() {
        viewModel.onFingerPressed(PointF(100.4f, 200.6f), isFirst = true, pressTimeMs = SystemClock.uptimeMillis())
        assertEquals(setOf(Point(100, 201)), viewModel.overlayPassThrough.positions)

        viewModel.onTouchEnded(context, touches = emptyList(), pressTimeMs = 0L, endTimeMs = 0L)
        assertTrue(viewModel.overlayPassThrough.positions.isEmpty())
    }

    private fun record(vararg touches: RecordedTouch) {
        // The time doesn't pass by itself: the end of a series of quick touches would never come
        ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
        viewModel.onFingerPressed(PointF(1f, 2f), isFirst = true, pressTimeMs = SystemClock.uptimeMillis())
        viewModel.onTouchEnded(
            context = context,
            touches = touches.toList(),
            pressTimeMs = SystemClock.uptimeMillis(),
            endTimeMs = SystemClock.uptimeMillis(),
        )
    }

    private fun click(startTimeMs: Long, x: Float = 1f, y: Float = 2f, durationMs: Long = 50L): RecordedTouch =
        RecordedTouch(startTimeMs, RecordedGesture.Click(PointF(x, y), durationMs))

    private fun DumbAction.assertIsClick(position: Point, durationMs: Long) {
        val click = this as DumbAction.DumbClick
        assertEquals(position, click.position)
        assertEquals(durationMs, click.pressDurationMs)
        assertEquals(1, click.repeatCount)
        assertEquals(0L, click.repeatDelayMs)
    }
}
