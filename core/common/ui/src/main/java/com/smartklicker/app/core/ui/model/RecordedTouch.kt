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
package com.smartklicker.app.core.ui.model

/**
 * A gesture made by the user while the touches are being recorded, from the first finger touching the screen to the
 * last one leaving it.
 *
 * @param startTimeMs when the first finger touched the screen, in the uptime base.
 * @param gesture what the fingers did, with its exact timings.
 * @param isPerformedBySystem true if the system has already executed the gesture, as for the back and home gestures
 *                            of the navigation bar. It must not be performed again on the application.
 */
data class RecordedTouch(
    val startTimeMs: Long,
    val gesture: RecordedGesture,
    val isPerformedBySystem: Boolean = false,
) {

    /** When the last finger left the screen, in the uptime base. */
    val endTimeMs: Long = startTimeMs + gesture.getTotalDurationMs()
}
