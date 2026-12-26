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
import android.os.SystemClock
import android.util.Log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.smartklicker.app.core.common.overlays.composable.ScreenOverlayPassThrough
import com.smartklicker.app.core.common.overlays.di.OverlayViewModel
import com.smartklicker.app.core.dumb.domain.model.DumbAction
import com.smartklicker.app.core.dumb.engine.DumbActionExecutor
import com.smartklicker.app.core.ui.model.RecordedGesture
import com.smartklicker.app.core.ui.model.RecordedTouch
import com.smartklicker.app.feature.overlay.config.dumb.domain.DumbEditionRepository
import com.smartklicker.app.feature.overlay.config.dumb.domain.getPauseDurationMsBetween

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

import javax.inject.Inject
import kotlin.math.roundToInt

/** View model for the [DumbScenarioRecorderMenu]. */
@OverlayViewModel
internal class DumbScenarioRecorderViewModel @Inject constructor(
    private val dumbEditionRepository: DumbEditionRepository,
    dumbActionExecutor: DumbActionExecutor,
) : ViewModel() {

    /** The overlay catches the touches of the user, but must let the recorded ones reach the application below. */
    val overlayPassThrough: ScreenOverlayPassThrough = ScreenOverlayPassThrough()

    private val touchPerformer = RecordedTouchPerformer(
        scope = viewModelScope,
        execute = dumbActionExecutor::executeRecordedAction,
        setOpenPositions = { positions -> overlayPassThrough.positions = positions },
        isOpeningPrecise = overlayPassThrough.isPrecise,
        uptimeMs = SystemClock::uptimeMillis,
    )

    /** The touches recorded so far with the action executing each of them, in order. */
    private val recordedActions: MutableStateFlow<List<RecordedAction>> = MutableStateFlow(emptyList())

    val uiState: StateFlow<DumbScenarioRecorderUiState> = combine(
        recordedActions,
        touchPerformer.disturbedTouchCount,
    ) { actions, disturbedTouchCount ->
        DumbScenarioRecorderUiState(touchCount = actions.size, disturbedTouchCount = disturbedTouchCount)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DumbScenarioRecorderUiState())

    /** @param pressTimeMs when the finger was pressed, in the uptime base. */
    fun onFingerPressed(position: PointF, isFirst: Boolean, pressTimeMs: Long) {
        touchPerformer.onUserFingerPressed(
            // Rounded as in the actions, this is where the finger will be injected
            position = Point(position.x.roundToInt(), position.y.roundToInt()),
            isFirst = isFirst,
            pressTimeMs = pressTimeMs,
        )
    }

    /**
     * @param context the Android Context, for the default names of the actions.
     * @param touches what the user did, from the first finger pressed to the last one lifted. Empty if the touch was
     *                cancelled by the system.
     * @param pressTimeMs when the first finger was pressed, in the uptime base.
     * @param endTimeMs when the last finger was lifted, in the uptime base.
     */
    fun onTouchEnded(context: Context, touches: List<RecordedTouch>, pressTimeMs: Long, endTimeMs: Long) {
        val newActions = addToRecording(
            context = context,
            touches = touches.ifEmpty {
                listOfNotNull(
                    touchPerformer.onUserTouchCancelled()?.let { position -> unknownTap(position, pressTimeMs) }
                )
            },
        )
        touchPerformer.onUserTouchEnded(
            actions = newActions.filterNot { it.touch.isAlreadyPerformed }.map { it.action },
            endTimeMs = endTimeMs,
        )
    }

    /**
     * @param context the Android Context, for the default names of the actions.
     * @param isInjected true if it is a recorded touch being performed, false if it is a touch of the user.
     * @param pressTimeMs when the finger was pressed, in the uptime base.
     */
    fun onTouchThroughOverlay(context: Context, isInjected: Boolean, pressTimeMs: Long) {
        if (isInjected) {
            touchPerformer.onInjectedTouchThroughOverlay(pressTimeMs)
            return
        }

        val position = touchPerformer.onUserTouchThroughOverlay(pressTimeMs) ?: return
        addToRecording(
            context = context,
            touches = listOf(unknownTap(position, pressTimeMs).copy(isAlreadyPerformed = true)),
        )
    }

    fun onInjectedTouchCaught(): Boolean =
        touchPerformer.onInjectedTouchCaught()

    private fun addToRecording(context: Context, touches: List<RecordedTouch>): List<RecordedAction> {
        val newActions = touches.mapNotNull { touch ->
            val action = dumbEditionRepository.dumbActionBuilder.createNewDumbActionFrom(context, touch.gesture)
            if (action.isValid()) {
                RecordedAction(touch, action)
            } else {
                // The scenario can't be played with an invalid action
                Log.w(TAG, "Dropping invalid recorded action $action")
                null
            }
        }

        recordedActions.value += newActions
        return newActions
    }

    /**
     * Write the recording in the edited scenario, with a pause between the touches for as long as the user waited. The
     * scenario is not changed if nothing was recorded.
     *
     * @param context the Android Context, for the default names of the actions.
     * @param replaceActions true to replace the actions of the scenario, false to add the recording after them.
     */
    fun saveRecording(context: Context, replaceActions: Boolean) {
        val recording = recordedActions.value.ifEmpty { return }
        val scenario = dumbEditionRepository.editedDumbScenario.value ?: return

        dumbEditionRepository.updateDumbActions(
            buildList {
                if (!replaceActions) addAll(scenario.dumbActions)

                recording.forEachIndexed { index, (touch, action) ->
                    val pauseDurationMs =
                        if (index == 0) 0L
                        else getPauseDurationMsBetween(recording[index - 1].touch, touch)

                    if (pauseDurationMs > 0L) {
                        add(dumbEditionRepository.dumbActionBuilder.createNewDumbPause(context, pauseDurationMs))
                    }
                    add(action)
                }
            }
        )
    }
}

/** A tap whose end was not received. */
private fun unknownTap(position: Point, pressTimeMs: Long): RecordedTouch =
    RecordedTouch(
        startTimeMs = pressTimeMs,
        gesture = RecordedGesture.Click(PointF(position), UNKNOWN_TAP_DURATION_MS),
    )

private data class RecordedAction(val touch: RecordedTouch, val action: DumbAction)

/** A usual duration for a tap. */
private const val UNKNOWN_TAP_DURATION_MS = 50L

/** Tag for logs. */
private const val TAG = "DumbScenarioRecorderViewModel"
