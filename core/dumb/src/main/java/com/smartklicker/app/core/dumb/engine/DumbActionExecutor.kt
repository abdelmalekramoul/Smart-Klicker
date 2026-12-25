/*
 * Copyright (C) 2023 Kevin Buzeau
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

import android.os.SystemClock

import com.smartklicker.app.core.common.actions.AndroidActionExecutor
import com.smartklicker.app.core.common.actions.gesture.builder.AndroidGestureBuilder
import com.smartklicker.app.core.common.actions.model.ResolvedFinger
import com.smartklicker.app.core.common.actions.utils.getPauseDurationMs
import com.smartklicker.app.core.dumb.domain.model.DumbAction
import com.smartklicker.app.core.dumb.domain.model.Repeatable

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

@Singleton
class DumbActionExecutor @Inject constructor(
    private val androidExecutor: AndroidActionExecutor,
) {

    private val random: Random = Random(System.currentTimeMillis())
    private var randomize: Boolean = false

    private var unblockWorkaroundEnabled: Boolean = false

    /**
     * How late the scenario is on its own timeline: dispatching a gesture and being notified of its end takes a few
     * more milliseconds than the gesture itself. The next pause is shortened by this time, or it would add up over all
     * the actions of the scenario.
     */
    private var lateMs: Long = 0L

    fun setUnblockWorkaround(isEnabled: Boolean) {
        unblockWorkaroundEnabled = isEnabled
    }

    fun onScenarioStarted() {
        lateMs = 0L
    }

    suspend fun onScenarioLoopFinished() {
        if (unblockWorkaroundEnabled) {
            withContext(Dispatchers.Main) {
                androidExecutor.dispatchPixelWorkaroundGestureIfNeeded()
            }
        }
    }

    suspend fun executeDumbAction(action: DumbAction, randomize: Boolean) {
        this.randomize = randomize
        when (action) {
            is DumbAction.DumbClick -> executeDumbClick(action)
            is DumbAction.DumbGesture -> executeDumbGesture(action)
            is DumbAction.DumbPause -> executeDumbPause(action)
        }
    }

    /**
     * Executes a click or a gesture once and with its exact values, right after the user made it.
     *
     * @return false if it was not executed until its end, as when the user touched the screen meanwhile. True for a
     * pause, there is nothing to execute.
     */
    suspend fun executeRecordedAction(action: DumbAction): Boolean {
        val gestureBuilder = AndroidGestureBuilder(random = null)
        val fingers = when (action) {
            is DumbAction.DumbClick -> listOfNotNull(action.toResolvedFinger(gestureBuilder))
            is DumbAction.DumbGesture -> action.toResolvedFingers(gestureBuilder)
            is DumbAction.DumbPause -> return true
        }
        val builtGesture = gestureBuilder.build(fingers, action.name) ?: return false

        return withContext(Dispatchers.Main) {
            androidExecutor.tryDispatchBuiltGesture(builtGesture)
        }
    }

    private suspend fun executeDumbClick(dumbClick: DumbAction.DumbClick) {
        executeRepeatableGesture(dumbClick, dumbClick.name) { gestureBuilder ->
            listOfNotNull(dumbClick.toResolvedFinger(gestureBuilder))
        }
    }

    private suspend fun executeDumbGesture(dumbGesture: DumbAction.DumbGesture) {
        executeRepeatableGesture(dumbGesture, dumbGesture.name) { gestureBuilder ->
            dumbGesture.toResolvedFingers(gestureBuilder)
        }
    }

    private suspend fun executeRepeatableGesture(
        repeatable: Repeatable,
        name: String,
        resolveFingers: (AndroidGestureBuilder) -> List<ResolvedFinger>,
    ) {
        val gestureBuilder = AndroidGestureBuilder(if (randomize) random else null)
        val fingers = resolveFingers(gestureBuilder)
        val builtGesture = gestureBuilder.build(fingers, name) ?: return
        val gestureDurationMs = fingers.maxOf { finger -> finger.upMs }

        repeatable.repeat {
            trackLateness(gestureDurationMs) {
                withContext(Dispatchers.Main) {
                    androidExecutor.dispatchBuiltGesture(builtGesture)
                }
            }
        }
    }

    private suspend fun executeDumbPause(dumbPause: DumbAction.DumbPause) {
        val pauseDurationMs = dumbPause.pauseDurationMs.getPauseDurationMs(if (randomize) random else null)

        trackLateness(pauseDurationMs) {
            delay((pauseDurationMs - lateMs).coerceAtLeast(0L).milliseconds)
        }
    }

    /**
     * Executes something meant to last [expectedDurationMs], and updates [lateMs] with the time it really took.
     *
     * Limited to [LATENESS_MAX_MS]: past it, the system is having issues and catching up would skip the pauses meant
     * to wait for the application.
     */
    private suspend fun trackLateness(expectedDurationMs: Long, block: suspend () -> Unit) {
        val startMs = SystemClock.elapsedRealtime()
        block()
        val durationMs = SystemClock.elapsedRealtime() - startMs

        lateMs = (lateMs + durationMs - expectedDurationMs).coerceIn(0L, LATENESS_MAX_MS)
    }
}

private const val LATENESS_MAX_MS = 100L

