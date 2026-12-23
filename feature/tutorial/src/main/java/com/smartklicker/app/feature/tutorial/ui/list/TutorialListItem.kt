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

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

import com.smartklicker.app.core.common.designsystem.components.cards.ContentCard
import com.smartklicker.app.core.common.designsystem.components.fields.Chevron
import com.smartklicker.app.core.common.designsystem.components.text.FieldDescription
import com.smartklicker.app.core.common.designsystem.components.text.TitleAndDescription
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.feature.tutorial.R
import com.smartklicker.app.feature.tutorial.domain.model.TutorialCategory
import com.smartklicker.app.feature.tutorial.domain.model.TutorialCategoryUiItems
import com.smartklicker.app.feature.tutorial.domain.model.TutorialItem
import com.smartklicker.app.feature.tutorial.domain.model.TutorialSlideshow

/** Card for a sub category, a tutorial or a slideshow, navigating to it when clicked. */
@Composable
internal fun TutorialListItem(
    item: TutorialCategoryUiItems.Item,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ContentCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SmartKlickerTheme.dimensions.fieldMinHeight),
            horizontalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(item.getIcon()),
                contentDescription = null,
                modifier = Modifier.size(SmartKlickerTheme.dimensions.dialogChoiceIconSize),
                contentScale = ContentScale.Fit,
            )

            TitleAndDescription(
                title = stringResource(item.nameRes),
                description = FieldDescription.Single(stringResource(item.descriptionRes)),
                modifier = Modifier.weight(1f),
            )

            Chevron()
        }
    }
}

@DrawableRes
private fun TutorialCategoryUiItems.Item.getIcon(): Int =
    when (this) {
        is TutorialCategoryUiItems.Item.Category -> iconRes
        is TutorialCategoryUiItems.Item.Tutorial ->
            if (tutorialCompleted) R.drawable.ic_tutorial_completed
            else R.drawable.ic_tutorial_not_completed
        is TutorialCategoryUiItems.Item.Slideshow -> R.drawable.ic_tutorial_slideshow
    }

@ComponentPreviews
@Composable
private fun TutorialListItemPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            Column(
                modifier = Modifier.padding(SmartKlickerTheme.spacing.l),
                verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.m),
            ) {
                TutorialListItem(
                    item = TutorialCategoryUiItems.Item.Category(
                        type = TutorialCategory.Type.BASICS,
                        nameRes = R.string.tutorial_category_basics_name,
                        descriptionRes = R.string.tutorial_category_basics_desc_short,
                        iconRes = R.drawable.ic_action_click,
                    ),
                    onClick = {},
                )
                TutorialListItem(
                    item = TutorialCategoryUiItems.Item.Tutorial(
                        type = TutorialItem.Type.COLOR_CONDITION,
                        nameRes = R.string.tutorial_category_basics_name,
                        descriptionRes = R.string.tutorial_category_basics_desc_short,
                        tutorialCompleted = true,
                    ),
                    onClick = {},
                )
                TutorialListItem(
                    item = TutorialCategoryUiItems.Item.Slideshow(
                        type = TutorialSlideshow.Type.ACTIONS_LIST,
                        nameRes = R.string.tutorial_category_basics_name,
                        descriptionRes = R.string.tutorial_category_basics_desc_short,
                    ),
                    onClick = {},
                )
            }
        }
    }
}
