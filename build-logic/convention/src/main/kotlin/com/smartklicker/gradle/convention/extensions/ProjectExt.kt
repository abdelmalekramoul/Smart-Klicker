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
package com.smartklicker.gradle.convention.extensions

import com.android.build.api.dsl.AndroidResources
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.BuildFeatures
import com.android.build.api.dsl.BuildType
import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.DefaultConfig
import com.android.build.api.dsl.Installation
import com.android.build.api.dsl.LibraryExtension
import com.smartklicker.gradle.convention.libs.VersionCatalogWrapper
import com.google.protobuf.gradle.ProtobufExtension

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.PluginManager
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.findByType
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.tooling.core.closure

internal fun Project.getLibs(): VersionCatalogWrapper =
    VersionCatalogWrapper(extensions.getByType<VersionCatalogsExtension>().named("libs"))

internal inline fun Project.plugins(closure: PluginManager.() -> Unit) =
    closure(pluginManager)

internal inline fun Project.androidApp(crossinline closure: ApplicationExtension.() -> Unit) =
    plugins.withId("com.android.application") {
        extensions.configure<ApplicationExtension> { closure() }
    }

internal inline fun Project.androidLib(crossinline closure: LibraryExtension.() -> Unit) =
    plugins.withId("com.android.library") {
        extensions.configure<LibraryExtension> { closure() }
    }

internal inline fun Project.protobuf(crossinline closure: ProtobufExtension.() -> Unit) =
    plugins.withId("com.google.protobuf") {
        extensions.configure<ProtobufExtension> { closure() }
    }
