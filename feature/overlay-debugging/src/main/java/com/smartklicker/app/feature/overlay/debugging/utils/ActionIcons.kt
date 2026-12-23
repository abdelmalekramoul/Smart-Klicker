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
package com.smartklicker.app.feature.overlay.debugging.utils

import androidx.annotation.DrawableRes

import com.smartklicker.app.core.domain.model.action.Action
import com.smartklicker.app.core.domain.model.action.ChangeCounter
import com.smartklicker.app.core.domain.model.action.Click
import com.smartklicker.app.core.domain.model.action.Gesture
import com.smartklicker.app.core.domain.model.action.Intent
import com.smartklicker.app.core.domain.model.action.Notification
import com.smartklicker.app.core.domain.model.action.Pause
import com.smartklicker.app.core.domain.model.action.SetText
import com.smartklicker.app.core.domain.model.action.SystemAction
import com.smartklicker.app.core.domain.model.action.ToggleEvent
import com.smartklicker.app.feature.overlay.debugging.R

@DrawableRes
internal fun Action.getDebugIconRes(): Int =
    when (this) {
        is ChangeCounter -> R.drawable.ic_action_change_counter
        is Click -> R.drawable.ic_action_click
        is Intent -> R.drawable.ic_action_send_intent
        is Notification -> R.drawable.ic_action_notification
        is Pause -> R.drawable.ic_action_pause
        is SetText -> R.drawable.ic_action_set_text
        is Gesture -> R.drawable.ic_action_gesture
        is SystemAction -> R.drawable.ic_action_system
        is ToggleEvent -> R.drawable.ic_action_toggle_event
    }
