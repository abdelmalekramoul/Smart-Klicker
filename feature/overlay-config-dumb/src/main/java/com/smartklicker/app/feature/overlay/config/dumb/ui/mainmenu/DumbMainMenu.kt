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

import android.content.Context
import android.view.KeyEvent

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.withResumed

import com.smartklicker.app.core.base.isStopScenarioKey
import com.smartklicker.app.core.common.designsystem.components.overlay.OverlayMenuButton
import com.smartklicker.app.core.common.designsystem.components.overlay.OverlayMenuButtonColumn
import com.smartklicker.app.core.common.designsystem.components.overlay.OverlayMenuSurface
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.common.navigation.navigator.getTutorialNavigator
import com.smartklicker.app.core.common.overlays.LocalOverlayMenuWindow
import com.smartklicker.app.core.common.overlays.OverlayMenuWindow
import com.smartklicker.app.core.common.overlays.composable.OverlayKeyEventHandler
import com.smartklicker.app.core.common.overlays.composable.OverlayMenuMoveButton
import com.smartklicker.app.core.common.overlays.navigation.MenuDestination
import com.smartklicker.app.core.common.overlays.navigation.OverlayBackStack
import com.smartklicker.app.core.common.tutorial.domain.model.Tip
import com.smartklicker.app.core.ui.navigation.AlertDialogButton
import com.smartklicker.app.core.ui.navigation.AlertDialogDestination
import com.smartklicker.app.feature.overlay.config.dumb.R
import com.smartklicker.app.feature.overlay.config.dumb.ui.brief.DumbScenarioBriefDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.recorder.DumbScenarioRecorderDestination
import com.smartklicker.app.feature.overlay.config.dumb.ui.scenario.DumbScenarioDestination

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * The menu displayed once a dumb scenario is started. It allows the user to play the scenario, as well as editing it.
 *
 * The overlay windows are not restored after a process death, holding [onStopClicked] in the destination is safe.
 */
internal class DumbMainMenuDestination(val onStopClicked: () -> Unit) : MenuDestination {
    override val menuPositionKey: String = "DumbMainMenu"
    override val usesLegacyMenuPosition: Boolean = true
}

@Composable
internal fun DumbMainMenuScreen(
    backStack: OverlayBackStack,
    onStopClicked: () -> Unit,
    viewModel: DumbMainMenuModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    OverlayKeyEventHandler { event ->
        event.action == KeyEvent.ACTION_DOWN && event.isStopScenarioKey() && viewModel.stopScenarioPlay()
    }

    DumbMainMenu(
        uiState = uiState ?: DumbMainMenuUiState(isPlaying = false, isPlayButtonEnabled = false),
        onPlayPauseClicked = dropUnlessResumed { onPlayPauseClicked(context, lifecycleOwner, backStack, viewModel) },
        onStopClicked = dropUnlessResumed { onStopClicked() },
        onRecordClicked = dropUnlessResumed { recordScenario(backStack, viewModel) },
        onShowActionsClicked = dropUnlessResumed { showScenarioBrief(backStack, viewModel) },
        onConfigClicked = dropUnlessResumed { showScenarioConfig(backStack, viewModel) },
    )
}

private fun onPlayPauseClicked(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    backStack: OverlayBackStack,
    viewModel: DumbMainMenuModel,
) {
    if (viewModel.shouldShowStopVolumeDownTutorialDialog()) {
        context.getTutorialNavigator().pushTip(backStack, Tip.STOP_WITH_VOLUME_DOWN) {
            // The window of the tip would receive the first clicks: until its exit animation is completed, then until
            // the system has removed it
            lifecycleOwner.lifecycleScope.launch {
                lifecycleOwner.withResumed {}
                delay(WINDOW_REMOVAL_DELAY_MS.milliseconds)
                lifecycleOwner.withResumed { viewModel.toggleScenarioPlay() }
            }
        }
        return
    }

    viewModel.toggleScenarioPlay()
}

private fun recordScenario(backStack: OverlayBackStack, viewModel: DumbMainMenuModel) {
    fun startRecording(replaceActions: Boolean) {
        viewModel.startScenarioEdition {
            backStack.push(DumbScenarioRecorderDestination(replaceActions, onConfigSaved = viewModel::saveScenarioChanges))
        }
    }

    if (!viewModel.hasActions()) {
        startRecording(replaceActions = true)
        return
    }

    backStack.push(
        AlertDialogDestination(
            title = R.string.dialog_overlay_title_touch_recorder,
            message = R.string.message_touch_recorder_existing_actions,
            confirmButton = AlertDialogButton(R.string.button_text_touch_recorder_add) {
                startRecording(replaceActions = false)
            },
            dismissButton = AlertDialogButton(R.string.button_text_touch_recorder_replace) {
                startRecording(replaceActions = true)
            },
            onBack = {},
        )
    )
}

