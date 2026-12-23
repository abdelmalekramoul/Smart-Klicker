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
package com.smartklicker.gradle.convention.plugins

import com.smartklicker.gradle.convention.extensions.androidApp
import com.smartklicker.gradle.convention.extensions.androidLib
import com.smartklicker.gradle.convention.extensions.debugImplementation
import com.smartklicker.gradle.convention.extensions.getLibs
import com.smartklicker.gradle.convention.extensions.implementation
import com.smartklicker.gradle.convention.extensions.plugins

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class ComposeConventionPlugin : Plugin<Project> {

    override fun apply(target: Project): Unit = with(target) {
        val libs = getLibs()

        plugins {
            apply(libs.plugins.jetBrains.kotlin.compose)
        }

        androidApp {
            buildFeatures.compose = true
        }

        androidLib {
            buildFeatures.compose = true
        }

        dependencies {
            implementation(platform(libs.getLibrary("androidx.compose.bom")))
            implementation(libs.getLibrary("androidx.compose.runtime"))
            implementation(libs.getLibrary("androidx.compose.ui"))
            implementation(libs.getLibrary("androidx.compose.ui.tooling.preview"))

            debugImplementation(libs.getLibrary("androidx.compose.ui.tooling"))
        }
    }
}
