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
import android.os.SystemClock
import android.util.Log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.smartklicker.app.core.common.overlays.composable.ScreenOverlayTouchability
import com.smartklicker.app.core.common.overlays.di.OverlayViewModel
import com.smartklicker.app.core.dumb.domain.model.DumbAction
import com.smartklicker.app.core.dumb.engine.DumbActionExecutor
import com.smartklicker.app.core.ui.model.RecordedTouch
import com.smartklicker.app.feature.overlay.config.dumb.domain.DumbEditionRepository
import com.smartklicker.app.feature.overlay.config.dumb.domain.getPauseDurationMsBetween

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

import javax.inject.Inject

/** View model for the [DumbScenarioRecorderMenu]. */
@OverlayViewModel
internal class DumbScenarioRecorderViewModel @Inject constructor(
    private val dumbEditionRepository: DumbEditionRepository,
    dumbActionExecutor: DumbActionExecutor,
) : ViewModel() {

    /** Whether the overlay catches the touches of the user, or lets a recorded one reach the application below. */
    val overlayTouchability: ScreenOverlayTouchability = ScreenOverlayTouchability()

    private val touchPerformer = RecordedTouchPerformer(
        scope = viewModelScope,
        execute = dumbActionExecutor::executeRecordedAction,
        setOverlayTouchable = { isTouchable -> overlayTouchability.isTouchable = isTouchable },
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

    fun onTouchStarted() {
        touchPerformer.onUserTouchStarted()
    }

    /**
     * @param context the Android Context, for the default names of the actions.
     * @param touches what the user did, from the first finger pressed to the last one lifted.
     */
    fun onTouchEnded(context: Context, touches: List<RecordedTouch>) {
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
        touchPerformer.onUserTouchEnded(
            newActions.filterNot { it.touch.isPerformedBySystem }.map { it.action }
        )
    }

    fun onTouchThroughOverlay(isInjected: Boolean) {
        touchPerformer.onTouchThroughOverlay(isInjected)
    }

    fun onInjectedTouchCaught(): Boolean =
        touchPerformer.onInjectedTouchCaught()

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

private data class RecordedAction(val touch: RecordedTouch, val action: DumbAction)

/** Tag for logs. */
private const val TAG = "DumbScenarioRecorderViewModel"
