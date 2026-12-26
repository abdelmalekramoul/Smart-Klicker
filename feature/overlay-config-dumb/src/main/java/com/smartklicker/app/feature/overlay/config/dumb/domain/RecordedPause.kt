/*
 * Copyright (C) 2026 Smart Klicker contributors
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
package com.smartklicker.app.feature.overlay.config.dumb.domain

import com.smartklicker.app.core.ui.model.RecordedTouch
import com.smartklicker.app.core.ui.model.getTotalDurationMs

/**
 * The time to wait between two recorded touches, for the scenario to follow the rhythm of the user.
 *
 * It is the time spent by the user without touching the screen, with one exception: while recording, the application
 * only receives a gesture once the user has finished it. After a long press or a long swipe, the user first waits for
 * the application to receive it, for as long as the gesture. The scenario doesn't have this delay, it must not wait for
 * it. Nobody notices the delay of a tap.
 *
 * @param previous the touch made just before [next].
 * @return the time in milliseconds between the end of [previous] and the start of [next], 0 if there is none.
 */
internal fun getPauseDurationMsBetween(previous: RecordedTouch, next: RecordedTouch): Long {
    val untouchedMs = next.startTimeMs - previous.endTimeMs
    val previousPerformMs = previous.getPerformDurationMs()

    // The user didn't wait for the end of the gesture
    if (previousPerformMs <= UNNOTICED_DELAY_MS || untouchedMs < previousPerformMs) return untouchedMs.coerceAtLeast(0L)

    return untouchedMs - (previousPerformMs - next.getPerformDurationMs()).coerceAtLeast(0L)
}

/** @return the time taken to perform the touch on the application, once finished by the user. */
private fun RecordedTouch.getPerformDurationMs(): Long =
    if (isAlreadyPerformed) 0L else gesture.getTotalDurationMs()

private const val UNNOTICED_DELAY_MS = 200L
