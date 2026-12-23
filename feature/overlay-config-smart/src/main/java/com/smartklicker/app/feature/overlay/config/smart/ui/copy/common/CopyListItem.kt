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
package com.smartklicker.app.feature.overlay.config.smart.ui.copy.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow

import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.feature.overlay.config.smart.R

/** An item available for copy: its type icon, its name, its description and if it is checked for copy. */
@Composable
internal fun CopyListItem(
    @DrawableRes icon: Int,
    name: String,
    description: String,
    isInError: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nameMaxLines: Int = 1,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SmartKlickerTheme.dimensions.itemHeightBig)
            .clickable(onClick = onClick)
            .padding(horizontal = SmartKlickerTheme.spacing.l),
        horizontalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = if (isInError) MaterialTheme.colorScheme.error else LocalContentColor.current,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = SmartKlickerTheme.spacing.s),
            verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.xxs),
        ) {
            Text(
                text = name,
                style = SmartKlickerTheme.typography.listItemTitle,
                maxLines = nameMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = description,
                style = SmartKlickerTheme.typography.listItemDescription,
                color = if (isInError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // The item handles the click: without onCheckedChange, the checkbox doesn't reserve a minimum touch target size.
        Checkbox(checked = checked, onCheckedChange = null)
    }
}

@ComponentPreviews
@Composable
private fun CopyListItemPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            Column {
                CopyListItem(
                    icon = R.drawable.ic_condition_timer_reached,
                    name = "Every 10 seconds",
                    description = "10 s after event is enabled",
                    isInError = false,
                    checked = true,
                    onClick = {},
                )
                HorizontalDivider()
                CopyListItem(
                    icon = R.drawable.ic_condition_broadcast_received,
                    name = "Broadcast",
                    description = "Broadcast received: ",
                    isInError = true,
                    checked = false,
                    onClick = {},
                )
            }
        }
    }
}
