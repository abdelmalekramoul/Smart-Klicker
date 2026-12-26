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
package com.smartklicker.app.core.ui.internal.gesture

import android.graphics.PointF
import android.os.Build
import android.view.InputDevice
import android.view.MotionEvent

import com.smartklicker.app.core.ui.model.RecordedGesture
import com.smartklicker.app.core.ui.model.RecordedGestureFinger
import com.smartklicker.app.core.ui.model.RecordedGestureFingerMotion
import com.smartklicker.app.core.ui.model.RecordedGestureFingerMotion.Move
import com.smartklicker.app.core.ui.model.RecordedGestureFingerMotion.Press
import com.smartklicker.app.core.ui.model.RecordedGestureFingerMotion.Release
import com.smartklicker.app.core.ui.model.RecordedGestureFingerMotion.Wait
import com.smartklicker.app.core.ui.model.RecordedTouch
import com.smartklicker.app.core.ui.model.getTotalDurationMs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class TouchRecorderTests {

    private val recorder = TouchRecorder(touchSlopPx = SLOP, tolerancePx = TOLERANCE).apply {
        screenWidth = 1000
        screenHeight = 2000
    }

    /** Positions of the fingers currently on screen, by pointer id. The insertion order defines the pointer index. */
    private val pointers = LinkedHashMap<Int, PointF>()

    // --- Clicks ---

    @Test
    fun `nothing is recorded until the last finger is lifted`() {
        assertNull(down(id = 0, x = 100f, y = 100f, timeMs = 1000L))
        assertNull(move(id = 0, x = 300f, y = 100f, timeMs = 1050L))
        assertNull(down(id = 1, x = 500f, y = 500f, timeMs = 1100L))
        assertNull(release(id = 0, timeMs = 1200L))

        assertEquals(1, release(id = 1, timeMs = 1300L)?.size)
    }

    @Test
    fun `tap is a click with its exact position, time and duration`() {
        down(id = 0, x = 123f, y = 456f, timeMs = 1000L)

        assertEquals(
            listOf(RecordedTouch(1000L, RecordedGesture.Click(PointF(123f, 456f), 67L))),
            up(id = 0, timeMs = 1067L),
        )
    }

    @Test
    fun `long press with a trembling finger is a click at the press position`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)
        for (timeMs in 10L..2_990L step 10) move(id = 0, x = 100f + (timeMs / 10 % 3) * 5, y = 95f, timeMs = timeMs)

        assertEquals(RecordedGesture.Click(PointF(100f, 100f), 3000L), up(id = 0, timeMs = 3000L).single().gesture)
    }

    @Test
    fun `tap within the same millisecond lasts one millisecond`() {
        down(id = 0, x = 1f, y = 1f, timeMs = 5L)

        assertEquals(RecordedGesture.Click(PointF(1f, 1f), 1L), up(id = 0, timeMs = 5L).single().gesture)
    }

    @Test
    fun `successive touches are independent`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)
        up(id = 0, timeMs = 50L)
        down(id = 0, x = 700f, y = 700f, timeMs = 500L)

        val touch = up(id = 0, timeMs = 580L).single()
        assertEquals(RecordedTouch(500L, RecordedGesture.Click(PointF(700f, 700f), 80L)), touch)
        assertEquals(580L, touch.endTimeMs)
    }

    // --- Swipes ---

    @Test
    fun `swipe at constant speed is a single move`() {
        down(id = 0, x = 500f, y = 1500f, timeMs = 0L)
        for (step in 1..30) move(id = 0, x = 500f, y = 1500f - step * 30f, timeMs = step * 10L)

        assertEquals(
            listOf(Press(PointF(500f, 1500f)), Move(PointF(500f, 600f), 300L), Release),
            up(id = 0, timeMs = 305L).singleFinger().motions,
        )
    }

    @Test
    fun `swipe after a long press keeps the long press`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)
        move(id = 0, x = 101f, y = 101f, timeMs = 300L)
        move(id = 0, x = 101f, y = 101f, timeMs = 700L)
        for (step in 1..10) move(id = 0, x = 101f + step * 40f, y = 101f, timeMs = 700L + step * 10L)

        val motions = up(id = 0, timeMs = 1000L).singleFinger().motions
        assertEquals(5, motions.size)
        assertEquals(700L, (motions[1] as Wait).waitDurationMs)
        assertEquals(Move(PointF(501f, 101f), 100L), motions[2])
        assertEquals(200L, (motions[3] as Wait).waitDurationMs)
    }

    @Test
    fun `finger not reported while it is still only leaves its position at its first move`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)
        for (step in 1..10) move(id = 0, x = 100f + step * 40f, y = 100f, timeMs = 600L + step * 10L)

        assertEquals(
            listOf(Press(PointF(100f, 100f)), Wait(602L), Move(PointF(500f, 100f), 98L), Release),
            up(id = 0, timeMs = 705L).singleFinger().motions,
        )
    }

    @Test
    fun `speed changes are kept on a straight path`() {
        down(id = 0, x = 0f, y = 0f, timeMs = 0L)
        for (step in 1..50) move(id = 0, x = step * 2f, y = 0f, timeMs = step * 10L)
        for (step in 1..10) move(id = 0, x = 100f + step * 80f, y = 0f, timeMs = 500L + step * 10L)

        assertEquals(
            listOf(Press(PointF(0f, 0f)), Move(PointF(100f, 0f), 500L), Move(PointF(900f, 0f), 100L), Release),
            up(id = 0, timeMs = 608L).singleFinger().motions,
        )
    }

    @Test
    fun `any path is followed within the tolerance, at any time, with few motions`() {
        val path = { timeMs: Long ->
            // Accelerates, slows down and turns
            val progress = (timeMs / 1500.0).pow(1.7)
            PointF((100 + 700 * progress).toFloat(), (900 + 400 * sin(progress * 9)).toFloat())
        }
        down(id = 0, x = path(0).x, y = path(0).y, timeMs = 0L)
        for (timeMs in 8L..1496L step 8) move(id = 0, x = path(timeMs).x, y = path(timeMs).y, timeMs = timeMs)

        val finger = up(id = 0, timeMs = 1500L).singleFinger()

        for (timeMs in 8L..1496L step 8) {
            val expected = path(timeMs)
            val actual = finger.positionAt(timeMs)
            val distance = hypot(expected.x - actual.x, expected.y - actual.y)
            assertTrue("Finger is $distance px away at $timeMs ms", distance <= TOLERANCE * 2)
        }
        assertTrue("There are ${finger.motions.size} motions", finger.motions.size < 40)
    }

    @Test
    fun `positions batched by Android between two frames are used`() {
        down(id = 0, x = 0f, y = 0f, timeMs = 0L)
        // The finger goes right then down in a single event
        pointers[0] = PointF(400f, 0f)
        val event = event(MotionEvent.ACTION_MOVE, actionIndex = 0, timeMs = 50L)
        event.addBatch(100L, coordsOf(PointF(400f, 400f)), 0)
        recorder.processEvent(event)
        pointers[0] = PointF(400f, 400f)

        assertEquals(
            listOf(Press(PointF(0f, 0f)), Move(PointF(400f, 0f), 50L), Move(PointF(400f, 400f), 50L), Release),
            up(id = 0, timeMs = 105L).singleFinger().motions,
        )
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.N])
    fun `before Android 8, the time spent still is given to the moves`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)
        move(id = 0, x = 100f, y = 100f, timeMs = 500L)
        move(id = 0, x = 500f, y = 100f, timeMs = 600L)

        assertEquals(
            listOf(Press(PointF(100f, 100f)), Move(PointF(500f, 100f), 900L), Release),
            up(id = 0, timeMs = 900L).singleFinger().motions,
        )
    }

    // --- Several fingers ---

    @Test
    fun `pinch keeps the timeline of each finger`() {
        down(id = 0, x = 400f, y = 1000f, timeMs = 2000L)
        down(id = 1, x = 600f, y = 1000f, timeMs = 2030L)
        for (step in 1..20) {
            pointers[0] = PointF(400f - step * 10f, 1000f)
            move(id = 1, x = 600f + step * 10f, y = 1000f, timeMs = 2030L + step * 10L)
        }
        up(id = 0, timeMs = 2240L)

        val touch = up(id = 1, timeMs = 2260L).single()
        val (first, second) = (touch.gesture as RecordedGesture.Gesture).fingers

        assertEquals(2000L, touch.startTimeMs)
        assertEquals(2000L, first.pressedAtMs)
        assertEquals(PointF(200f, 1000f), first.lastPosition())
        assertEquals(2030L, second.pressedAtMs)
        assertEquals(PointF(800f, 1000f), second.lastPosition())
    }

    @Test
    fun `two still fingers are a gesture`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)
        down(id = 1, x = 900f, y = 900f, timeMs = 40L)
        up(id = 0, timeMs = 100L)

        assertEquals(
            RecordedGesture.Gesture(
                listOf(
                    RecordedGestureFinger(0L, listOf(Press(PointF(100f, 100f)), Wait(100L), Release)),
                    RecordedGestureFinger(40L, listOf(Press(PointF(900f, 900f)), Wait(110L), Release)),
                )
            ),
            up(id = 1, timeMs = 150L).single().gesture,
        )
    }

    @Test
    fun `released finger pressed again is another finger`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)
        down(id = 1, x = 900f, y = 900f, timeMs = 100L)
        up(id = 1, timeMs = 150L)
        down(id = 1, x = 800f, y = 800f, timeMs = 300L)
        up(id = 1, timeMs = 350L)

        val fingers = (up(id = 0, timeMs = 500L).single().gesture as RecordedGesture.Gesture).fingers
        assertEquals(listOf(0L, 100L, 300L), fingers.map { it.pressedAtMs })
    }

    @Test
    fun `too many presses while a finger is held are split`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)
        repeat(9) { index ->
            down(id = 1, x = 900f, y = 900f, timeMs = 100L + index * 100L)
            up(id = 1, timeMs = 150L + index * 100L)
        }
        val touches = up(id = 0, timeMs = 1000L)

        val fingers = touches.map { (it.gesture as RecordedGesture.Gesture).fingers }
        assertTrue(fingers.all { it.size <= 5 })
        // The nine presses are all there, at their time
        assertEquals(
            (100L..900L step 100).toList(),
            fingers.flatten().filter { it.press().position.x == 900f }.map { it.pressedAtMs },
        )
        // And the held finger is pressed during the whole recording
        val held = fingers.flatten().filter { it.press().position.x == 100f }
        assertEquals(0L, held.first().pressedAtMs)
        held.zipWithNext { finger, next -> assertEquals(next.pressedAtMs, finger.pressedAtMs + finger.durationMs()) }
        assertEquals(1000L, held.last().pressedAtMs + held.last().durationMs())
    }

    @Test
    fun `touch longer than the Android limit is split`() {
        down(id = 0, x = 100f, y = 100f, timeMs = 0L)

        val touches = up(id = 0, timeMs = 150_000L)

        assertEquals(3, touches.size)
        assertTrue(touches.all { it.gesture.getTotalDurationMs() < 60_000L })
        assertEquals(150_000L, touches.sumOf { it.gesture.getTotalDurationMs() })
        assertEquals(150_000L, touches.last().endTimeMs)
    }

    // --- Cancelled touches ---

    @Test
    fun `back gesture taken over by the system is completed`() {
        down(id = 0, x = 2f, y = 900f, timeMs = 0L)
        move(id = 0, x = 60f, y = 905f, timeMs = 30L)

        val touch = cancel(timeMs = 35L).single()

        assertTrue(touch.isAlreadyPerformed)
        assertEquals(PointF(402f, 900f), touch.singleFinger().lastPosition())
    }

    @Test
    fun `navigation gestures taken over before their first move is received are completed`() {
        down(id = 0, x = 2f, y = 900f, timeMs = 0L)
        val back = cancel(x = 60f, y = 905f, timeMs = 35L).single()
        assertTrue(back.isAlreadyPerformed)
        assertEquals(PointF(402f, 900f), back.singleFinger().lastPosition())

        down(id = 0, x = 998f, y = 900f, timeMs = 1_000L)
        val rightBack = cancel(x = 940f, y = 905f, timeMs = 1_035L).single()
        assertEquals(PointF(598f, 900f), rightBack.singleFinger().lastPosition())

        down(id = 0, x = 500f, y = 1995f, timeMs = 2_000L)
        val home = cancel(x = 510f, y = 1900f, timeMs = 2_035L).single()
        assertEquals(PointF(500f, 1195f), home.singleFinger().lastPosition())
    }

    @Test
    fun `touch cancelled without a position keeps the last one received`() {
        down(id = 0, x = 990f, y = 900f, timeMs = 0L)
        assertEquals(emptyList<RecordedTouch>(), cancel(x = 0f, y = 0f, timeMs = 35L))

        down(id = 0, x = 990f, y = 900f, timeMs = 1_000L)
        move(id = 0, x = 940f, y = 905f, timeMs = 1_030L)
        assertEquals(PointF(590f, 900f), cancel(x = 0f, y = 0f, timeMs = 1_035L).single().singleFinger().lastPosition())
    }

    @Test
    fun `home gesture taken over by the system is completed`() {
        down(id = 0, x = 500f, y = 1995f, timeMs = 0L)
        move(id = 0, x = 510f, y = 1900f, timeMs = 30L)

        val touch = cancel(timeMs = 35L).single()

        assertTrue(touch.isAlreadyPerformed)
        assertEquals(PointF(500f, 1195f), touch.singleFinger().lastPosition())
    }

    @Test
    fun `other cancelled touches are dropped`() {
        down(id = 0, x = 500f, y = 900f, timeMs = 0L)
        move(id = 0, x = 560f, y = 905f, timeMs = 30L)
        assertEquals(emptyList<RecordedTouch>(), cancel(timeMs = 35L))

        // A tap close to the edge is not a navigation gesture
        down(id = 0, x = 20f, y = 900f, timeMs = 50L)
        assertEquals(emptyList<RecordedTouch>(), cancel(x = 21f, y = 900f, timeMs = 60L))

        // And the next one is not affected
        down(id = 0, x = 10f, y = 10f, timeMs = 100L)
        val touch = up(id = 0, timeMs = 150L).single()
        assertFalse(touch.isAlreadyPerformed)
        assertEquals(RecordedGesture.Click(PointF(10f, 10f), 50L), touch.gesture)
    }

    // --- Back gestures executed by the system without cancelling them ---

    @Test
    fun `complete back gesture is recorded as it is, and not performed again`() {
        setBackGestureEdges(widthPx = 80)

        down(id = 0, x = 2f, y = 900f, timeMs = 0L)
        move(id = 0, x = 302f, y = 910f, timeMs = 100L)
        val leftSwipe = up(id = 0, timeMs = 100L).single()
        assertTrue(leftSwipe.isAlreadyPerformed)
        assertEquals(PointF(302f, 910f), leftSwipe.singleFinger().lastPosition())

        down(id = 0, x = 990f, y = 900f, timeMs = 1_000L)
        move(id = 0, x = 700f, y = 910f, timeMs = 1_100L)
        assertTrue(up(id = 0, timeMs = 1_100L).single().isAlreadyPerformed)
    }

    @Test
    fun `other touches on the edges are performed`() {
        setBackGestureEdges(widthPx = 80)

        // Tap
        down(id = 0, x = 2f, y = 900f, timeMs = 0L)
        assertFalse(up(id = 0, timeMs = 50L).single().isAlreadyPerformed)

        // Vertical scroll
        down(id = 0, x = 2f, y = 900f, timeMs = 1_000L)
        move(id = 0, x = 20f, y = 300f, timeMs = 1_100L)
        assertFalse(up(id = 0, timeMs = 1_100L).single().isAlreadyPerformed)

        // Drag after a long press
        down(id = 0, x = 2f, y = 900f, timeMs = 2_000L)
        move(id = 0, x = 302f, y = 900f, timeMs = 2_600L)
        assertFalse(up(id = 0, timeMs = 2_600L).single().isAlreadyPerformed)

        // Swipe with two fingers
        down(id = 0, x = 2f, y = 900f, timeMs = 3_000L)
        down(id = 1, x = 2f, y = 1_100f, timeMs = 3_010L)
        move(id = 0, x = 302f, y = 900f, timeMs = 3_100L)
        release(id = 0, timeMs = 3_100L)
        assertFalse(up(id = 1, timeMs = 3_100L).single().isAlreadyPerformed)
    }

    @Test
    fun `swipe away from the edges, or without back gesture, is performed`() {
        down(id = 0, x = 2f, y = 900f, timeMs = 0L)
        move(id = 0, x = 302f, y = 900f, timeMs = 100L)
        assertFalse(up(id = 0, timeMs = 100L).single().isAlreadyPerformed)

        down(id = 0, x = 999f, y = 900f, timeMs = 1_000L)
        move(id = 0, x = 700f, y = 900f, timeMs = 1_100L)
        assertFalse(up(id = 0, timeMs = 1_100L).single().isAlreadyPerformed)

        setBackGestureEdges(widthPx = 80)
        down(id = 0, x = 200f, y = 900f, timeMs = 2_000L)
        move(id = 0, x = 500f, y = 900f, timeMs = 2_100L)
        assertFalse(up(id = 0, timeMs = 2_100L).single().isAlreadyPerformed)
    }

    // --- Utils ---

    private fun setBackGestureEdges(widthPx: Int) {
        recorder.backGestureLeftEdge = widthPx
        recorder.backGestureRightEdge = widthPx
    }

    private fun down(id: Int, x: Float, y: Float, timeMs: Long): List<RecordedTouch>? {
        pointers[id] = PointF(x, y)
        val action = if (pointers.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN
        return recorder.processEvent(event(action, pointers.keys.indexOf(id), timeMs))
    }

    private fun move(id: Int, x: Float, y: Float, timeMs: Long): List<RecordedTouch>? {
        pointers[id] = PointF(x, y)
        return recorder.processEvent(event(MotionEvent.ACTION_MOVE, actionIndex = 0, timeMs = timeMs))
    }

    private fun up(id: Int, timeMs: Long): List<RecordedTouch> =
        release(id, timeMs).orEmpty()

    /** Same as [up], but keeps the difference between a touch in progress (null) and nothing to record (empty). */
    private fun release(id: Int, timeMs: Long): List<RecordedTouch>? {
        val action = if (pointers.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP
        val touches = recorder.processEvent(event(action, pointers.keys.indexOf(id), timeMs))
        pointers.remove(id)
        return touches
    }

    /** Cancel a touch with a single finger, at a position different from the last one received. */
    private fun cancel(x: Float, y: Float, timeMs: Long): List<RecordedTouch> {
        pointers[pointers.keys.single()] = PointF(x, y)
        return cancel(timeMs)
    }

    private fun cancel(timeMs: Long): List<RecordedTouch> {
        val touches = recorder.processEvent(event(MotionEvent.ACTION_CANCEL, actionIndex = 0, timeMs = timeMs))
        pointers.clear()
        return checkNotNull(touches) { "A cancelled touch is over" }
    }

    private fun event(action: Int, actionIndex: Int, timeMs: Long): MotionEvent {
        val properties = pointers.keys.map { id ->
            MotionEvent.PointerProperties().apply {
                this.id = id
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }

        return MotionEvent.obtain(
            0L,
            timeMs,
            action or (actionIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            pointers.size,
            properties.toTypedArray(),
            coordsOf(*pointers.values.toTypedArray()),
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            0,
        )
    }

    private fun coordsOf(vararg positions: PointF): Array<MotionEvent.PointerCoords> =
        positions.map { position ->
            MotionEvent.PointerCoords().apply {
                x = position.x
                y = position.y
            }
        }.toTypedArray()

    private fun List<RecordedTouch>.singleFinger(): RecordedGestureFinger =
        single().singleFinger()

    private fun RecordedTouch.singleFinger(): RecordedGestureFinger =
        (gesture as RecordedGesture.Gesture).fingers.single()

    private fun RecordedGestureFinger.press(): Press =
        motions.first() as Press

    private fun RecordedGestureFinger.lastPosition(): PointF =
        motions.filterIsInstance<Move>().last().moveToPosition

    private fun RecordedGestureFinger.durationMs(): Long =
        motions.sumOf { motion -> motion.durationMs() }

    private fun RecordedGestureFingerMotion.durationMs(): Long =
        when (this) {
            is Move -> moveToDurationMs
            is Wait -> waitDurationMs
            is Press, Release -> 0L
        }

    /** The position of the finger when the motions are replayed. */
    private fun RecordedGestureFinger.positionAt(timeMs: Long): PointF {
        var position = press().position
        var motionStartMs = 0L
        for (motion in motions) {
            val motionEndMs = motionStartMs + motion.durationMs()
            if (motion is Move) {
                if (timeMs < motionEndMs) {
                    val progress = (timeMs - motionStartMs).toFloat() / motion.moveToDurationMs
                    return PointF(
                        position.x + (motion.moveToPosition.x - position.x) * progress,
                        position.y + (motion.moveToPosition.y - position.y) * progress,
                    )
                }
                position = motion.moveToPosition
            } else if (timeMs < motionEndMs) {
                return position
            }
            motionStartMs = motionEndMs
        }
        return position
    }

    private companion object {
        const val SLOP = 24f
        const val TOLERANCE = 9f
    }
}
