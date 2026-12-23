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
package com.smartklicker.app.core.common.designsystem.components.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

import com.smartklicker.app.core.common.designsystem.R
import com.smartklicker.app.core.common.designsystem.components.lists.ChoiceListItem
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme


/**
 * Card version of a [ChoiceListItem], for the choices displayed in a grid: the icon, with the title and the
 * description below it.
 */
@Composable
fun ChoiceCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: (@Composable () -> Unit)? = null,
) {
    ContentCard(
        modifier = modifier,
        style = CardStyle.Outlined,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.xs),
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .padding(bottom = SmartKlickerTheme.spacing.xs)
                        .size(SmartKlickerTheme.dimensions.dialogChoiceIconSize),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
            }

            Text(
                text = title,
                style = SmartKlickerTheme.typography.listItemTitle,
                textAlign = TextAlign.Center,
            )

            if (description != null) {
                Text(
                    text = description,
                    style = SmartKlickerTheme.typography.fieldDescription,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@ComponentPreviews
@Composable
private fun ChoiceCardPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            Row(
                modifier = Modifier.padding(SmartKlickerTheme.spacing.l),
                horizontalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.m),
            ) {
                ChoiceCard(
                    title = "Choice with icon",
                    description = "A description long enough to wrap on several lines.",
                    onClick = {},
                    modifier = Modifier.width(160.dp),
                    icon = { Icon(painterResource(R.drawable.ds_ic_finger), contentDescription = null) },
                )
                ChoiceCard(
                    title = "Choice without icon",
                    description = "Description",
                    onClick = {},
                    modifier = Modifier.width(160.dp),
                )
            }
        }
    }
}
