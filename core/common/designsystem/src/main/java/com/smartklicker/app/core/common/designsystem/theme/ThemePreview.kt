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
package com.smartklicker.app.core.common.designsystem.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews

@ComponentPreviews
@Composable
private fun ThemePreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            Column(
                modifier = Modifier.padding(SmartKlickerTheme.spacing.l),
                verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.s),
            ) {
                Text("Material", style = MaterialTheme.typography.titleMedium)
                Swatches(listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.secondary,
                    MaterialTheme.colorScheme.tertiary,
                    MaterialTheme.colorScheme.error,
                    MaterialTheme.colorScheme.surfaceContainerLow,
                ))

                Text("Events", style = MaterialTheme.typography.titleMedium)
                Swatches(listOf(
                    SmartKlickerTheme.colors.eventConditions,
                    SmartKlickerTheme.colors.eventActions,
                    SmartKlickerTheme.colors.eventState,
                    SmartKlickerTheme.colors.eventTest,
                ))

                Text("Typography", style = MaterialTheme.typography.titleMedium)
                Text("Top bar title", style = SmartKlickerTheme.typography.topBarTitle)
                Text("Card title", style = SmartKlickerTheme.typography.cardTitle)
                Text("List item title", style = SmartKlickerTheme.typography.listItemTitle)
                Text("List item description", style = SmartKlickerTheme.typography.listItemDescription)
                Text("Field title", style = SmartKlickerTheme.typography.fieldTitle)
                Text("Field description", style = SmartKlickerTheme.typography.fieldDescription)
                Text("Empty title", style = SmartKlickerTheme.typography.emptyTitle)
                Text("Empty description", style = SmartKlickerTheme.typography.emptyDescription)

                Text("Overlay", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .background(SmartKlickerTheme.overlay.menuBackground, SmartKlickerTheme.overlay.menuShape)
                        .padding(SmartKlickerTheme.spacing.s),
                ) {
                    Text("Overlay text", style = SmartKlickerTheme.overlay.text)
                }
            }
        }
    }
}

@Composable
private fun Swatches(colors: List<Color>) {
    Row(horizontalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.xs)) {
        colors.forEach { color ->
            Box(Modifier.size(SmartKlickerTheme.dimensions.minTouchTarget).background(color, CircleShape))
        }
    }
}
