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
package com.smartklicker.app.feature.tutorial.ui.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign

import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.feature.tutorial.R
import com.smartklicker.app.feature.tutorial.domain.model.TutorialCategoryUiItems
import com.smartklicker.app.feature.tutorial.ui.TutorialHeaderCard

/** Name, icon and long description of the displayed category, on top of its content. */
@Composable
internal fun TutorialCategoryHeader(
    header: TutorialCategoryUiItems.Header,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.xl),
    ) {
        TutorialHeaderCard(
            titleRes = header.categoryNameRes,
            iconRes = header.iconRes,
        )

        Text(
            text = stringResource(header.descriptionRes),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = SmartKlickerTheme.spacing.l),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

@ComponentPreviews
@Composable
private fun TutorialCategoryHeaderPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            TutorialCategoryHeader(
                header = TutorialCategoryUiItems.Header(
                    categoryNameRes = R.string.tutorial_category_root_name,
                    descriptionRes = R.string.tutorial_category_root_desc_long,
                    iconRes = R.drawable.ic_tutorials,
                ),
                modifier = Modifier.padding(SmartKlickerTheme.spacing.l),
            )
        }
    }
}
