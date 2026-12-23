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
plugins {
    alias(libs.plugins.smartklicker.androidLibrary)
    alias(libs.plugins.smartklicker.kotlinSerialization)
    alias(libs.plugins.smartklicker.androidRoom)
    alias(libs.plugins.smartklicker.androidUnitTest)
    alias(libs.plugins.smartklicker.hilt)
}

android {
    namespace = "com.smartklicker.app.core.database"

    sourceSets {
        getByName("test") {
            // Adds exported schema location as test app assets.
            assets.directories.add("$projectDir/schemas")
        }
    }
}

dependencies {
    implementation(project(":core:common:actions"))
    implementation(project(":core:common:base"))
    implementation(project(":core:common:intents"))
    implementation(project(":core:smart:detection-models"))
    implementation(project(":core:smart:domain"))

    testImplementation(libs.androidx.arch.core.testing)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.kotlinx.coroutines.test)
}