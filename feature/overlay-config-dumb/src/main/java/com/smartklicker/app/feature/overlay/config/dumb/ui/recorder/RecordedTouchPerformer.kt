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

import android.util.Log

import com.smartklicker.app.core.dumb.domain.model.DumbAction

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlin.time.Duration.Companion.milliseconds

/**
 * Performs on the application below the touches made by the user on the recording overlay.
 *
 * Android gives a touch to a single window: the overlay has to catch the touches of the user to record them, so the
 * application never receives them. Each one is performed again for the application, once the user has lifted all
 * fingers. The overlay is not touchable, letting the touches of the user through without recording them, only for the
 * time needed for the injected finger to go through it. Once it is on the application, the rest of the injected gesture
 * belongs to the application, and the overlay catches the touches of the user again.
 *
 * Android cancels an injected gesture when the user touches the screen. So nothing is injected while the user has a
 * finger on the screen, and a click interrupted by the user is performed again.
 *
 * Must only be used from the main thread, [scope] included.
 *
 * @param execute executes an action, and returns false if it was interrupted.
 * @param setOverlayTouchable called with false when the overlay must let the touches go through it.
 * @param uptimeMs the current time.
 */
internal class RecordedTouchPerformer(
    private val scope: CoroutineScope,
    private val execute: suspend (DumbAction) -> Boolean,
    private val setOverlayTouchable: (Boolean) -> Unit,
    private val uptimeMs: () -> Long,
) {

    private val _disturbedTouchCount: MutableStateFlow<Int> = MutableStateFlow(0)
    /**
     * The number of touches made too soon after the previous one: they were not recorded, or they prevented the
     * application from receiving the previous one until its end.
     */
    val disturbedTouchCount: StateFlow<Int> = _disturbedTouchCount

    /** The actions to perform, in order. */
    private val pendingActions: ArrayDeque<DumbAction> = ArrayDeque()
    private var performJob: Job? = null

    private val isUserTouching: MutableStateFlow<Boolean> = MutableStateFlow(false)
    private var userTouchStartMs: Long = 0L
    private var userTouchEndMs: Long = NO_TIME
    /** The number of touches recorded since the start. */
    private var userTouchCount: Int = 0
    /** The number of touches made in a row, each one right after the other. */
    private var quickTouchCount: Int = 0

    /** The window receiving the finger being injected, null if there is none. */
    private var injectionTarget: CompletableDeferred<InjectionTarget>? = null
    /** Time for the system to apply a change of the overlay. It depends on the device. */
    private var overlayUpdateDelayMs: Long = OVERLAY_UPDATE_MIN_DELAY_MS

    /** The user has put a first finger on the overlay. */
    fun onUserTouchStarted() {
        userTouchStartMs = uptimeMs()
        userTouchCount++
        quickTouchCount = if (userTouchStartMs - userTouchEndMs <= QUICK_TOUCH_MAX_GAP_MS) quickTouchCount + 1 else 1
        isUserTouching.value = true
    }

    /**
     * The user has lifted all fingers.
     *
     * @param actions what the user did. Empty if there is nothing to perform.
     */
    fun onUserTouchEnded(actions: List<DumbAction>) {
        userTouchEndMs = uptimeMs()
        isUserTouching.value = false

        pendingActions.addAll(actions)
        if (performJob?.isActive == true) return
        performJob = scope.launch {
            var attemptCount = 0
            while (pendingActions.isNotEmpty()) {
                attemptCount++
                val isDone = tryToPerform(pendingActions.first())
                if (!isDone && attemptCount < ATTEMPTS_MAX_COUNT) continue

                if (!isDone) Log.w(TAG, "Can't perform the recorded action, skipping it")
                pendingActions.removeFirst()
                attemptCount = 0
            }
        }
    }

    /** A finger has reached the application below while the overlay was not touchable. */
    fun onTouchThroughOverlay(isInjected: Boolean) {
        if (isInjected) {
            injectionTarget?.complete(InjectionTarget.APPLICATION)
        } else {
            Log.w(TAG, "A touch of the user has not been recorded")
            _disturbedTouchCount.value++
        }
    }

    /**
     * An injected finger has been caught by the overlay.
     *
     * @return true if it is one of ours: it must be ignored.
     */
    fun onInjectedTouchCaught(): Boolean =
        injectionTarget?.complete(InjectionTarget.OVERLAY) != null

    /** @return false if [action] must be performed again. */
    private suspend fun tryToPerform(action: DumbAction): Boolean {
        while (true) {
            waitForUserIdle()

            val initialUserTouchCount = userTouchCount
            setOverlayTouchable(false)
            delay(overlayUpdateDelayMs.milliseconds)
            if (userTouchCount == initialUserTouchCount) return inject(action)

            // The user has touched the overlay before the system could apply the change
            setOverlayTouchable(true)
        }
    }

    private suspend fun inject(action: DumbAction): Boolean {
        val target = CompletableDeferred<InjectionTarget>()
        injectionTarget = target

        val initialUserTouchCount = userTouchCount
        val injectedAction = action.withShortenedTap()
        val startMs = uptimeMs()

        try {
            return coroutineScope {
                val execution = async { execute(injectedAction) }
                val reachedTarget = select {
                    target.onAwait { it }
                    execution.onAwait { null }
                }

                if (reachedTarget == InjectionTarget.OVERLAY) {
                    Log.d(TAG, "The overlay was still touchable after $overlayUpdateDelayMs ms")
                    overlayUpdateDelayMs = (overlayUpdateDelayMs + OVERLAY_UPDATE_DELAY_STEP_MS)
                        .coerceAtMost(OVERLAY_UPDATE_MAX_DELAY_MS)
                    execution.cancel()
                    return@coroutineScope false
                }

                // The next fingers must reach the application too
                if (injectedAction.hasSingleFinger()) setOverlayTouchable(true)

                val isExecuted = execution.await()
                val isInterrupted = userTouchCount != initialUserTouchCount
                        && (!isExecuted || userTouchStartMs < startMs + injectedAction.getDurationMs())
                if (!isInterrupted) return@coroutineScope true

                Log.d(TAG, "The recorded action has been interrupted by the user")
                // A cancelled tap has no effect. A gesture or a long click may have already had one.
                if (injectedAction.isTap()) return@coroutineScope false
                _disturbedTouchCount.value++
                true
            }
        } finally {
            injectionTarget = null
            setOverlayTouchable(true)
        }
    }

    /**
     * Wait for the user to lift all fingers. The first two touches of a quick series are performed as soon as possible
     * for the application to see a double tap. Then, the overlay stays touchable until the end of the series, there
     * isn't enough time between two touches to perform anything without missing the next one.
     */
    private suspend fun waitForUserIdle() {
        while (true) {
            isUserTouching.first { isTouching -> !isTouching }

            val idleDurationMs = if (quickTouchCount > QUICK_TOUCH_PERFORMED_COUNT) QUICK_TOUCH_MAX_GAP_MS else 0L
            val remainingMs = userTouchEndMs + idleDurationMs - uptimeMs()
            if (remainingMs <= 0L) return

            delay(remainingMs.milliseconds)
        }
    }

    private enum class InjectionTarget { APPLICATION, OVERLAY }
}

