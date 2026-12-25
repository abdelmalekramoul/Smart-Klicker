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
package com.smartklicker.app.core.common.overlays.composable

import android.graphics.Point
import android.view.MotionEvent

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.smartklicker.app.core.common.overlays.LocalOverlayMenuWindow

import com.smartklicker.app.core.common.overlays.internal.keyevent.LocalOverlayKeyEventHandlers
import com.smartklicker.app.core.common.overlays.internal.window.menu.LocalScreenOverlayWindow
import com.smartklicker.app.core.common.overlays.internal.window.menu.ScreenOverlayLayer
import com.smartklicker.app.core.common.overlays.internal.window.menu.ScreenOverlayTouchListener
import com.smartklicker.app.core.common.overlays.internal.window.menu.WindowTouchableRegion
import com.smartklicker.app.core.common.overlays.internal.window.menu.rememberMenuVisibilityAlpha

/**
 * Displays [content] fullscreen, below the menu window: the menu stays usable over it, and the rest of the screen
 * touches are given to [content].
 *
 * Only usable in the content of a MenuDestination. The content is part of the composition of the menu: it shares its
 * state, ViewModels, lifecycle and saved state, and is shown and hidden with the menu, following its animations.
 * Positions in it are screen positions.
 *
 * As for the View based menus, [content] is not composed in the menu window: a state declared in it is lost when the
 * menu is hidden. Hoist the state worth keeping in the menu composable.
 *
 * @param visible false to hide the content immediately, letting the touches reach the application below.
 * @param passThrough allows to let some touches reach the application below while still displaying the content.
 * @param onTouchEvent receives all the touch events of the screen instead of [content], as they are measured by the touch
 *                     screen: they are neither filtered, grouped by frame nor resampled.
 * @param onOutsideTouch called when a finger touches the application below because the [passThrough] lets it do so, with
 *                       the event of the first finger. Android hides the position of the finger, but not its tool type
 *                       nor its time.
 */
@Composable
fun ScreenOverlay(
    visible: Boolean = true,
    passThrough: ScreenOverlayPassThrough? = null,
    onTouchEvent: ((MotionEvent) -> Unit)? = null,
    onOutsideTouch: (MotionEvent) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val window = LocalScreenOverlayWindow.current
    val parentContext = rememberCompositionContext()
    val alpha = rememberMenuVisibilityAlpha()

    // The Android composition locals of the layer view replace the ones of the entry: give them back
    val entryLocals = arrayOf<ProvidedValue<*>>(
        LocalLifecycleOwner provides LocalLifecycleOwner.current,
        LocalViewModelStoreOwner provides checkNotNull(LocalViewModelStoreOwner.current),
        LocalOnBackPressedDispatcherOwner provides checkNotNull(LocalOnBackPressedDispatcherOwner.current),
        LocalSaveableStateRegistry provides LocalSaveableStateRegistry.current,
        LocalOverlayKeyEventHandlers provides LocalOverlayKeyEventHandlers.current,
        LocalOverlayMenuWindow provides LocalOverlayMenuWindow.current,
    )
    val currentEntryLocals by rememberUpdatedState(entryLocals)
    val currentContent by rememberUpdatedState(content)
    val currentVisible by rememberUpdatedState(visible)
    val currentOnTouchEvent by rememberUpdatedState(onTouchEvent)
    val currentOnOutsideTouch by rememberUpdatedState(onOutsideTouch)
    val currentAlpha by rememberUpdatedState(alpha)

    val layerHolder = remember { arrayOfNulls<ScreenOverlayLayer>(1) }
    DisposableEffect(window, parentContext, passThrough) {
        val layer = window.addLayer(
            parent = parentContext,
            touchListener = object : ScreenOverlayTouchListener {
                override fun onTouchEvent(event: MotionEvent): Boolean {
                    val listener = currentOnTouchEvent ?: return false
                    listener(event)
                    return true
                }

                override fun onOutsideTouch(event: MotionEvent) {
                    currentOnOutsideTouch(event)
                }
            },
        ) {
            CompositionLocalProvider(*currentEntryLocals) {
                Box(modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = currentAlpha.value }) {
                    currentContent()
                }
            }
        }
        passThrough?.onChanged = { positions -> layer?.setPassThroughPositions(positions) }
        layer?.setPassThroughPositions(passThrough?.positions)
        layer?.setVisible(currentVisible)
        layerHolder[0] = layer

        onDispose {
            layerHolder[0] = null
            passThrough?.onChanged = null
            layer?.let(window::removeLayer)
        }
    }
    SideEffect {
        layerHolder[0]?.setVisible(visible)
    }
}

/**
 * Lets the fingers pressed at some positions of a [ScreenOverlay] reach the application below it.
 *
 * Not a composition state: a change is requested to the system immediately instead of waiting for the next composition.
 * The system still needs a few frames to apply it.
 */
@Stable
class ScreenOverlayPassThrough {

    internal var onChanged: ((positions: Set<Point>) -> Unit)? = null

    /**
     * False if this version of Android can't let a finger go through a part of a window: all of them do, wherever they
     * are pressed, as long as there are some [positions].
     */
    val isPrecise: Boolean = WindowTouchableRegion.isSupported

    /**
     * The positions on the screen, to the nearest pixel. Only the press of the finger matters: a finger pressed on the
     * overlay stays on it, and one pressed on the application is always for the application. Must only be changed from
     * the main thread.
     */
    var positions: Set<Point> = emptySet()
        set(value) {
            if (field == value) return
            field = value
            onChanged?.invoke(value)
        }
}
