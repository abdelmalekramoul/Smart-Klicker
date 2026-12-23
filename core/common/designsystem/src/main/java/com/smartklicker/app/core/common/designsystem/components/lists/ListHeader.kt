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
package com.smartklicker.app.core.common.designsystem.components.lists

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow

import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme


/** Title of a section of a list, underlined by a divider. */
@Composable
fun ListHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = SmartKlickerTheme.spacing.l, end = SmartKlickerTheme.spacing.l, top = SmartKlickerTheme.spacing.s),
    ) {
        Text(
            text = title,
            modifier = Modifier
                .padding(SmartKlickerTheme.spacing.m)
                .semantics { heading() },
            style = SmartKlickerTheme.typography.listItemTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        HorizontalDivider(modifier = Modifier.padding(bottom = SmartKlickerTheme.spacing.s))
    }
}

@ComponentPreviews
@Composable
private fun ListHeaderPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            Column {
                ListHeader(title = "Header title")
                ListHeader(title = "Header with a very long title that doesn't fit on a single line")
            }
        }
    }
}
