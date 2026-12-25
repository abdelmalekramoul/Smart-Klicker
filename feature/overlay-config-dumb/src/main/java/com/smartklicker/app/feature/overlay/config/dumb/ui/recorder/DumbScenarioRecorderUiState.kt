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
package com.smartklicker.app.feature.overlay.config.dumb.ui.recorder

/**
 * State of the [DumbScenarioRecorderMenu].
 *
 * @param touchCount the number of touches recorded.
 * @param disturbedTouchCount the number of touches made too quickly for the application, or for being recorded.
 */
internal data class DumbScenarioRecorderUiState(
    val touchCount: Int = 0,
    val disturbedTouchCount: Int = 0,
)
