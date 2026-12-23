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
package com.smartklicker.app.feature.overlay.config.smart.ui.scenario

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

import com.smartklicker.app.core.base.identifier.Identifier
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.domain.model.event.EventExecutionFlow
import com.smartklicker.app.core.ui.utils.formatDuration
import com.smartklicker.app.feature.overlay.config.smart.R

/**
 * An event of the scenario lists: its name, its number of conditions and actions, and a chip for each of its state
 * values that differs from the default one (disabled on start, execution flow other than continue, cooldown).
 *
 * @param isReorderable true to display the drag and drop icon at the start.
 * @param haveError true to highlight the actions count, as the event is not correctly configured.
 * @param trailingContent displayed at the end of the item, such as a checkbox.
 */
@Composable
internal fun EventListItem(
    name: String,
    conditionsCount: String,
    actionsCount: String,
    isEnabledOnStart: Boolean,
    executionFlow: EventExecutionFlow,
    cooldownMs: Long,
    haveError: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isReorderable: Boolean = false,
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = SmartKlickerTheme.dimensions.itemHeightBig)
            .clickable(onClick = onClick)
            .padding(vertical = SmartKlickerTheme.spacing.s)
            .padding(end = SmartKlickerTheme.spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isReorderable) {
            Icon(
                painter = painterResource(R.drawable.ds_ic_drag_handle),
                contentDescription = stringResource(R.string.content_desc_drag_and_drop),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(SmartKlickerTheme.dimensions.minTouchTarget).padding(SmartKlickerTheme.spacing.m),
            )
        } else {
            Spacer(modifier = Modifier.width(SmartKlickerTheme.spacing.l))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.xs),
        ) {
            Text(
                text = name,
                style = SmartKlickerTheme.typography.listItemTitle,
                color = if (isEnabledOnStart) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            EventChips(
                conditionsCount = conditionsCount,
                actionsCount = actionsCount,
                isEnabledOnStart = isEnabledOnStart,
                executionFlow = executionFlow,
                cooldownMs = cooldownMs,
                haveError = haveError,
            )
        }

        trailingContent()
    }
}

/** The key of an event in a LazyColumn: the keys must be saveable in a Bundle. */
internal val Identifier.listKey: String
    get() = "$databaseId/$tempId"

/** Bottom padding of a list displayed below the floating action buttons, to keep its last item reachable. */
internal val ListBottomPaddingWithFab = 88.dp

@Composable
private fun EventChips(
    conditionsCount: String,
    actionsCount: String,
    isEnabledOnStart: Boolean,
    executionFlow: EventExecutionFlow,
    cooldownMs: Long,
    haveError: Boolean,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.xs),
    ) {
        FilledEventChip(
            icon = R.drawable.ic_condition,
            iconDescription = stringResource(R.string.content_desc_conditions_count),
            text = conditionsCount,
            containerColor = SmartKlickerTheme.colors.eventConditions,
            contentColor = EventSectionChipContentColor,
        )
        FilledEventChip(
            icon = R.drawable.ic_action_click,
            iconDescription = stringResource(R.string.content_desc_actions_count),
            text = actionsCount,
            containerColor =
                if (haveError) MaterialTheme.colorScheme.error
                else SmartKlickerTheme.colors.eventActions,
            contentColor =
                if (haveError) MaterialTheme.colorScheme.onError
                else EventSectionChipContentColor,
        )

        if (!isEnabledOnStart) {
            OutlinedEventChip(
                icon = R.drawable.ds_ic_cancel,
                iconDescription = stringResource(R.string.content_desc_event_state),
                text = stringResource(R.string.item_event_desc_disabled_children),
            )
        }

        val (flowIcon, flowDescription) = executionFlow.chipIcon()
        OutlinedEventChip(icon = flowIcon, iconDescription = stringResource(flowDescription))

        if (cooldownMs > 0) {
            OutlinedEventChip(
                icon = R.drawable.ic_condition_timer_reached,
                iconDescription = stringResource(R.string.field_event_cooldown_title),
                text = formatDuration(cooldownMs),
            )
        }
    }
}

/** The icon and its description of the chip of an execution flow. */
private fun EventExecutionFlow.chipIcon(): Pair<Int, Int> =
    when (this) {
        EventExecutionFlow.BREAK_FRAME ->
            R.drawable.ic_execution_flow_break_frame to R.string.field_event_execution_flow_break_frame
        EventExecutionFlow.BREAK_GROUP ->
            R.drawable.ic_execution_flow_break_group to R.string.field_event_execution_flow_break_group
        EventExecutionFlow.CONTINUE ->
            R.drawable.ic_execution_flow_continue to R.string.field_event_execution_flow_continue
    }

/** A chip filled with the color of its section in the event dialog. */
@Composable
private fun FilledEventChip(
    @DrawableRes icon: Int,
    iconDescription: String,
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    EventChip(
        icon = icon,
        iconDescription = iconDescription,
        text = text,
        contentColor = contentColor,
        modifier = Modifier.background(containerColor),
    )
}

@Composable
private fun OutlinedEventChip(
    @DrawableRes icon: Int,
    iconDescription: String,
    text: String? = null,
) {
    EventChip(
        icon = icon,
        iconDescription = iconDescription,
        text = text,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), CircleShape),
    )
}

@Composable
private fun EventChip(
    @DrawableRes icon: Int,
    iconDescription: String,
    text: String?,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .then(modifier)
            .heightIn(min = EventChipHeight)
            .padding(horizontal = SmartKlickerTheme.spacing.s, vertical = SmartKlickerTheme.spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = iconDescription,
            tint = contentColor,
            modifier = Modifier.size(EventChipIconSize),
        )
        if (text != null) {
            Text(
                text = text,
                style = SmartKlickerTheme.typography.listItemDescription,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

private val EventChipHeight = 24.dp
private val EventChipIconSize = 16.dp
/** Same as the titles of the event dialog sections, displayed on the same colors. */
private val EventSectionChipContentColor = Color.White

@ComponentPreviews
@Composable
private fun EventListItemPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            Column {
                EventListItem(
                    name = "Collect the daily reward",
                    conditionsCount = "2",
                    actionsCount = "2",
                    isEnabledOnStart = true,
                    executionFlow = EventExecutionFlow.CONTINUE,
                    cooldownMs = 0,
                    haveError = false,
                    onClick = {},
                    isReorderable = true,
                )

                HorizontalDivider()

                EventListItem(
                    name = "Close popup",
                    conditionsCount = "1",
                    actionsCount = "3",
                    isEnabledOnStart = false,
                    executionFlow = EventExecutionFlow.BREAK_FRAME,
                    cooldownMs = 2_000,
                    haveError = false,
                    onClick = {},
                    isReorderable = true,
                )

                HorizontalDivider()

                EventListItem(
                    name = "Skip ads group",
                    conditionsCount = "3",
                    actionsCount = "0",
                    isEnabledOnStart = true,
                    executionFlow = EventExecutionFlow.BREAK_GROUP,
                    cooldownMs = 0,
                    haveError = true,
                    onClick = {},
                )
            }
        }
    }
}