private fun showScenarioBrief(backStack: OverlayBackStack, viewModel: DumbMainMenuModel) {
    viewModel.startScenarioEdition {
        backStack.push(DumbScenarioBriefDestination(onConfigSaved = viewModel::saveScenarioChanges))
    }
}

private fun showScenarioConfig(backStack: OverlayBackStack, viewModel: DumbMainMenuModel) {
    viewModel.startScenarioEdition {
        backStack.push(
            DumbScenarioDestination(
                onConfigSaved = viewModel::saveScenarioChanges,
                onConfigDiscarded = viewModel::cancelScenarioChanges,
            )
        )
    }
}

@OptIn(ExperimentalAnimationGraphicsApi::class)
@Composable
internal fun DumbMainMenu(
    uiState: DumbMainMenuUiState,
    onPlayPauseClicked: () -> Unit,
    onStopClicked: () -> Unit,
    onRecordClicked: () -> Unit,
    onShowActionsClicked: () -> Unit,
    onConfigClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayMenuSurface(modifier = modifier) {
        OverlayMenuButtonColumn {
            OverlayMenuButton(
                painter = rememberAnimatedVectorPainter(
                    animatedImageVector = AnimatedImageVector.animatedVectorResource(R.drawable.anim_play_pause),
                    atEnd = uiState.isPlaying,
                ),
                contentDescription = stringResource(R.string.content_desc_play_pause_scenario),
                onClick = onPlayPauseClicked,
                enabled = uiState.isPlayButtonEnabled,
            )

            // Lookahead aware: the menu window is resized once, to the biggest size, instead of on each frame
            AnimatedVisibility(
                visible = !uiState.isPlaying,
                enter = expandVertically(tween(RESIZE_DURATION_MS)) + fadeIn(tween(RESIZE_DURATION_MS)),
                exit = shrinkVertically(tween(RESIZE_DURATION_MS)) + fadeOut(tween(RESIZE_DURATION_MS)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    OverlayMenuButton(
                        icon = R.drawable.ic_stop,
                        contentDescription = stringResource(R.string.content_desc_stop_clicker),
                        onClick = onStopClicked,
                    )
                    OverlayMenuButton(
                        icon = R.drawable.ic_record_touches,
                        contentDescription = stringResource(R.string.content_desc_record_touches),
                        onClick = onRecordClicked,
                    )
                    OverlayMenuButton(
                        icon = R.drawable.ic_show_path,
                        contentDescription = stringResource(R.string.content_desc_show_actions),
                        onClick = onShowActionsClicked,
                    )
                    OverlayMenuButton(
                        icon = R.drawable.ds_ic_settings_filled,
                        contentDescription = stringResource(R.string.content_desc_open_action_list),
                        onClick = onConfigClicked,
                    )
                }
            }

            OverlayMenuMoveButton(
                icon = R.drawable.ds_ic_move,
                contentDescription = stringResource(R.string.content_desc_move_menu),
            )
        }
    }
}

@ComponentPreviews
@Composable
private fun DumbMainMenuPreview() {
    val previewWindow = object : OverlayMenuWindow {
        override fun moveBy(dx: Int, dy: Int) = Unit
        override val isPositionLocked: Boolean = false
    }

    SmartKlickerTheme(dynamicColor = false) {
        CompositionLocalProvider(LocalOverlayMenuWindow provides previewWindow) {
            Row {
                DumbMainMenu(
                    uiState = DumbMainMenuUiState(isPlaying = false, isPlayButtonEnabled = true),
                    onPlayPauseClicked = {},
                    onStopClicked = {},
                    onRecordClicked = {},
                    onShowActionsClicked = {},
                    onConfigClicked = {},
                )

                Spacer(Modifier.width(10.dp))

                DumbMainMenu(
                    uiState = DumbMainMenuUiState(isPlaying = true, isPlayButtonEnabled = true),
                    onPlayPauseClicked = {},
                    onStopClicked = {},
                    onRecordClicked = {},
                    onShowActionsClicked = {},
                    onConfigClicked = {},
                )
            }
        }
    }
}

/** Time given to the system to remove a closed window from the ones receiving the clicks, on a slow device. */
private const val WINDOW_REMOVAL_DELAY_MS = 300L
/** Same as the default LayoutTransition duration, used by the View based menus. */
private const val RESIZE_DURATION_MS = 300
