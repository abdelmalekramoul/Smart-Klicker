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
import android.util.Log

import com.smartklicker.app.core.dumb.domain.model.DumbAction
import com.smartklicker.app.core.dumb.domain.model.DumbGestureFingerMotion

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
 * fingers.
 *
 * For the injected fingers to reach the application, the overlay lets the ones pressed at some positions go through it.
 * The system needs time to apply it, so the positions are opened as soon as the user presses a finger there: it stays on
 * the overlay, and the touch can be performed as soon as it ends. They are closed once the injected finger is on the
 * application, the rest of the gesture belongs to it. Everywhere else, the overlay always catches the touches of the
 * user, whatever is being performed.
 *
 * Android cancels an injected gesture when the user touches the screen. So nothing is injected while the user has a
 * finger on the screen, and a tap interrupted by the user is performed again.
 *
 * Must only be used from the main thread, [scope] included.
 *
 * @param execute executes an action, and returns false if it was interrupted.
 * @param setOpenPositions called with the only screen positions where a finger must go through the overlay.
 * @param isOpeningPrecise false if the whole overlay lets the fingers through as soon as there is an open position.
 * @param uptimeMs the current time.
 */
internal class RecordedTouchPerformer(
    private val scope: CoroutineScope,
    private val execute: suspend (DumbAction) -> Boolean,
    private val setOpenPositions: (Set<Point>) -> Unit,
    private val isOpeningPrecise: Boolean,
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
    /** The action currently opening the overlay or being injected, until the overlay can be closed. */
    private var performedAction: DumbAction? = null
    private var performJob: Job? = null

    private val isUserTouching: MutableStateFlow<Boolean> = MutableStateFlow(false)
    /** Where the fingers of the current touch of the user were pressed. */
    private val userPressPositions: MutableSet<Point> = mutableSetOf()
    private var lastUserPressPosition: Point? = null
    private var userTouchStartMs: Long = 0L
    private var userTouchEndMs: Long = NO_TIME
    /** The number of touches of the user since the start. */
    private var userTouchCount: Int = 0
    /** The number of touches made in a row, each one right after the other. */
    private var quickTouchCount: Int = 0
    /** True if the user was too quick for the application, until all the recorded actions are performed. */
    private var isUserAhead: Boolean = false

    /** The window receiving the finger being injected, null if there is none. */
    private var injectionTarget: CompletableDeferred<InjectionTarget>? = null
    /** The positions where the overlay is open, with the time at which it was requested. */
    private var openPositions: Map<Point, Long> = emptyMap()
    /** When the finger of the current injection was pressed, null if it hasn't reached the application yet. */
    private var injectionPressTimeMs: Long? = null

    /**
     * The user has put a finger on the overlay.
     *
     * @param pressTimeMs when it was pressed, in the base of [uptimeMs]. The event can be received much later.
     */
    fun onUserFingerPressed(position: Point, isFirst: Boolean, pressTimeMs: Long) {
        if (isFirst) {
            onUserTouchStarted(pressTimeMs)
            userPressPositions.clear()
            isUserTouching.value = true
        }

        userPressPositions.add(position)
        lastUserPressPosition = position
        updateOpenPositions()
    }

    /**
     * The user has lifted all fingers.
     *
     * @param actions what the user did. Empty if there is nothing to perform.
     */
    fun onUserTouchEnded(actions: List<DumbAction>) {
        userTouchEndMs = uptimeMs()
        userPressPositions.clear()
        pendingActions.addAll(actions)
        updateOpenPositions()
        isUserTouching.value = false

        if (performJob?.isActive == true) return
        performJob = scope.launch { performPendingActions() }
    }

    /** An injected finger has reached the application below. */
    fun onInjectedTouchThroughOverlay(pressTimeMs: Long) {
        if (injectionPressTimeMs == null) injectionPressTimeMs = pressTimeMs
        injectionTarget?.complete(InjectionTarget.APPLICATION)
    }

    /**
     * A finger of the user has reached the application below, because it was pressed where the overlay is open. Android
     * doesn't tell where, nor what the finger does next. But when the opening is precise, it can only be a quick tap at
     * the same place as the previous one.
     *
     * @return the position of the tap. Null if it can't be known: the touch can't be recorded, and the user is warned.
     */
    fun onUserTouchThroughOverlay(pressTimeMs: Long): Point? {
        onUserTouchStarted(pressTimeMs)
        // Injecting a finger now would cancel this touch for the application
        userTouchEndMs = uptimeMs()
        isUserAhead = true

        val position = lastUserPressPosition.takeIf { isOpeningPrecise }
        if (position == null) {
            Log.w(TAG, "A touch of the user has not been recorded")
            _disturbedTouchCount.value++
        }
        return position
    }

    /**
     * An injected finger has been caught by the overlay.
     *
     * @return true if it is one of ours: it must be ignored.
     */
    fun onInjectedTouchCaught(): Boolean =
        injectionTarget?.complete(InjectionTarget.OVERLAY) != null

    private fun onUserTouchStarted(pressTimeMs: Long) {
        userTouchStartMs = pressTimeMs
        userTouchCount++
        quickTouchCount = if (userTouchStartMs - userTouchEndMs <= QUICK_TOUCH_MAX_GAP_MS) quickTouchCount + 1 else 1
    }

    private suspend fun performPendingActions() {
        var attemptCount = 0

        while (pendingActions.isNotEmpty()) {
            waitForUserIdle()

            val action = pendingActions.first()
            performedAction = action
            updateOpenPositions()
            if (!waitForOpenOverlay(action)) {
                performedAction = null
                updateOpenPositions()
                continue
            }

            attemptCount++
            val result = inject(action)
            if (result == InjectionResult.CAUGHT && attemptCount < ATTEMPTS_MAX_COUNT) {
                // The overlay is still closed, it can only be known by trying
                delay(OVERLAY_UPDATE_RETRY_DELAY_MS.milliseconds)
                if (!isUserTouching.value) continue
            }

            performedAction = null
            if (result == InjectionResult.INTERRUPTED) isUserAhead = true
            if (result == InjectionResult.DONE || attemptCount >= ATTEMPTS_MAX_COUNT) {
                if (result != InjectionResult.DONE) Log.w(TAG, "Can't perform the recorded action, skipping it")
                pendingActions.removeFirst()
                attemptCount = 0
            }
            updateOpenPositions()
        }

        isUserAhead = false
    }

    /**
     * Wait for the user to lift all fingers. Each touch is performed as soon as possible, for the application to see a
     * double tap when there is one. If the user is too quick for that, the application receives everything once the
     * series of touches is over.
     *
     * Without precise opening, only the first two touches of a series are performed immediately: there isn't enough time
     * between two touches to do it without missing the next one.
     */
    private suspend fun waitForUserIdle() {
        while (true) {
            isUserTouching.first { isTouching -> !isTouching }

            val isSeries = isUserAhead || (!isOpeningPrecise && quickTouchCount > QUICK_TOUCH_PERFORMED_COUNT)
            val idleDurationMs = if (isSeries) QUICK_TOUCH_MAX_GAP_MS else 0L
            val remainingMs = userTouchEndMs + idleDurationMs - uptimeMs()
            if (remainingMs <= 0L) return
            delay(remainingMs.milliseconds)
        }
    }

    /** @return false if the user has touched the screen before the system could apply the change. */
    private suspend fun waitForOpenOverlay(action: DumbAction): Boolean {
        val initialUserTouchCount = userTouchCount
        val openedAtMs = action.getPressPositions().maxOfOrNull { position -> openPositions.getValue(position) } ?: 0L
        val remainingMs = openedAtMs + OVERLAY_UPDATE_DELAY_MS - uptimeMs()
        if (remainingMs > 0L) delay(remainingMs.milliseconds)

        return userTouchCount == initialUserTouchCount
    }

    private suspend fun inject(action: DumbAction): InjectionResult {
        val target = CompletableDeferred<InjectionTarget>()
        injectionTarget = target
        injectionPressTimeMs = null

        val initialUserTouchCount = userTouchCount
        val injectedAction = action.withShortenedTap()
        val requestTimeMs = uptimeMs()

        try {
            return coroutineScope {
                val execution = async { execute(injectedAction) }
                val reachedTarget = select {
                    target.onAwait { it }
                    execution.onAwait { null }
                }

                if (reachedTarget == InjectionTarget.OVERLAY) {
                    Log.d(TAG, "The overlay is still closed")
                    execution.cancel()
                    return@coroutineScope InjectionResult.CAUGHT
                }

                // The next fingers must reach the application too
                if (injectedAction.getPressPositions().size == 1) {
                    performedAction = null
                    updateOpenPositions()
                }

                val isExecuted = execution.await()
                // The system can answer that a gesture was completed, even if a touch of the user has cancelled it
                val endMs = (injectionPressTimeMs ?: requestTimeMs) + injectedAction.getDurationMs()
                val isInterrupted = userTouchCount != initialUserTouchCount
                        && (!isExecuted || userTouchStartMs < endMs)
                if (!isInterrupted) return@coroutineScope InjectionResult.DONE

                Log.d(TAG, "The recorded action has been interrupted by the user")
                // A cancelled tap has no effect. A gesture or a long click may have already had one.
                if (injectedAction.isTap()) return@coroutineScope InjectionResult.INTERRUPTED
                _disturbedTouchCount.value++
                InjectionResult.DONE
            }
        } finally {
            injectionTarget = null
        }
    }

    /**
     * Without precise opening, the overlay is only open for the time needed by an injected finger to go through it: the
     * touches of the user are not recorded meanwhile.
     */
    private fun updateOpenPositions() {
        val positions = buildSet {
            performedAction?.let { action -> addAll(action.getPressPositions()) }
            if (isOpeningPrecise) {
                pendingActions.forEachIndexed { index, action ->
                    // The first one is already on the application
                    val isInjected = index == 0 && injectionTarget?.isCompleted == true
                    if (!isInjected) addAll(action.getPressPositions())
                }
                addAll(userPressPositions)
            }
        }
        if (positions == openPositions.keys) return

        val nowMs = uptimeMs()
        openPositions = positions.associateWith { position -> openPositions[position] ?: nowMs }
        setOpenPositions(positions)
    }

    private enum class InjectionTarget { APPLICATION, OVERLAY }
    private enum class InjectionResult { DONE, INTERRUPTED, CAUGHT }
}

