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
package com.smartklicker.app.application

import android.app.Application
import com.smartklicker.app.ComponentConfig
import com.smartklicker.app.core.base.data.AppComponentsManager
import com.smartklicker.app.core.base.lifecycle.ActivityLifecycleTracker
import com.smartklicker.app.core.common.qstile.QSTileComponentsSync
import com.smartklicker.app.core.common.quality.domain.ProcessExitReporter
import com.google.android.material.color.DynamicColors
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SmartKlickerApplication : Application() {

    @Inject lateinit var appComponentsManager: AppComponentsManager
    @Inject lateinit var activityLifecycleTracker: ActivityLifecycleTracker
    @Inject lateinit var qsTileComponentsSync: QSTileComponentsSync
    @Inject lateinit var processExitReporter: ProcessExitReporter

    override fun onCreate() {
        super.onCreate()
        processExitReporter.reportPreviousExits()
        activityLifecycleTracker.register(this)

        val componentConfig = ComponentConfig
        val context = this
        appComponentsManager.apply {
            registerSmartKlickerService(componentConfig.smartKlickerService(context))
            registerTileServices(
                listOf(
                    componentConfig.qSTileSlot1Service(context),
                    componentConfig.qSTileSlot2Service(context),
                    componentConfig.qSTileSlot3Service(context),
                    componentConfig.qSTileSlot4Service(context),
                )
            )
        }
        qsTileComponentsSync.start()

        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}