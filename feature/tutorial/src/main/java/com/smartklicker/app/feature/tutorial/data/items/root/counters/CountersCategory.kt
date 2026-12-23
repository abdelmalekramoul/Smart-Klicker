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
package com.smartklicker.app.feature.tutorial.data.items.root.counters

import com.smartklicker.app.feature.tutorial.R
import com.smartklicker.app.feature.tutorial.domain.model.TutorialCategory
import com.smartklicker.app.feature.tutorial.domain.model.TutorialItem
import com.smartklicker.app.feature.tutorial.domain.model.TutorialSlideshow


internal fun getCountersCategory() =
    TutorialCategory(
        type = TutorialCategory.Type.COUNTERS,
        nameRes = R.string.tutorial_category_counters_name,
        shortDescriptionRes = R.string.tutorial_category_counters_desc_short,
        longDescriptionRes = R.string.tutorial_category_counters_desc_long,
        iconRes = R.drawable.ic_condition_counter_reached,
        content = listOf(
            TutorialCategory.Content.Divider,
            TutorialCategory.Content.Tutorial(TutorialItem.Type.COUNTERS_BASICS),
            TutorialCategory.Content.Slideshow(TutorialSlideshow.Type.COUNTERS_VALUE_USAGES),
        ),
    )