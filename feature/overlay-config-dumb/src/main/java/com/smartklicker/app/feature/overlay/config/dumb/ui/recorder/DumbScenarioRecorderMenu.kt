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

import android.os.SystemClock
import android.text.format.DateUtils
import android.view.KeyEvent

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel

import com.smartklicker.app.core.base.isStopScenarioKey
import com.smartklicker.app.core.common.designsystem.components.overlay.OverlayMenuButton
import com.smartklicker.app.core.common.designsystem.components.overlay.OverlayMenuButtonColumn
import com.smartklicker.app.core.common.designsystem.components.overlay.OverlayMenuSurface
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.common.overlays.LocalOverlayMenuWindow
import com.smartklicker.app.core.common.overlays.OverlayMenuWindow
import com.smartklicker.app.core.common.overlays.composable.OverlayKeyEventHandler
import com.smartklicker.app.core.common.overlays.composable.OverlayMenuMoveButton
import com.smartklicker.app.core.common.overlays.navigation.MenuDestination
import com.smartklicker.app.core.common.overlays.navigation.OverlayBackStack
import com.smartklicker.app.core.ui.composable.gesture.TouchRecorderScreenOverlay
import com.smartklicker.app.feature.overlay.config.dumb.R

import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Records everything the user does on the screen until it is stopped, and turns it into the actions of the edited dumb
 * scenario. The dumb scenario edition must be started before pushing it.
 *
 * The overlay windows are not restored after a process death, holding [onConfigSaved] in the destination is safe.
 *
 * @param replaceActions true to replace the actions of the scenario by the recording, false to add it after them.
 * @param onConfigSaved called once the recording is stopped: the edition must be saved.
 */
internal class DumbScenarioRecorderDestination(
    val replaceActions: Boolean,
    val onConfigSaved: () -> Unit,
) : MenuDestination {
    override val menuPositionKey: String = "DumbScenarioRecorder"
}

@Composable
internal fun DumbScenarioRecorderScreen(
    backStack: OverlayBackStack,
    destination: DumbScenarioRecorderDestination,
    viewModel: DumbScenarioRecorderViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val stopRecording = dropUnlessResumed {
        viewModel.saveRecording(context, destination.replaceActions)
        backStack.popUpTo(inclusive = true) { it === destination }
        destination.onConfigSaved()
    }

    OverlayKeyEventHandler { event ->
        val isStopKeyPress = event.action == KeyEvent.ACTION_DOWN && event.isStopScenarioKey()
        if (isStopKeyPress) stopRecording()
        isStopKeyPress
    }

    DumbScenarioRecorderMenu(
        touchCount = uiState.touchCount,
        elapsedTimeSeconds = rememberElapsedTimeSeconds(),
        onStopClicked = stopRecording,
    )

    TouchRecorderScreenOverlay(
        passThrough = viewModel.overlayPassThrough,
        message = stringResource(
            if (uiState.disturbedTouchCount == 0) R.string.overlay_instructions_touch_recorder
            else R.string.overlay_warning_touch_recorder_too_fast
        ),
        isMessageVisible = rememberIsMessageVisible(uiState.disturbedTouchCount),
        onFingerPressed = viewModel::onFingerPressed,
        onTouchEnded = { touches, pressTimeMs, endTimeMs ->
            viewModel.onTouchEnded(context, touches, pressTimeMs, endTimeMs)
        },
        onTouchThroughOverlay = { isInjected, pressTimeMs ->
            viewModel.onTouchThroughOverlay(context, isInjected, pressTimeMs)
        },
        onInjectedTouchCaught = viewModel::onInjectedTouchCaught,
    )
}

/** @return the time since the start of the recording. */
@Composable
private fun rememberElapsedTimeSeconds(): Long {
    val startMs = rememberSaveable { SystemClock.elapsedRealtime() }
    var elapsedSeconds by remember { mutableLongStateOf(0L) }

    LaunchedEffect(startMs) {
        while (true) {
            val elapsedMs = SystemClock.elapsedRealtime() - startMs
            elapsedSeconds = elapsedMs / DateUtils.SECOND_IN_MILLIS
            delay((DateUtils.SECOND_IN_MILLIS - elapsedMs % DateUtils.SECOND_IN_MILLIS).milliseconds)
        }
    }

    return elapsedSeconds
}

/** @return true for a few seconds: at first for the instructions, then for the warning of each quick touch. */
@Composable
private fun rememberIsMessageVisible(disturbedTouchCount: Int): Boolean {
    var isVisible by remember { mutableStateOf(true) }
    LaunchedEffect(disturbedTouchCount) {
        isVisible = true
        delay(MESSAGE_DURATION)
        isVisible = false
    }

    return isVisible
}

@Composable
internal fun DumbScenarioRecorderMenu(
    touchCount: Int,
    elapsedTimeSeconds: Long,
    onStopClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OverlayMenuSurface(modifier = modifier) {
        OverlayMenuButtonColumn {
            RecordingState(touchCount, elapsedTimeSeconds)
            OverlayMenuButton(
                icon = R.drawable.ic_stop,
                contentDescription = stringResource(R.string.content_desc_stop_touch_recording),
                onClick = onStopClicked,
            )
            OverlayMenuMoveButton(
                icon = R.drawable.ds_ic_move,
                contentDescription = stringResource(R.string.content_desc_move_menu),
            )
        }
    }
}

@Composable
private fun RecordingState(touchCount: Int, elapsedTimeSeconds: Long) {
    val touchCountDescription = stringResource(R.string.content_desc_recorded_touches, touchCount)
    val textStyle = SmartKlickerTheme.overlay.text.copy(fontSize = 11.sp, textAlign = TextAlign.Center)

    // The width is fixed: the menu window must not be resized while the texts are changing
    Column(
        modifier = Modifier
            .width(SmartKlickerTheme.dimensions.overlayMenuButtonSize)
            .clearAndSetSemantics { contentDescription = touchCountDescription },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_recording),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
        Text(text = DateUtils.formatElapsedTime(elapsedTimeSeconds), style = textStyle, maxLines = 1)
        Text(text = touchCount.toString(), style = textStyle, maxLines = 1)
    }
}

@ComponentPreviews
@Composable
private fun DumbScenarioRecorderMenuPreview() {
    val previewWindow = object : OverlayMenuWindow {
        override fun moveBy(dx: Int, dy: Int) = Unit
        override val isPositionLocked: Boolean = false
    }

    SmartKlickerTheme(dynamicColor = false) {
        CompositionLocalProvider(LocalOverlayMenuWindow provides previewWindow) {
            DumbScenarioRecorderMenu(touchCount = 42, elapsedTimeSeconds = 83, onStopClicked = {})
        }
    }
}

private val MESSAGE_DURATION = 5.seconds