/** Longer clicks can be a long click, or be used to choose an intensity. */
private fun DumbAction.isTap(): Boolean =
    this is DumbAction.DumbClick && pressDurationMs <= TAP_MAX_DURATION_MS

/** The shorter a tap is, the less likely it is interrupted by the next one. Its duration doesn't change its effect. */
private fun DumbAction.withShortenedTap(): DumbAction =
    if (this is DumbAction.DumbClick && isTap())
        copy(pressDurationMs = pressDurationMs.coerceAtMost(TAP_PERFORMED_DURATION_MS))
    else this

private fun DumbAction.hasSingleFinger(): Boolean =
    this !is DumbAction.DumbGesture || fingers.size == 1

private fun DumbAction.getDurationMs(): Long =
    when (this) {
        is DumbAction.DumbClick -> pressDurationMs
        is DumbAction.DumbGesture -> getDurationMs()
        is DumbAction.DumbPause -> 0L
    }

/** Far enough in the past for the first touch not to be a quick one. */
private const val NO_TIME = -100_000L

/** Two frames: one for the application to request the change, the other for the system to apply it. */
private const val OVERLAY_UPDATE_MIN_DELAY_MS = 32L
private const val OVERLAY_UPDATE_DELAY_STEP_MS = 32L
private const val OVERLAY_UPDATE_MAX_DELAY_MS = 256L
private const val ATTEMPTS_MAX_COUNT = 6

/** Same as the Android double tap timeout. */
private const val QUICK_TOUCH_MAX_GAP_MS = 300L
private const val QUICK_TOUCH_PERFORMED_COUNT = 2

private const val TAP_MAX_DURATION_MS = 200L
private const val TAP_PERFORMED_DURATION_MS = 40L

private const val TAG = "RecordedTouchPerformer"
