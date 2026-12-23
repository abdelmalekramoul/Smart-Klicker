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
package com.smartklicker.app.core.smart.debugging.data.mapping

import com.smartklicker.app.core.smart.debugging.CounterStateChange
import com.smartklicker.app.core.smart.debugging.counterStateChange
import com.smartklicker.app.core.smart.debugging.EventGroupStateChange
import com.smartklicker.app.core.smart.debugging.eventGroupStateChange
import com.smartklicker.app.core.smart.debugging.EventStateChange
import com.smartklicker.app.core.smart.debugging.eventStateChange
import com.smartklicker.app.core.smart.debugging.domain.model.report.DebugReportActionResult


internal fun DebugReportActionResult.CounterChange.toProtobuf(): CounterStateChange =
    counterStateChange {
        counterName = this@toProtobuf.counterName
        oldValue = this@toProtobuf.previousValue
        newValue = this@toProtobuf.newValue
    }

internal fun DebugReportActionResult.EventStateChange.toProtobuf(): EventStateChange =
    eventStateChange {
        eventId = this@toProtobuf.eventId
        newValue = this@toProtobuf.newValue
    }

internal fun DebugReportActionResult.EventGroupStateChange.toProtobuf(): EventGroupStateChange =
    eventGroupStateChange {
        groupId = this@toProtobuf.groupId
        newValue = this@toProtobuf.newValue
    }


@Suppress("DEPRECATION") // legacy format support
internal fun CounterStateChange.toDomain(): DebugReportActionResult.CounterChange {
    val (prev, next) = if (oldValue != 0.0 || newValue != 0.0) {
        oldValue to newValue
    } else {
        counterOldValue.toDouble() to counterNewValue.toDouble()
    }

    return DebugReportActionResult.CounterChange(
        counterName = counterName,
        previousValue = prev,
        newValue = next,
    )
}

internal fun EventStateChange.toDomain(): DebugReportActionResult.EventStateChange =
    DebugReportActionResult.EventStateChange(
        eventId = eventId,
        newValue = newValue,
    )

internal fun EventGroupStateChange.toDomain(): DebugReportActionResult.EventGroupStateChange =
    DebugReportActionResult.EventGroupStateChange(
        groupId = groupId,
        newValue = newValue,
    )
