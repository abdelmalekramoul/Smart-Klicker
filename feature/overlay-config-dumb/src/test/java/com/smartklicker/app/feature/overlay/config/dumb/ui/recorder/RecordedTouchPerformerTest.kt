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

import android.graphics.Point
import android.os.Build

import com.smartklicker.app.core.base.identifier.Identifier
import com.smartklicker.app.core.dumb.domain.model.DumbAction
import com.smartklicker.app.core.dumb.domain.model.DumbGestureFinger
import com.smartklicker.app.core.dumb.domain.model.DumbGestureFingerMotion

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class RecordedTouchPerformerTest {

    @Test
    fun tap_isPerformed_asSoonAsTheFingerIsLifted() = runTest {
        val phone = FakePhone(this)

        phone.userDown(click(id = 1, durationMs = 80))
        wait(80)
        assertTrue(phone.injections.isEmpty())
        phone.userUp(click(id = 1, durationMs = 80))
        advanceUntilIdle()

        // The duration of a tap has no effect for the application
        assertEquals(listOf(click(id = 1, durationMs = 40)), phone.appActions)
        assertEquals("The overlay was already open", 80L, phone.injections.single().timeMs)
        assertTrue(phone.performer.isUndisturbed())
        assertTrue(phone.openPositions.isEmpty())
    }

    @Test
    fun veryShortTap_waitsForTheOverlayToBeOpen() = runTest {
        val phone = FakePhone(this)

        phone.userDown(click(id = 1, durationMs = 5))
        wait(5)
        phone.userUp(click(id = 1, durationMs = 5))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1, durationMs = 5)), phone.appActions)
        assertEquals(32L, phone.injections.single().timeMs)
    }

    @Test
    fun longClick_keepsItsDuration() = runTest {
        val phone = FakePhone(this)

        phone.userTouch(click(id = 1, durationMs = 800))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1, durationMs = 800)), phone.appActions)
    }

    @Test
    fun overlay_isOpenOnlyWhereTheFingersArePressed() = runTest {
        val phone = FakePhone(this)
        val gesture = gesture(id = 1, fingerCount = 2, durationMs = 500)

        phone.performer.onUserFingerPressed(Point(0, 0), isFirst = true, pressTimeMs = currentTime)
        wait(20)
        assertEquals(setOf(Point(0, 0)), phone.openPositions)
        phone.performer.onUserFingerPressed(Point(100, 0), isFirst = false, pressTimeMs = currentTime)
        wait(20)
        assertEquals(setOf(Point(0, 0), Point(100, 0)), phone.openPositions)

        phone.performer.onUserTouchEnded(listOf(gesture))
        wait(100)
        assertEquals(1, phone.injections.size)
        assertEquals(
            "All the injected fingers must reach the application",
            setOf(Point(0, 0), Point(100, 0)),
            phone.openPositions,
        )
        advanceUntilIdle()

        assertEquals(listOf(gesture), phone.appActions)
        assertTrue(phone.openPositions.isEmpty())
    }

    @Test
    fun overlay_isClosed_onceTheInjectedFingerIsOnTheApplication() = runTest {
        val phone = FakePhone(this)

        phone.userTouch(click(id = 1, durationMs = 800))
        wait(100)

        assertEquals(1, phone.injections.size)
        assertTrue(phone.appActions.isEmpty())
        assertTrue(phone.openPositions.isEmpty())
    }

    @Test
    fun nothingToPerform_overlayIsClosed() = runTest {
        val phone = FakePhone(this)

        phone.userDown(click(id = 1))
        wait(30)
        phone.userUp()
        advanceUntilIdle()

        assertTrue(phone.openPositions.isEmpty())
        assertTrue(phone.injections.isEmpty())
    }

    @Test
    fun nothingIsInjected_whileTheUserTouchesTheScreen() = runTest {
        val phone = FakePhone(this)

        phone.userDown(click(id = 1))
        phone.userUp(click(id = 1))
        // Before the system has applied the change of the overlay
        wait(10)
        phone.userDown(click(id = 2))
        wait(1_000)
        assertTrue(phone.injections.isEmpty())
        phone.userUp(click(id = 2, durationMs = 1_000))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1), click(id = 2, durationMs = 1_000)), phone.appActions)
        assertTrue(phone.performer.isUndisturbed())
    }

    @Test
    fun interruptedTap_isPerformedAgain() = runTest {
        val phone = FakePhone(this)

        phone.userTouch(click(id = 1))
        wait(20)
        assertEquals(1, phone.injections.size)
        phone.userTouch(click(id = 2))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1), click(id = 2)), phone.appActions)
        assertEquals(3, phone.injections.size)
        assertTrue(phone.performer.isUndisturbed())
    }

    @Test
    fun interruptedLongClick_isNotPerformedAgain_andTheUserIsWarned() = runTest {
        val phone = FakePhone(this)

        phone.userTouch(click(id = 1, durationMs = 2_000))
        wait(500)
        phone.userTouch(click(id = 2))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 2)), phone.appActions)
        assertEquals(1, phone.performer.disturbedTouchCount.value)
    }

    @Test
    fun injectionCaughtByTheOverlay_isPerformedAgain_untilTheOverlayIsOpen() = runTest {
        val phone = FakePhone(this, overlayLatencyMs = 100)

        phone.userTouch(click(id = 1))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1)), phone.appActions)
        // From the end of the touch, every 16 ms
        assertEquals(listOf(60L, 76L, 92L, 108L), phone.injections.map { injection -> injection.timeMs })
        assertTrue(phone.performer.isUndisturbed())
    }

    @Test
    fun overlayNeverLettingTheInjectionThrough_givesUp() = runTest {
        val phone = FakePhone(this, overlayLatencyMs = 10_000)

        phone.userTouch(click(id = 1))
        advanceUntilIdle()

        assertTrue(phone.appActions.isEmpty())
        assertEquals(40, phone.injections.size)
    }

    @Test
    fun touchOfAnotherSource_isNotIgnored() = runTest {
        val phone = FakePhone(this)

        assertFalse(phone.performer.onInjectedTouchCaught())
    }

    @Test
    fun touchThroughTheOverlay_isATapAtThePreviousPosition() = runTest {
        val phone = FakePhone(this, overlayLatencyMs = 30)

        phone.userTouch(click(id = 1))
        // The overlay is not closed yet
        wait(20)
        phone.userDown(click(id = 1))
        advanceUntilIdle()

        assertEquals(listOf(Point(10, 20)), phone.touchesThroughOverlay)
        assertEquals("The interrupted tap is performed again", listOf(click(id = 1)), phone.appActions)
        assertTrue(phone.performer.isUndisturbed())
    }

    @Test
    fun touchThroughTheOverlay_isNotCancelledByTheNextInjection() = runTest {
        val phone = FakePhone(this, overlayLatencyMs = 10)

        phone.userDown(click(id = 1))
        wait(5)
        phone.userUp(click(id = 1))
        // The overlay is open, but the injection has not started yet
        wait(15)
        phone.userDown(click(id = 1))
        assertEquals(listOf(Point(10, 20)), phone.touchesThroughOverlay)
        wait(250)
        assertTrue(phone.injections.isEmpty())
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1)), phone.appActions)
    }

    @Test
    fun tapCompletedJustBeforeTheNextTouch_isNotPerformedAgain() = runTest {
        // The answer of the system comes after the next touch
        val phone = FakePhone(this, answerDelayMs = 60)

        phone.userTouch(click(id = 1))
        wait(50)
        phone.userTouch(click(id = 2))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1), click(id = 2)), phone.appActions)
        assertEquals(2, phone.injections.size)
    }

    @Test
    fun doubleTap_isADoubleTapForTheApplication() = runTest {
        val phone = FakePhone(this)

        phone.userTouch(click(id = 1))
        wait(100)
        phone.userTouch(click(id = 1))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1), click(id = 1)), phone.appActions)
        assertEquals(2, phone.injections.size)
        assertTrue(phone.injections[1].timeMs - phone.injections[0].timeMs < ANDROID_DOUBLE_TAP_TIMEOUT_MS)
        assertTrue(phone.performer.isUndisturbed())
    }

    @Test
    fun quickSeries_isRecordedAndPerformedCompletely() = runTest {
        val phone = FakePhone(this)
        val clicks = (1L..20L).map { id -> click(id) }

        clicks.forEach { click ->
            phone.userTouch(click)
            wait(90)
        }
        advanceUntilIdle()

        assertEquals(clicks, phone.appActions)
        assertEquals(clicks.size, phone.injections.size)
        assertTrue(phone.touchesThroughOverlay.isEmpty())
        assertTrue(phone.performer.isUndisturbed())
    }

    @Test
    fun seriesQuickerThanTheApplication_isPerformedAtItsEnd() = runTest {
        val phone = FakePhone(this)
        val clicks = (1L..20L).map { id -> click(id) }

        clicks.forEach { click ->
            phone.userTouch(click)
            wait(30)
        }
        // Only the first one was attempted
        assertEquals(1, phone.injections.size)
        advanceUntilIdle()

        assertEquals(clicks, phone.appActions)
        assertEquals(clicks.size + 1, phone.injections.size)
        assertTrue(phone.performer.isUndisturbed())
    }

    @Test
    fun severalPartsOfATouch_arePerformedInOrder() = runTest {
        val phone = FakePhone(this)

        phone.userTouch(click(id = 1, durationMs = 300), click(id = 2, durationMs = 400))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1, durationMs = 300), click(id = 2, durationMs = 400)), phone.appActions)
    }

    @Test
    fun withoutPreciseOpening_overlayIsOpenOnlyForTheInjectedFinger() = runTest {
        val phone = FakePhone(this, isOpeningPrecise = false)

        phone.userDown(click(id = 1, durationMs = 800))
        wait(800)
        assertTrue(phone.openPositions.isEmpty())
        phone.userUp(click(id = 1, durationMs = 800))
        wait(32)
        assertEquals(setOf(Point(10, 20)), phone.openPositions)
        wait(20)
        assertTrue(phone.openPositions.isEmpty())
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1, durationMs = 800)), phone.appActions)
    }

    @Test
    fun withoutPreciseOpening_overlayStaysOpen_untilTheInjectedFingerGoesThroughIt() = runTest {
        val phone = FakePhone(this, overlayLatencyMs = 100, isOpeningPrecise = false)

        phone.userTouch(click(id = 1))
        advanceUntilIdle()

        assertEquals(listOf(click(id = 1)), phone.appActions)
        assertTrue(phone.openPositions.isEmpty())
    }

    @Test
    fun withoutPreciseOpening_touchThroughTheOverlayIsUnknown_andTheUserIsWarned() = runTest {
        val phone = FakePhone(this, isOpeningPrecise = false)

        phone.userTouch(gesture(id = 1, fingerCount = 2, durationMs = 500))
        wait(100)
        phone.userDown(click(id = 2))
        advanceUntilIdle()

        assertEquals(listOf<Point?>(null), phone.touchesThroughOverlay)
        assertFalse(phone.performer.isUndisturbed())
        assertTrue(phone.appActions.isEmpty())
    }

    @Test
    fun withoutPreciseOpening_quickSeries_isRecordedAndPerformedCompletely() = runTest {
        val phone = FakePhone(this, isOpeningPrecise = false)
        val clicks = (1L..20L).map { id -> click(id) }

        clicks.forEach { click ->
            phone.userTouch(click)
            wait(110)
        }
        advanceUntilIdle()

        assertEquals(clicks, phone.appActions)
        assertTrue(phone.touchesThroughOverlay.isEmpty())
        assertTrue(phone.performer.isUndisturbed())
    }

    private suspend fun FakePhone.userTouch(vararg actions: DumbAction) {
        userDown(actions.first())
        wait(USER_TAP_DURATION_MS)
        userUp(*actions)
    }

    private fun RecordedTouchPerformer.isUndisturbed(): Boolean =
        disturbedTouchCount.value == 0

    private suspend fun wait(durationMs: Long) {
        delay(durationMs.milliseconds)
    }

    private fun click(id: Long, durationMs: Long = 40): DumbAction =
        DumbAction.DumbClick(
            id = Identifier(databaseId = id),
            scenarioId = Identifier(databaseId = 1L),
            name = "Click",
            repeatCount = 1,
            isRepeatInfinite = false,
            repeatDelayMs = 0L,
            position = Point(id.toInt() * 10, id.toInt() * 20),
            pressDurationMs = durationMs,
        )

    private fun gesture(id: Long, fingerCount: Int, durationMs: Long): DumbAction =
        DumbAction.DumbGesture(
            id = Identifier(databaseId = id),
            scenarioId = Identifier(databaseId = 1L),
            name = "Gesture",
            repeatCount = 1,
            isRepeatInfinite = false,
            repeatDelayMs = 0L,
            fingers = List(fingerCount) { index ->
                DumbGestureFinger(
                    id = Identifier(databaseId = index + 1L),
                    startTimeMs = 0L,
                    motions = listOf(
                        DumbGestureFingerMotion.Press(Identifier(databaseId = 1L), Point(index * 100, 0)),
                        DumbGestureFingerMotion.Move(Identifier(databaseId = 2L), Point(index * 100, 500), durationMs),
                        DumbGestureFingerMotion.Release(Identifier(databaseId = 3L)),
                    ),
                )
            },
        )
}

