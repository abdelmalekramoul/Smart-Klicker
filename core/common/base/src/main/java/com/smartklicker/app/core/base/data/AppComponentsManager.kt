/*
 * Copyright (C) 2025 Kevin Buzeau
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
package com.smartklicker.app.core.base.data

import android.content.ComponentName
import javax.inject.Inject
import javax.inject.Singleton


interface AppComponentsProvider {
    val smartKlickerServiceComponentName: ComponentName

    /** The Quick Settings tile services, index 0 being the slot 1. Empty until they are registered. */
    val tileServiceComponentNames: List<ComponentName>
}


@Singleton
class AppComponentsManager @Inject constructor() : AppComponentsProvider {

    private lateinit var _smartKlickerServiceComponentName: ComponentName
    override val smartKlickerServiceComponentName: ComponentName
        get() = _smartKlickerServiceComponentName

    private var _tileServiceComponentNames: List<ComponentName> = emptyList()
    override val tileServiceComponentNames: List<ComponentName>
        get() = _tileServiceComponentNames

    fun registerSmartKlickerService(componentName: ComponentName) {
        _smartKlickerServiceComponentName = componentName
    }

    fun registerTileServices(componentNames: List<ComponentName>) {
        _tileServiceComponentNames = componentNames
    }
}