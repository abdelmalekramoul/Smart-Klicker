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

import com.smartklicker.gradle.convention.model.SmartKlickerBuildType
import com.smartklicker.gradle.obfuscation.getExtraActualApplicationId

plugins {
    alias(libs.plugins.smartklicker.androidApplication)
    alias(libs.plugins.smartklicker.androidCompose)
    alias(libs.plugins.smartklicker.androidUnitTest)
    alias(libs.plugins.smartklicker.obfuscation)
    alias(libs.plugins.smartklicker.buildParameters)
    alias(libs.plugins.smartklicker.hilt)
    alias(libs.plugins.smartklicker.kotlinSerialization)
}

obfuscationConfig {
    obfuscatedApplication {
        create("com.smartklicker.app.application.SmartKlickerApplication")
    }
    obfuscatedComponents {
        create("com.smartklicker.app.scenarios.ScenarioActivity")
        create("com.smartklicker.app.SmartKlickerService")
        create("com.smartklicker.app.feature.qstile.QSTileSlot1Service") { module = ":feature:quick-settings-tile" }
        create("com.smartklicker.app.feature.qstile.QSTileSlot2Service") { module = ":feature:quick-settings-tile" }
        create("com.smartklicker.app.feature.qstile.QSTileSlot3Service") { module = ":feature:quick-settings-tile" }
        create("com.smartklicker.app.feature.qstile.QSTileSlot4Service") { module = ":feature:quick-settings-tile" }
    }

    setup(
        applicationId = "com.smartklicker.app",
        appNameResId = "@string/app_name",
        shouldRandomize = buildParameters.randomizeAppId.typedValue,
    )
}

android {
    namespace = "com.smartklicker.app"

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    defaultConfig {
        applicationId = getExtraActualApplicationId()

        versionCode = 105
        versionName = "5.0.0-beta01"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    // Generate per-ABI APKs (reduces download size; full APK also produced)
    splits {
        abi {
            isEnable = true
            reset()
            include(
                *buildParameters.abiFilters.typedValue
                    .ifBlank { "armeabi-v7a,arm64-v8a,x86,x86_64" }
                    .split(',')
                    .toTypedArray()
            )
            isUniversalApk = true
        }
    }

    signingConfigs {
        create(SmartKlickerBuildType.RELEASE.buildTypeName) {
            storeFile = file("./smartklicker.jks")
            storePassword = buildParameters.signingStorePassword.typedValue
            keyAlias = buildParameters.signingKeyAlias.typedValue
            keyPassword = buildParameters.signingKeyPassword.typedValue
        }
    }
}

// Assign unique versionCodes per ABI for multi-APK publishing
androidComponents.onVariants { variant ->
    variant.outputs.forEach { output ->
        val abiFilter = output.filters
            .find { it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI }
            ?.identifier
        val abiVersionCode = when (abiFilter) {
            "armeabi-v7a" -> 1
            "arm64-v8a"   -> 2
            "x86"         -> 3
            "x86_64"      -> 4
            else          -> 0  // universal
        }
        val baseVersionCode = output.versionCode.get()
        output.versionCode.set(baseVersionCode * 10_000 + abiVersionCode)
    }
}

// Apply signature convention after declaring the signingConfigs
apply(plugin = libs.plugins.smartklicker.androidSigning.get().pluginId)

dependencies {
    implementation(libs.kotlinx.coroutines.core)

    implementation(libs.androidx.appCompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.datastore)

    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    implementation(libs.airbnb.lottie.compose)
    implementation(libs.google.material)

    implementation(project(":core:common:accessibility"))
    implementation(project(":core:common:actions"))
    implementation(project(":core:common:base"))
    implementation(project(":core:common:bitmaps"))
    implementation(project(":core:common:designsystem"))
    implementation(project(":core:common:display"))
    implementation(project(":core:common:navigation"))
    implementation(project(":core:common:overlays"))
    implementation(project(":core:common:permissions"))
    implementation(project(":core:common:quality"))
    implementation(project(":core:common:quick-settings-tile"))
    implementation(project(":core:common:settings"))
    implementation(project(":core:common:tutorial"))
    implementation(project(":core:common:ui"))
    implementation(project(":core:dumb"))
    implementation(project(":core:smart:database"))
    implementation(project(":core:smart:debugging"))
    implementation(project(":core:smart:detection"))
    implementation(project(":core:smart:domain"))
    implementation(project(":core:smart:processing"))

    implementation(project(":feature:backup"))
    implementation(project(":feature:launcher"))
    implementation(project(":feature:notifications"))
    implementation(project(":feature:quick-settings-tile"))
    implementation(project(":feature:overlay-config-smart"))
    implementation(project(":feature:overlay-debugging"))
    implementation(project(":feature:overlay-config-dumb"))
    implementation(project(":feature:tutorial"))
}