/** Where the fingers are pressed on the screen. */
private fun DumbAction.getPressPositions(): Set<Point> =
    when (this) {
        is DumbAction.DumbClick -> setOf(position)
        is DumbAction.DumbGesture -> fingers.mapNotNullTo(mutableSetOf()) { finger ->
            finger.motions.firstNotNullOfOrNull { motion -> (motion as? DumbGestureFingerMotion.Press)?.position }
        }
        is DumbAction.DumbPause -> emptySet()
    }

/** Longer clicks can be a long click, or be used to choose an intensity. */
private fun DumbAction.isTap(): Boolean =
    this is DumbAction.DumbClick && pressDurationMs <= TAP_MAX_DURATION_MS

/** The shorter a tap is, the less likely it is interrupted by the next one. Its duration doesn't change its effect. */
private fun DumbAction.withShortenedTap(): DumbAction =
    if (this is DumbAction.DumbClick && isTap())
        copy(pressDurationMs = pressDurationMs.coerceAtMost(TAP_PERFORMED_DURATION_MS))
    else this

private fun DumbAction.getDurationMs(): Long =
    when (this) {
        is DumbAction.DumbClick -> pressDurationMs
        is DumbAction.DumbGesture -> getDurationMs()
        is DumbAction.DumbPause -> 0L
    }

/** Far enough in the past for the first touch not to be a quick one. */
private const val NO_TIME = -100_000L

/** Two frames: one for the application to request the change, the other for the system to apply it. */
private const val OVERLAY_UPDATE_DELAY_MS = 32L
/** A slow device can need more time. */
private const val OVERLAY_UPDATE_RETRY_DELAY_MS = 16L
private const val ATTEMPTS_MAX_COUNT = 40

/** Same as the Android double tap timeout. */
private const val QUICK_TOUCH_MAX_GAP_MS = 300L
private const val QUICK_TOUCH_PERFORMED_COUNT = 2

private const val TAP_MAX_DURATION_MS = 200L
private const val TAP_PERFORMED_DURATION_MS = 40L

private const val TAG = "RecordedTouchPerformer"
