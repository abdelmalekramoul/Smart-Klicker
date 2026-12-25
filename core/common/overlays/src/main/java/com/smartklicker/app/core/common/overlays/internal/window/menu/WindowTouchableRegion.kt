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

import android.annotation.SuppressLint
import android.graphics.Point
import android.graphics.Region
import android.os.Build
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver

import androidx.annotation.MainThread
import androidx.annotation.RequiresApi
import androidx.core.graphics.component1
import androidx.core.graphics.component2

import java.lang.reflect.Field
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy

/**
 * The part of a window receiving the touches: all of it, except tiny holes letting a finger pressed there reach the
 * windows below. The other touches are still for the window, which a not touchable one can't do.
 *
 * Create it with [WindowTouchableRegion.create] once the window is added.
 *
 * @param root the root view of the window, which must cover the whole screen.
 */
internal abstract class WindowTouchableRegion protected constructor(private val root: View) {

    /** Center of the holes, in the window. */
    private var holes: Set<Point> = emptySet()

    /** The system needs a few frames to apply the change. */
    @MainThread
    fun setHoles(positions: Set<Point>) {
        if (holes == positions) return

        holes = positions
        onRegionChanged()
    }

    protected abstract fun onRegionChanged()

    /** @return null while the whole window is touchable. */
    protected fun getRegion(): Region? =
        if (holes.isEmpty()) null else getFullRegion().apply {
            holes.forEach { (x, y) ->
                op(x - HOLE_RADIUS_PX, y - HOLE_RADIUS_PX, x + HOLE_RADIUS_PX + 1, y + HOLE_RADIUS_PX + 1,
                    Region.Op.DIFFERENCE)
            }
        }

    /** A square containing the window in both orientations, to not depend on when the display is rotated. */
    protected fun getFullRegion(): Region {
        val screen = root.resources.displayMetrics
        val size = maxOf(root.width, root.height, screen.widthPixels, screen.heightPixels)
        return Region(0, 0, size, size)
    }

    companion object {

        /** False if this version of Android doesn't allow to make holes in a window. */
        val isSupported: Boolean
            get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || InternalInsets.instance != null

        fun create(root: View): WindowTouchableRegion? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return SurfaceTouchableRegion(root)
            return InternalInsets.instance?.let { internalInsets -> InternalInsetsTouchableRegion(root, internalInsets) }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class SurfaceTouchableRegion(private val root: View) : WindowTouchableRegion(root) {

    override fun onRegionChanged() {
        // Resetting it to null is only applied by the system with the next change of a window
        root.rootSurfaceControl?.setTouchableRegion(getRegion() ?: getFullRegion())
    }
}

/** The region is requested by the root view each time the window is laid out. */
private class InternalInsetsTouchableRegion(
    private val root: View,
    private val internalInsets: InternalInsets,
) : WindowTouchableRegion(root) {

    init {
        internalInsets.setOnComputeListener(root.viewTreeObserver, ::getRegion)
    }

    override fun onRegionChanged() {
        root.requestLayout()
    }
}

/**
 * Before Android 13, the only way to define the touchable region of a window is an API which is not in the SDK, used by
 * the keyboards and by the heads-up notifications. Its usage is restricted since Android 12: there is no [instance].
 */
private class InternalInsets private constructor(
    private val listenerClass: Class<*>,
    private val addListener: Method,
    private val setTouchableInsets: Method,
    private val touchableRegion: Field,
) {

    /** @param getTouchableRegion returns null if the whole window is touchable. */
    fun setOnComputeListener(viewTreeObserver: ViewTreeObserver, getTouchableRegion: () -> Region?) {
        val handler = InvocationHandler { proxy, method, args ->
            when (method.name) {
                "equals" -> proxy === args[0]
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "InternalInsetsListener"
                else -> {
                    getTouchableRegion()?.let { region -> setTouchableRegion(insetsInfo = args[0], region) }
                    null
                }
            }
        }

        addListener.invoke(
            viewTreeObserver,
            Proxy.newProxyInstance(listenerClass.classLoader, arrayOf(listenerClass), handler),
        )
    }

    private fun setTouchableRegion(insetsInfo: Any, region: Region) {
        setTouchableInsets.invoke(insetsInfo, TOUCHABLE_INSETS_REGION)
        (touchableRegion.get(insetsInfo) as Region).set(region)
    }

    companion object {

        val instance: InternalInsets? by lazy(LazyThreadSafetyMode.NONE) { create() }

        @SuppressLint("PrivateApi", "SoonBlockedPrivateApi", "BlockedPrivateApi", "DiscouragedPrivateApi")
        private fun create(): InternalInsets? {
            if (Build.VERSION.SDK_INT > Build.VERSION_CODES.R) return null

            return try {
                val listenerClass =
                    Class.forName("android.view.ViewTreeObserver\$OnComputeInternalInsetsListener")
                val insetsInfoClass = Class.forName("android.view.ViewTreeObserver\$InternalInsetsInfo")

                InternalInsets(
                    listenerClass = listenerClass,
                    addListener = ViewTreeObserver::class.java
                        .getMethod("addOnComputeInternalInsetsListener", listenerClass),
                    setTouchableInsets = insetsInfoClass.getMethod("setTouchableInsets", Int::class.javaPrimitiveType),
                    touchableRegion = insetsInfoClass.getField("touchableRegion"),
                )
            } catch (exception: ReflectiveOperationException) {
                Log.w(TAG, "Can't define the touchable region of the windows", exception)
                null
            }
        }
    }
}

/** The holes are 3 pixels wide, for the rounding of the positions. */
private const val HOLE_RADIUS_PX = 1

/** InternalInsetsInfo.TOUCHABLE_INSETS_REGION */
private const val TOUCHABLE_INSETS_REGION = 3

private const val TAG = "WindowTouchableRegion"
