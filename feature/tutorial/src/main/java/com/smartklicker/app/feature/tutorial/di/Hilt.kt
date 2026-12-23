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
package com.smartklicker.app.feature.tutorial.di

import com.smartklicker.app.core.common.navigation.ScreenEntries
import com.smartklicker.app.core.common.navigation.navigator.TutorialNavigator
import com.smartklicker.app.core.common.overlays.navigation.OverlayEntries
import com.smartklicker.app.feature.tutorial.navigation.TutorialNavigatorImpl
import com.smartklicker.app.feature.tutorial.navigation.TutorialScreenEntries
import com.smartklicker.app.feature.tutorial.ui.TutorialOverlayEntries

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TutorialNavigationModule {

    @Binds
    @Singleton
    abstract fun bindTutorialNavigator(impl: TutorialNavigatorImpl): TutorialNavigator

    @Binds @IntoSet
    abstract fun bindsTutorialOverlayEntries(entries: TutorialOverlayEntries): OverlayEntries

    @Binds @IntoSet
    abstract fun bindsTutorialScreenEntries(entries: TutorialScreenEntries): ScreenEntries
}