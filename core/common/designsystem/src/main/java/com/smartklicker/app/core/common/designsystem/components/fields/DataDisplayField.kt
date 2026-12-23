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
package com.smartklicker.app.core.common.designsystem.components.fields

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

import com.smartklicker.app.core.common.designsystem.R
import com.smartklicker.app.core.common.designsystem.components.dividers.HorizontalFieldDivider
import com.smartklicker.app.core.common.designsystem.components.text.FieldDescription
import com.smartklicker.app.core.common.designsystem.components.text.TitleAndDescription
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme


/** Read only field displaying a value. */
@Composable
fun DataDisplayField(
    title: String,
    modifier: Modifier = Modifier,
    description: FieldDescription? = null,
    icon: (@Composable () -> Unit)? = null,
) {
    FieldRow(modifier = modifier, leading = icon) {
        TitleAndDescription(title = title, description = description)
    }
}

@ComponentPreviews
@Composable
private fun DataDisplayFieldPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            Column(modifier = Modifier.padding(SmartKlickerTheme.spacing.l)) {
                DataDisplayField(
                    title = "Data display field",
                    description = FieldDescription.Single("Displayed value"),
                )
                HorizontalFieldDivider()
                DataDisplayField(
                    title = "Data display field with icon",
                    description = FieldDescription.Single("Displayed value"),
                    icon = { Icon(painterResource(R.drawable.ds_ic_finger), contentDescription = null) },
                )
            }
        }
    }
}
