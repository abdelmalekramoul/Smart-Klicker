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
package com.smartklicker.app.feature.overlay.config.smart.ui.event

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme

/** A section of the event dialog, outlined with [color] and with a header of the same color. */
@Composable
internal fun EventSectionCard(
    title: String,
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(),
        elevation = CardDefaults.elevatedCardElevation(),
        border = BorderStroke(EventSectionBorderWidth, color),
    ) {
        Text(
            text = title,
            modifier = Modifier
                .fillMaxWidth()
                .background(color)
                .padding(vertical = SmartKlickerTheme.spacing.xs),
            color = EventSectionTitleColor,
            style = SmartKlickerTheme.typography.eventCardTitle,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SmartKlickerTheme.spacing.l, vertical = SmartKlickerTheme.spacing.s),
            content = content,
        )
    }
}

private val EventSectionBorderWidth = 2.dp
private val EventSectionTitleColor = Color.White

@ComponentPreviews
@Composable
private fun EventSectionCardPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            Column(
                modifier = Modifier.padding(SmartKlickerTheme.spacing.l),
                verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.l),
            ) {
                EventSectionCard(title = "Conditions", color = SmartKlickerTheme.colors.eventConditions) {
                    Text("Conditions content")
                }
                EventSectionCard(title = "Actions", color = SmartKlickerTheme.colors.eventActions) {
                    Text("Actions content")
                }
                EventSectionCard(title = "State", color = SmartKlickerTheme.colors.eventState) {
                    Text("State content")
                }
            }
        }
    }
}
