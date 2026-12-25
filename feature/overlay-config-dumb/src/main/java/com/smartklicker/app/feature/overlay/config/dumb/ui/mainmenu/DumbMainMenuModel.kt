/*
 * Copyright (C) 2026 Kevin Buzeau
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
package com.smartklicker.app.feature.overlay.config.dumb.ui.mainmenu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.smartklicker.app.core.common.overlays.di.OverlayViewModel
import com.smartklicker.app.core.common.tutorial.domain.TutorialRepository
import com.smartklicker.app.core.common.tutorial.domain.model.Tip
import com.smartklicker.app.core.dumb.domain.model.DumbScenario
import com.smartklicker.app.core.dumb.engine.DumbEngine
import com.smartklicker.app.feature.overlay.config.dumb.domain.DumbEditionRepository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import javax.inject.Inject

/** View model for the [DumbMainMenu]. */
@OverlayViewModel
internal class DumbMainMenuModel @Inject constructor(
    private val dumbEditionRepository: DumbEditionRepository,
    private val dumbEngine: DumbEngine,
    tutorialRepository: TutorialRepository,
) : ViewModel() {

    private val dumbScenario: StateFlow<DumbScenario?> = dumbEngine.dumbScenario
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val shouldShowStopWithVolumeDownTip: StateFlow<Boolean> = tutorialRepository
        .shouldShowTip(Tip.STOP_WITH_VOLUME_DOWN)
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** The state of the menu. Null until all values are known. */
    val uiState: StateFlow<DumbMainMenuUiState?> = combine(
        dumbEngine.isRunning,
        dumbEditionRepository.isEditionSynchronized,
        dumbEngine.dumbScenario,
    ) { isPlaying, isSynchronized, scenario ->
        DumbMainMenuUiState(
            isPlaying = isPlaying,
            isPlayButtonEnabled = isSynchronized && scenario?.isValid() == true,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Start/Stop the dumb scenario. */
    fun toggleScenarioPlay() {
        if (dumbEngine.isRunning.value) dumbEngine.stopDumbScenario()
        else dumbEngine.startDumbScenario()
    }

    /** Stop the dumb scenario. Returns true if it was started, false if not. */
    fun stopScenarioPlay(): Boolean {
        if (!dumbEngine.isRunning.value) return false

        dumbEngine.stopDumbScenario()
        return true
    }

    fun shouldShowStopVolumeDownTutorialDialog(): Boolean =
        !dumbEngine.isRunning.value && shouldShowStopWithVolumeDownTip.value

    /** @return true if the scenario already has actions, that a new recording could replace. */
    fun hasActions(): Boolean =
        dumbScenario.value?.dumbActions?.isNotEmpty() == true

    fun startScenarioEdition(onEditionStarted: () -> Unit) {
        val scenarioDbId = dumbScenario.value?.id?.databaseId ?: return

        viewModelScope.launch(Dispatchers.IO) {
            if (dumbEditionRepository.startEdition(scenarioDbId)) {
                withContext(Dispatchers.Main) { onEditionStarted() }
            }
        }
    }

    /** Save the edited scenario in the database. */
    fun saveScenarioChanges() {
        viewModelScope.launch(Dispatchers.IO) {
            dumbEditionRepository.saveEditions()
        }
    }

    /** Cancel all changes made by the user. */
    fun cancelScenarioChanges() {
        dumbEditionRepository.stopEdition()
    }

    override fun onCleared() {
        // The menu is closed with the scenario, an edition still running would block the next scenario start
        cancelScenarioChanges()
    }
}
