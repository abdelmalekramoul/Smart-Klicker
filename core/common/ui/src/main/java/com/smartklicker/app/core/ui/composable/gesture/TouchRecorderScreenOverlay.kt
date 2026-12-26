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
package com.smartklicker.app.core.ui.composable.gesture

import android.content.Context
import android.graphics.Insets
import android.graphics.PointF
import android.os.Build
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager

import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.common.overlays.composable.ScreenOverlay
import com.smartklicker.app.core.common.overlays.composable.ScreenOverlayPassThrough
import com.smartklicker.app.core.ui.internal.gesture.TouchRecorder
import com.smartklicker.app.core.ui.model.RecordedTouch

/**
 * Records all the touches of the user on the screen, for as long as it is composed. As for [ScreenOverlay], it is
 * displayed fullscreen below the menu: the touches on the menu are not recorded. The screen borders are highlighted,
 * and the path of the fingers is drawn.
 *
 * Android gives a touch to a single window: the application below doesn't receive the recorded ones. The caller can
 * inject them again on the application, using [passThrough] for the time needed for the injected fingers to go through
 * this overlay.
 *
 * Only usable in the content of a MenuDestination.
 *
 * @param passThrough allows to let some touches reach the application below. They are not recorded.
 * @param message displayed at the top of the screen while [isMessageVisible] is true.
 * @param onFingerPressed called when the user puts a finger on the screen, with its screen position and its time.
 * @param onTouchEnded called when the user has lifted all fingers, with what was recorded. Usually a single touch, and
 *                     nothing if it was cancelled by the system. Its positions are screen positions. The times are the
 *                     ones of the first press and of the last release.
 * @param onTouchThroughOverlay called when [passThrough] has let a first finger reach the application below, with
 *                              the time of its press. isInjected is false if it is a finger of the user.
 * @param onInjectedTouchCaught called when an injected finger is caught by this overlay. Return true to ignore it,
 *                              false to record it as a touch of the user.
 */
@Composable
fun TouchRecorderScreenOverlay(
    passThrough: ScreenOverlayPassThrough,
    message: String,
    isMessageVisible: Boolean,
    onFingerPressed: (position: PointF, isFirst: Boolean, pressTimeMs: Long) -> Unit,
    onTouchEnded: (touches: List<RecordedTouch>, pressTimeMs: Long, endTimeMs: Long) -> Unit,
    onTouchThroughOverlay: (isInjected: Boolean, pressTimeMs: Long) -> Unit,
    onInjectedTouchCaught: () -> Boolean,
) {
    // The content of the ScreenOverlay is lost when the menu is hidden: the states are hoisted here
    val context = LocalContext.current
    val density = LocalDensity.current
    val recorder = remember(context, density) {
        TouchRecorder(
            touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
            tolerancePx = with(density) { POSITION_TOLERANCE.toPx() },
        )
    }
    val fingerPaths = remember { FingerPaths() }
    var isTouchIgnored by remember { mutableStateOf(false) }

    ScreenOverlay(
        passThrough = passThrough,
        onTouchEvent = { event ->
            val isFirstFingerPressed = event.actionMasked == MotionEvent.ACTION_DOWN
            if (isFirstFingerPressed) isTouchIgnored = event.isInjected() && onInjectedTouchCaught()

            if (!isTouchIgnored) {
                if (isFirstFingerPressed || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                    val index = event.actionIndex
                    onFingerPressed(PointF(event.getX(index), event.getY(index)), isFirstFingerPressed, event.eventTime)
                }
                fingerPaths.onTouchEvent(event)
                recorder.processEvent(event)?.let { touches -> onTouchEnded(touches, event.downTime, event.eventTime) }
            }
        },
        onOutsideTouch = { event -> onTouchThroughOverlay(event.isInjected(), event.eventTime) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    recorder.screenWidth = size.width
                    recorder.screenHeight = size.height
                    // Before Android 15, a complete swipe was never a back gesture for the system
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                        val systemGestureInsets = context.getSystemGestureInsets()
                        recorder.backGestureLeftEdge = systemGestureInsets.left
                        recorder.backGestureRightEdge = systemGestureInsets.right
                    }
                },
        ) {
            FingerPathsCanvas(fingerPaths)
            RecorderScreenBorder()

            AnimatedVisibility(
                visible = isMessageVisible,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = slideInVertically { height -> -height },
                exit = slideOutVertically { height -> -height },
            ) {
                RecorderInstructions(message)
            }
        }
    }
}

/** The path of the fingers on the screen, until they are all lifted. */
private class FingerPaths {

    private val paths: MutableMap<Int, Path> = mutableMapOf()
    /** The paths are not observable: this is changed with them, and must be read when drawing. */
    private var version: Int by mutableIntStateOf(0)

    fun onTouchEvent(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) paths.clear()

                val index = event.actionIndex
                paths[event.getPointerId(index)] = Path().apply {
                    moveTo(event.getX(index), event.getY(index))
                    // A path with a single point is not drawn
                    lineTo(event.getX(index), event.getY(index))
                }
            }
            MotionEvent.ACTION_MOVE ->
                for (index in 0 until event.pointerCount) {
                    paths[event.getPointerId(index)]?.lineTo(event.getX(index), event.getY(index))
                }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> paths.clear()
        }
        version++
    }

    fun forEach(action: (Path) -> Unit) {
        if (version >= 0) paths.values.forEach(action)
    }
}

@Composable
private fun FingerPathsCanvas(fingerPaths: FingerPaths) {
    val color = SmartKlickerTheme.overlay.gestureRecorder.copy(alpha = FINGER_PATH_ALPHA)

    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = Stroke(width = FINGER_PATH_WIDTH.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fingerPaths.forEach { path -> drawPath(path = path, color = color, style = stroke) }
    }
}

/**
 * Gestures from an accessibility service are injected with an unknown tool type, on every Android version, while real
 * touches always have one (finger, stylus...).
 */
private fun MotionEvent.isInjected(): Boolean =
    pointerCount > 0 && getToolType(0) == MotionEvent.TOOL_TYPE_UNKNOWN

/** The window of the overlay itself doesn't receive any inset. */
@RequiresApi(Build.VERSION_CODES.R)
private fun Context.getSystemGestureInsets(): Insets =
    getSystemService(WindowManager::class.java).maximumWindowMetrics.windowInsets
        .getInsets(WindowInsets.Type.systemGestures())

/** The maximum distance between the finger of the user and the recorded one. */
private val POSITION_TOLERANCE = 3.dp

private val FINGER_PATH_WIDTH = 16.dp
private const val FINGER_PATH_ALPHA = 0.5f
