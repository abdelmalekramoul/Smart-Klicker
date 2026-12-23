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
package com.smartklicker.app.core.common.designsystem.components.dividers

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

import com.smartklicker.app.core.common.designsystem.components.cards.ContentCard
import com.smartklicker.app.core.common.designsystem.components.fields.SliderField
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme


/**
 * Horizontal divider between two stacked fields.
 * It has no horizontal inset: the padding of the [ContentCard] already aligns it with the fields.
 */
@Composable
fun HorizontalFieldDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier.padding(top = SmartKlickerTheme.spacing.m, bottom = SmartKlickerTheme.spacing.s))
}

/**
 * Vertical divider between two fields side by side.
 * It fills the height of its parent, so the parent [Row] must have a bounded height, such as [IntrinsicSize.Min].
 */
@Composable
fun VerticalFieldDivider(modifier: Modifier = Modifier) {
    VerticalDivider(
        modifier = modifier.padding(vertical = SmartKlickerTheme.spacing.s, horizontal = SmartKlickerTheme.spacing.l),
    )
}

@ComponentPreviews
@Composable
private fun FieldDividerPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            ContentCard(modifier = Modifier.padding(SmartKlickerTheme.spacing.l)) {
                SliderField(title = "First field", value = 4f, onValueChange = {}, valueRange = 0f..20f)
                HorizontalFieldDivider()
                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    SliderField(
                        title = "Left",
                        value = 4f,
                        onValueChange = {},
                        valueRange = 0f..20f,
                        modifier = Modifier.weight(1f),
                    )
                    VerticalFieldDivider()
                    SliderField(
                        title = "Right",
                        value = 10f,
                        onValueChange = {},
                        valueRange = 0f..20f,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