private class Injection(val timeMs: Long, val action: DumbAction)

/**
 * The behavior of Android with the touches: they go to the overlay or to the application depending on where the overlay
 * is open when the finger is pressed, the overlay takes some time to open and close, and a touch of the user cancels the
 * injected ones.
 */
@OptIn(ExperimentalCoroutinesApi::class)
private class FakePhone(
    private val scope: TestScope,
    private val overlayLatencyMs: Long = 16,
    private val isOpeningPrecise: Boolean = true,
    private val answerDelayMs: Long = 0,
) {

    val performer = RecordedTouchPerformer(
        scope = scope,
        execute = ::inject,
        setOpenPositions = ::setOpenPositions,
        isOpeningPrecise = isOpeningPrecise,
        uptimeMs = { scope.currentTime },
    )

    /** All the injected actions, and the ones received by the application until their end. */
    val injections: MutableList<Injection> = mutableListOf()
    val appActions: MutableList<DumbAction> = mutableListOf()
    /** The position given by the performer for each touch of the user missed by the overlay. */
    val touchesThroughOverlay: MutableList<Point?> = mutableListOf()

    var openPositions: Set<Point> = emptySet()
        private set

    private val userTouchCount: MutableStateFlow<Int> = MutableStateFlow(0)
    private var isUserOnOverlay: Boolean = false

    /** Press a finger where [action] starts. */
    fun userDown(action: DumbAction) {
        userTouchCount.value++
        isUserOnOverlay = isOverlayCatching(action)
        if (isUserOnOverlay) performer.onUserFingerPressed(action.pressPosition(), isFirst = true, pressTimeMs = scope.currentTime)
        else touchesThroughOverlay.add(performer.onUserTouchThroughOverlay(pressTimeMs = scope.currentTime))
    }

    fun userUp(vararg actions: DumbAction) {
        if (isUserOnOverlay) performer.onUserTouchEnded(actions.toList())
    }

    private fun setOpenPositions(positions: Set<Point>) {
        scope.launch {
            delay(overlayLatencyMs.milliseconds)
            openPositions = positions
        }
    }

    private fun isOverlayCatching(action: DumbAction): Boolean =
        if (isOpeningPrecise) action.pressPosition() !in openPositions else openPositions.isEmpty()

    private suspend fun inject(action: DumbAction): Boolean {
        injections.add(Injection(scope.currentTime, action))

        val isCaught = isOverlayCatching(action)
        if (isCaught) assertTrue(performer.onInjectedTouchCaught())
        else performer.onInjectedTouchThroughOverlay(pressTimeMs = scope.currentTime)

        val initialUserTouchCount = userTouchCount.value
        val interruption = withTimeoutOrNull(action.durationMs().milliseconds) {
            userTouchCount.first { count -> count != initialUserTouchCount }
        }
        if (interruption != null) return false

        if (!isCaught) appActions.add(action)
        delay(answerDelayMs.milliseconds)
        return true
    }

    private fun DumbAction.pressPosition(): Point =
        when (this) {
            is DumbAction.DumbClick -> position
            is DumbAction.DumbGesture -> (fingers.first().motions.first() as DumbGestureFingerMotion.Press).position
            is DumbAction.DumbPause -> error("Nothing is pressed")
        }

    private fun DumbAction.durationMs(): Long =
        when (this) {
            is DumbAction.DumbClick -> pressDurationMs
            is DumbAction.DumbGesture -> getDurationMs()
            is DumbAction.DumbPause -> pauseDurationMs
        }
}

private const val USER_TAP_DURATION_MS = 60L
private const val ANDROID_DOUBLE_TAP_TIMEOUT_MS = 300L
