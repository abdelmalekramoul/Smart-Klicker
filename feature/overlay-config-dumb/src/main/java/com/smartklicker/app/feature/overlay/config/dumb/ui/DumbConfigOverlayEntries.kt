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
package com.smartklicker.app.feature.overlay.config.dumb.ui

import com.smartklicker.app.core.common.overlays.navigation.OverlayBackStack
import com.smartklicker.app.core.common.overlays.navigation.OverlayEntries
import com.smartklicker.app.core.common.overlays.navigation.OverlayEntriesBuilder
import com.smartklicker.app.core.common.overlays.navigation.entry
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.click.DumbClickDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.click.DumbClickScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.click.position.DumbClickPositionSelectorDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.click.position.DumbClickPositionSelectorScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.copy.DumbActionCopyDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.copy.DumbActionCopyScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.gesture.DumbGestureDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.gesture.DumbGestureScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.gesture.editor.DumbGestureEditorDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.gesture.editor.DumbGestureEditorScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.pause.DumbPauseDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.pause.DumbPauseScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.selection.DumbActionTypeSelectionDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.actions.selection.DumbActionTypeSelectionScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.brief.DumbScenarioBriefDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.brief.DumbScenarioBriefScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.mainmenu.DumbMainMenuDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.mainmenu.DumbMainMenuScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.recorder.DumbScenarioRecorderDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.recorder.DumbScenarioRecorderScreen
import com.smartklicker.app.feature.overlay.config.dumb.ui.scenario.DumbScenarioDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.scenario.DumbScenarioScreen

import javax.inject.Inject

/** The UI of the overlay destinations of the dumb scenario configuration. */
internal class DumbConfigOverlayEntries @Inject constructor(
    private val backStack: OverlayBackStack,
) : OverlayEntries {

    override fun OverlayEntriesBuilder.register() {
        entry<DumbMainMenuDestination> { destination ->
            DumbMainMenuScreen(backStack = backStack, onStopClicked = destination.onStopClicked)
        }
        entry<DumbScenarioBriefDestination> { destination ->
            DumbScenarioBriefScreen(backStack = backStack, destination = destination)
        }
        entry<DumbScenarioRecorderDestination> { destination ->
            DumbScenarioRecorderScreen(backStack = backStack, destination = destination)
        }
        entry<DumbScenarioDestination> { destination ->
            DumbScenarioScreen(backStack = backStack, destination = destination)
        }
        entry<DumbClickDestination> { destination ->
            DumbClickScreen(backStack = backStack, destination = destination)
        }
        entry<DumbClickPositionSelectorDestination> { destination ->
            DumbClickPositionSelectorScreen(backStack = backStack, destination = destination)
        }
        entry<DumbGestureDestination> { destination ->
            DumbGestureScreen(backStack = backStack, destination = destination)
        }
        entry<DumbGestureEditorDestination> { destination ->
            DumbGestureEditorScreen(backStack = backStack, destination = destination)
        }
        entry<DumbPauseDestination> { destination ->
            DumbPauseScreen(backStack = backStack, destination = destination)
        }
        entry<DumbActionCopyDestination> { destination ->
            DumbActionCopyScreen(backStack = backStack, destination = destination)
        }
        entry<DumbActionTypeSelectionDestination> { destination ->
            DumbActionTypeSelectionScreen(backStack = backStack, destination = destination)
        }
    }
}
