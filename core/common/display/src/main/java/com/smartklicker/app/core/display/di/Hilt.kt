/*
 * Copyright (C) 2024 Kevin Buzeau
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
package com.smartklicker.app.core.display.di

import com.smartklicker.app.core.display.config.DisplayConfigManager
import com.smartklicker.app.core.display.internal.config.DisplayConfigManagerImpl
import com.smartklicker.app.core.display.internal.recorder.DisplayRecorderImpl
import com.smartklicker.app.core.display.recorder.DisplayRecorder

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DisplayModule {

    @Binds
    abstract fun bindDisplayConfigManager(impl: DisplayConfigManagerImpl): DisplayConfigManager

    @Binds
    abstract fun bindDisplayRecorder(impl: DisplayRecorderImpl): DisplayRecorder
}