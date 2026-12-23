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
package com.smartklicker.app.core.database.serialization.compat

import com.smartklicker.app.core.base.extensions.getBoolean
import com.smartklicker.app.core.base.extensions.getJsonArray
import com.smartklicker.app.core.base.extensions.getJsonObject
import com.smartklicker.app.core.base.extensions.getLong
import com.smartklicker.app.core.database.entity.CompleteScenario
import com.smartklicker.app.core.database.serialization.Deserializer

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * Deserializer for the JSON object version 28, with the intent targets and the broadcast sources but before the event
 * execution flow.
 *
 * The scenario has the current structure, beside the event `keepDetecting` replaced by the execution flow. It is
 * decoded ignoring that field, which is then read from the JSON to convert the events like the database migration
 * does. See [withLegacyKeepDetecting].
 */
internal open class CompatV28Deserializer : Deserializer() {

    private val json = Json { ignoreUnknownKeys = true }

    override fun deserialize(jsonCompleteScenario: JsonObject): CompleteScenario =
        json.decodeFromJsonElement<CompleteScenario>(jsonCompleteScenario)
            .withLegacyKeepDetecting(jsonCompleteScenario.getKeepDetectingEvents())

    private fun JsonObject.getKeepDetectingEvents(): Set<Long> = buildSet {
        getJsonArray("eventGroups")?.forEach { jsonCompleteGroup ->
            jsonCompleteGroup.jsonObject.getJsonArray("events")?.forEach { jsonCompleteEvent ->
                val jsonEvent = jsonCompleteEvent.jsonObject.getJsonObject("event") ?: return@forEach
                if (jsonEvent.getBoolean("keepDetecting") == true) jsonEvent.getLong("id")?.let(::add)
            }
        }
    }
}
