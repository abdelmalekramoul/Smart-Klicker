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
package com.smartklicker.app.core.common.overlays.internal.window.menu

import android.app.Activity
import android.graphics.Point
import android.graphics.Region
import android.os.Build
import android.os.Looper
import android.view.View
import android.view.ViewTreeObserver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** The regions are only implemented by the native graphics of Robolectric. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WindowTouchableRegionTests {

    @Test
    @Config(sdk = [Build.VERSION_CODES.TIRAMISU])
    fun `holes are not touchable, everything else is`() {
        val root = addWindow()
        val touchableRegion = WindowTouchableRegion.create(root)!!
        assertTrue(WindowTouchableRegion.isSupported)

        touchableRegion.setHoles(setOf(Point(100, 200), Point(101, 300)))
        root.surfaceTouchableRegion()!!.assertHasOnlyHoles(root, Point(100, 200), Point(101, 300))

        touchableRegion.setHoles(emptySet())
        root.surfaceTouchableRegion()!!.assertHasOnlyHoles(root)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.O, Build.VERSION_CODES.Q, Build.VERSION_CODES.R])
    fun `before Android 12, holes are not touchable, everything else is`() {
        val root = addWindow()
        val touchableRegion = WindowTouchableRegion.create(root)!!
        assertTrue(WindowTouchableRegion.isSupported)
        assertNull("The whole window is touchable by default", root.computeTouchableRegion())

        touchableRegion.setHoles(setOf(Point(100, 200)))
        assertTrue("The system must be notified", root.isLayoutRequested)
        root.computeTouchableRegion()!!.assertHasOnlyHoles(root, Point(100, 200))
        shadowOf(Looper.getMainLooper()).idle()

        touchableRegion.setHoles(emptySet())
        assertTrue(root.isLayoutRequested)
        assertNull(root.computeTouchableRegion())
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S_V2])
    fun `holes are not supported on Android 12`() {
        assertFalse(WindowTouchableRegion.isSupported)
        assertNull(WindowTouchableRegion.create(addWindow()))
    }

    private fun addWindow(): View {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().visible().get()
        shadowOf(Looper.getMainLooper()).idle()
        return activity.window.decorView
    }

    private fun Region.assertHasOnlyHoles(root: View, vararg holes: Point) {
        holes.forEach { hole ->
            for (dx in -2..2) for (dy in -2..2) {
                val isInHole = dx in -1..1 && dy in -1..1
                assertEquals("Position $dx, $dy of the hole", !isInHole, contains(hole.x + dx, hole.y + dy))
            }
        }

        // The window can be rotated before the region is updated
        val size = maxOf(root.width, root.height)
        assertTrue(contains(0, 0))
        assertTrue(contains(size - 1, size - 1))
        assertEquals(holes.isEmpty(), isRect)
    }

    private fun View.surfaceTouchableRegion(): Region? {
        val surfaceControl = rootSurfaceControl
        assertNotNull(surfaceControl)
        return ReflectionHelpers.getField(surfaceControl, "mTouchableRegion")
    }

    /** What the system asks for each time the window is laid out. */
    private fun View.computeTouchableRegion(): Region? {
        val insetsInfoClass = Class.forName("android.view.ViewTreeObserver\$InternalInsetsInfo")
        val insetsInfo = ReflectionHelpers.newInstance(insetsInfoClass)
        ReflectionHelpers.callInstanceMethod<Unit>(
            ViewTreeObserver::class.java, viewTreeObserver, "dispatchOnComputeInternalInsets",
            ClassParameter(insetsInfoClass, insetsInfo),
        )

        val touchableInsets = ReflectionHelpers.getField<Int>(insetsInfo, "mTouchableInsets")
        if (touchableInsets != ReflectionHelpers.getStaticField<Int>(insetsInfoClass, "TOUCHABLE_INSETS_REGION")) return null
        return ReflectionHelpers.getField(insetsInfo, "touchableRegion")
    }
}
