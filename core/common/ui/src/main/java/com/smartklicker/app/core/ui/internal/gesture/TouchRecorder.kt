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

import android.accessibilityservice.GestureDescription
import android.graphics.PointF
import android.os.Build
import android.view.MotionEvent

import com.smartklicker.app.core.ui.model.RecordedGesture
import com.smartklicker.app.core.ui.model.RecordedGestureFinger
import com.smartklicker.app.core.ui.model.RecordedGestureFingerMotion
import com.smartklicker.app.core.ui.model.RecordedTouch

import kotlin.math.abs

/**
 * Turns all the touch events of the screen into [RecordedTouch], one after the other and for as long as needed.
 *
 * Every position reported by the touch screen is used, including the ones batched by Android between two frames, with
 * the time at which it was measured and not the one at which it was received.
 *
 * @param touchSlopPx a finger staying within this distance of its press position is a click, as for Android.
 * @param tolerancePx the maximum distance between the finger of the user and the recorded one, at any time.
 */
internal class TouchRecorder(
    private val touchSlopPx: Float,
    private val tolerancePx: Float,
) {

    /** The size of the screen, to recognize the navigation gestures. */
    var screenWidth: Int = 0
    var screenHeight: Int = 0
    /** Width of the left and right edges in which a swipe is the back gesture. 0 if it isn't used on this device. */
    var backGestureLeftEdge: Int = 0
    var backGestureRightEdge: Int = 0

    /** All the fingers of the current touch, in press order. */
    private val tracks: MutableList<FingerTrack> = mutableListOf()
    /** The fingers currently on the screen, by pointer id. Android gives the id of a released finger to the next one. */
    private val activeTracks: MutableMap<Int, FingerTrack> = mutableMapOf()

    /**
     * @return null while the touch is in progress. Once the last finger has left the screen, what was recorded: a
     * single element, unless the touch is too long or has too many fingers for a gesture and had to be split. Empty if
     * there is nothing to record.
     */
    fun processEvent(event: MotionEvent): List<RecordedTouch>? {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                clear()
                pressFinger(event)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                addPositions(event)
                pressFinger(event)
            }
            MotionEvent.ACTION_MOVE -> addPositions(event)
            MotionEvent.ACTION_POINTER_UP -> {
                addPositions(event)
                activeTracks.remove(event.getPointerId(event.actionIndex))
            }
            MotionEvent.ACTION_UP -> {
                addPositions(event)
                val isAlreadyPerformed = isBackGesture()
                return tracks.split()
                    .map { part -> part.toRecordedTouch().copy(isAlreadyPerformed = isAlreadyPerformed) }
                    .also { clear() }
            }
            MotionEvent.ACTION_CANCEL -> {
                // Android drops the last moves not received yet, but it gives their last position. The views can also
                // be cancelled by the application itself, without any position.
                if (event.x != 0f || event.y != 0f) addPositions(event)
                return listOfNotNull(toSystemGesture()).also { clear() }
            }
        }

        return null
    }

    private fun clear() {
        tracks.clear()
        activeTracks.clear()
    }

    private fun pressFinger(event: MotionEvent) {
        if (activeTracks.size >= FINGERS_MAX_COUNT) return

        val pointerIndex = event.actionIndex
        val track = FingerTrack(FingerSample(event.eventTime, event.getX(pointerIndex), event.getY(pointerIndex)))
        tracks.add(track)
        activeTracks[event.getPointerId(pointerIndex)] = track
    }

    private fun addPositions(event: MotionEvent) {
        for (pointerIndex in 0 until event.pointerCount) {
            val track = activeTracks[event.getPointerId(pointerIndex)] ?: continue

            for (position in 0 until event.historySize) {
                track.add(
                    FingerSample(
                        timeMs = event.getHistoricalEventTime(position),
                        x = event.getHistoricalX(pointerIndex, position),
                        y = event.getHistoricalY(pointerIndex, position),
                    )
                )
            }
            track.add(FingerSample(event.eventTime, event.getX(pointerIndex), event.getY(pointerIndex)))
        }
    }

    /**
     * A gesture has a maximum duration and a maximum number of fingers. Past one of them, all the fingers still on the
     * screen are lifted and pressed again at the same place, in a new gesture starting right after.
     */
    private fun List<FingerTrack>.split(): List<List<FingerTrack>> {
        val startMs = minOf { track -> track.press.timeMs }
        val endMs = maxOf { track -> track.last.timeMs }
        val partStartsMs = mutableListOf(startMs)
        var fingersInPart = 0

        fun startPart(timeMs: Long) {
            partStartsMs.add(timeMs)
            fingersInPart = count { track -> track.press.timeMs < timeMs && track.last.timeMs > timeMs }
        }

        for (track in this) {
            while (track.press.timeMs - partStartsMs.last() > GESTURE_MAX_DURATION_MS) {
                startPart(partStartsMs.last() + GESTURE_MAX_DURATION_MS)
            }
            if (fingersInPart >= FINGERS_MAX_COUNT) startPart(track.press.timeMs)
            fingersInPart++
        }
        while (endMs - partStartsMs.last() > GESTURE_MAX_DURATION_MS) {
            startPart(partStartsMs.last() + GESTURE_MAX_DURATION_MS)
        }

        if (partStartsMs.size == 1) return listOf(this)
        return partStartsMs.mapIndexed { index, partStartMs ->
            val partEndMs = partStartsMs.getOrElse(index + 1) { endMs }
            // A finger pressed when the next part starts belongs to it
            filter { track -> track.press.timeMs < partEndMs || partEndMs == endMs }
                .mapNotNull { track -> track.between(partStartMs, partEndMs) }
        }.filter { part -> part.isNotEmpty() }
    }

    private fun List<FingerTrack>.toRecordedTouch(): RecordedTouch {
        val singleTrack = singleOrNull()
        val gesture =
            if (singleTrack != null && singleTrack.staysWithin(touchSlopPx)) singleTrack.toClick()
            else RecordedGesture.Gesture(fingers = map { track -> track.toFinger() })

        return RecordedTouch(startTimeMs = minOf { track -> track.press.timeMs }, gesture = gesture)
    }

    private fun FingerTrack.toClick(): RecordedGesture.Click =
        RecordedGesture.Click(
            position = press.toPointF(),
            durationMs = (last.timeMs - press.timeMs).coerceAtLeast(CLICK_MIN_DURATION_MS),
        )

    private fun FingerTrack.toFinger(): RecordedGestureFinger =
        RecordedGestureFinger(
            pressedAtMs = press.timeMs,
            motions = when {
                staysWithin(touchSlopPx) -> FingerTrack(listOf(press, press.copy(timeMs = last.timeMs)))
                else -> this
            }.toMotions(tolerancePx, isWaitSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O),
        )

    /**
     * Since Android 15, the back gesture is not always cancelled for the recording when the system executes it: it is
     * then recorded until its end, as any other swipe. The system decides that a touch is a back gesture as soon as
     * the finger moves, even if the user gives up afterwards.
     */
    private fun isBackGesture(): Boolean {
        val track = tracks.singleOrNull() ?: return false
        val press = track.press
        val isOnEdge = press.x < backGestureLeftEdge
                || (backGestureRightEdge > 0 && press.x >= screenWidth - backGestureRightEdge)
        if (!isOnEdge) return false

        val firstMove = track.samples.firstOrNull { sample -> sample.distanceTo(press) > touchSlopPx } ?: return false
        return firstMove.timeMs - press.timeMs <= BACK_GESTURE_MOVE_TIMEOUT_MS
                && abs(firstMove.x - press.x) > abs(firstMove.y - press.y)
    }

    /**
     * The system takes over the navigation gestures as soon as it recognizes them: they are cancelled for the
     * recording, and executed. The end of the gesture is unknown, but its start is enough to tell what it is and to
     * record a complete one.
     *
     * Any other cancelled touch had no effect for the user, there is nothing to record.
     */
    private fun toSystemGesture(): RecordedTouch? {
        val track = tracks.singleOrNull() ?: return null
        // The system recognizes them a bit before the distance at which a touch is no longer a click
        if (track.staysWithin(touchSlopPx / 2f)) return null

        val dx = track.last.x - track.press.x
        val dy = track.last.y - track.press.y
        val isHorizontal = abs(dx) > abs(dy)

        val target = when {
            isHorizontal && dx > 0 && track.press.x <= screenWidth * SCREEN_EDGE_RATIO ->
                PointF(track.press.x + screenWidth * SYSTEM_GESTURE_LENGTH_RATIO, track.press.y)
            isHorizontal && dx < 0 && track.press.x >= screenWidth * (1f - SCREEN_EDGE_RATIO) ->
                PointF(track.press.x - screenWidth * SYSTEM_GESTURE_LENGTH_RATIO, track.press.y)
            !isHorizontal && dy < 0 && track.press.y >= screenHeight * (1f - SCREEN_EDGE_RATIO) ->
                PointF(track.press.x, track.press.y - screenHeight * SYSTEM_GESTURE_LENGTH_RATIO)
            else -> return null
        }

        return RecordedTouch(
            startTimeMs = track.press.timeMs,
            gesture = RecordedGesture.Gesture(
                fingers = listOf(
                    RecordedGestureFinger(
                        pressedAtMs = track.press.timeMs,
                        motions = listOf(
                            RecordedGestureFingerMotion.Press(track.press.toPointF()),
                            RecordedGestureFingerMotion.Move(target, SYSTEM_GESTURE_DURATION_MS),
                            RecordedGestureFingerMotion.Release,
                        ),
                    ),
                ),
            ),
            isAlreadyPerformed = true,
        )
    }
}

/** Maximum number of fingers in a gesture. */
private const val FINGERS_MAX_COUNT = 5
/** A gesture lasting exactly the limit of Android is rejected. */
private val GESTURE_MAX_DURATION_MS: Long = GestureDescription.getMaxGestureDuration() - 1
/** A click press duration can't be null, use this value for the taps recorded within the same millisecond. */
private const val CLICK_MIN_DURATION_MS = 1L

/** Past this time, the system considers that a finger still at its press position is not doing a back gesture. */
private const val BACK_GESTURE_MOVE_TIMEOUT_MS = 250L
/** Part of the screen, from its edges, in which a navigation gesture starts. */
private const val SCREEN_EDGE_RATIO = 0.1f
/** Length of a recorded navigation gesture, long enough to always be recognized. */
private const val SYSTEM_GESTURE_LENGTH_RATIO = 0.4f
private const val SYSTEM_GESTURE_DURATION_MS = 250L
