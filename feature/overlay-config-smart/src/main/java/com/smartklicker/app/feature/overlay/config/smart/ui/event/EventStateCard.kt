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
package com.smartklicker.app.feature.overlay.config.smart.ui.event

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

import com.smartklicker.app.core.common.designsystem.components.dialogs.LocalDialogSizeClass
import com.smartklicker.app.core.common.designsystem.components.dialogs.ProvideDialogSizeClass
import com.smartklicker.app.core.common.designsystem.components.dialogs.isTwoPanes
import com.smartklicker.app.core.common.designsystem.components.dividers.HorizontalFieldDivider
import com.smartklicker.app.core.common.designsystem.components.dividers.VerticalFieldDivider
import com.smartklicker.app.core.common.designsystem.components.dropdown.DropdownField
import com.smartklicker.app.core.common.designsystem.components.dropdown.TimeUnitDropdownField
import com.smartklicker.app.core.common.designsystem.components.dropdown.TimeUnitDropdownItem
import com.smartklicker.app.core.common.designsystem.components.fields.SwitchField
import com.smartklicker.app.core.common.designsystem.components.fields.TextInputField
import com.smartklicker.app.core.common.designsystem.components.fields.digits
import com.smartklicker.app.core.common.designsystem.components.text.FieldDescription
import com.smartklicker.app.core.common.designsystem.components.text.TitleAndDescription
import com.smartklicker.app.core.common.designsystem.preview.ScreenPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.common.tutorial.domain.model.monitoring.MonitoredViewType
import com.smartklicker.app.core.common.tutorial.ui.tutorialMonitored
import com.smartklicker.app.core.domain.model.event.EventExecutionFlow
import com.smartklicker.app.feature.overlay.config.smart.R


@Composable
internal fun EventStateCard(
    uiState: EventDialogUiState,
    onEnabledOnStartClicked: () -> Unit,
    onExecutionFlowSelected: (EventExecutionFlow) -> Unit,
    onCooldownClicked: () -> Unit,
    onCooldownValueChanged: (String) -> Unit,
    onCooldownUnitSelected: (TimeUnitDropdownItem) -> Unit,
) {
    val isTwoPanes = LocalDialogSizeClass.current.isTwoPanes

    EventSectionCard(
        title = stringResource(R.string.menu_item_title_state),
        color = SmartKlickerTheme.colors.eventState,
    ) {
        InitialStateField(
            enabledOnStart = uiState.enabledOnStart,
            onEnabledOnStartClicked = onEnabledOnStartClicked,
        )
        HorizontalFieldDivider()
        ExecutionFlowField(
            executionFlow = uiState.executionFlow,
            onExecutionFlowSelected = onExecutionFlowSelected,
        )
        HorizontalFieldDivider()

        if (isTwoPanes) {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CooldownSwitch(
                    isEnabled = uiState.cooldown.isEnabled,
                    onCooldownClicked = onCooldownClicked,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = SmartKlickerTheme.spacing.s),
                )
                VerticalFieldDivider()
                CooldownInput(
                    cooldown = uiState.cooldown,
                    onCooldownValueChanged = onCooldownValueChanged,
                    onCooldownUnitSelected = onCooldownUnitSelected,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = SmartKlickerTheme.spacing.s),
                )
            }
        } else {
            CooldownSwitch(
                isEnabled = uiState.cooldown.isEnabled,
                onCooldownClicked = onCooldownClicked,
            )
            CooldownInput(
                cooldown = uiState.cooldown,
                onCooldownValueChanged = onCooldownValueChanged,
                onCooldownUnitSelected = onCooldownUnitSelected,
            )
        }
    }
}

@Composable
private fun InitialStateField(
    enabledOnStart: Boolean,
    onEnabledOnStartClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SwitchField(
        title = stringResource(R.string.field_event_state_title),
        checked = enabledOnStart,
        onCheckedChange = { onEnabledOnStartClicked() },
        modifier = modifier.tutorialMonitored(MonitoredViewType.EVENT_DIALOG_FIELD_INITIAL_STATE),
        description = FieldDescription.Stable(
            texts = listOf(
                stringResource(R.string.field_event_state_desc_disabled),
                stringResource(R.string.field_event_state_desc_enabled),
            ),
            selectedIndex = if (enabledOnStart) 1 else 0,
        ),
    )
}

@Composable
private fun ExecutionFlowField(
    executionFlow: EventExecutionFlow,
    onExecutionFlowSelected: (EventExecutionFlow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedItem = executionFlow.toDropdownItem()
    val fieldModifier = modifier
        .fillMaxWidth()
        .heightIn(min = SmartKlickerTheme.dimensions.fieldMinHeight)
        .padding(vertical = SmartKlickerTheme.spacing.s)

    val titleAndDescription = @Composable { titleModifier: Modifier ->
        TitleAndDescription(
            title = stringResource(R.string.field_event_execution_flow_title),
            modifier = titleModifier,
            description = FieldDescription.Stable(
                texts = executionFlowDropdownItems.map { stringResource(it.description) },
                selectedIndex = executionFlowDropdownItems.indexOf(selectedItem),
            ),
        )
    }
    val dropdown = @Composable { dropdownModifier: Modifier ->
        DropdownField(
            items = executionFlowDropdownItems,
            selectedItem = selectedItem,
            onItemSelected = { item -> onExecutionFlowSelected(item.executionFlow) },
            modifier = dropdownModifier,
        )
    }

    if (LocalDialogSizeClass.current.isTwoPanes) {
        Row(
            modifier = fieldModifier,
            horizontalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            titleAndDescription(Modifier.weight(1f))
            dropdown(Modifier.weight(1f))
        }
    } else {
        Column(
            modifier = fieldModifier,
            verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.s),
        ) {
            titleAndDescription(Modifier.fillMaxWidth())
            dropdown(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun CooldownSwitch(
    isEnabled: Boolean,
    onCooldownClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SwitchField(
        title = stringResource(R.string.field_event_cooldown_title),
        checked = isEnabled,
        onCheckedChange = { onCooldownClicked() },
        modifier = modifier,
        description = FieldDescription.Single(stringResource(R.string.field_event_cooldown_desc)),
    )
}

@Composable
private fun CooldownInput(
    cooldown: CooldownUiState,
    onCooldownValueChanged: (String) -> Unit,
    onCooldownUnitSelected: (TimeUnitDropdownItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(vertical = SmartKlickerTheme.spacing.s),
        horizontalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextInputField(
            value = cooldown.value,
            onValueChange = onCooldownValueChanged,
            label = stringResource(R.string.field_event_cooldown_edit_label),
            modifier = Modifier.weight(0.5f),
            enabled = cooldown.isEnabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            inputTransformation = InputTransformation.digits()
                .then(InputTransformation.maxLengthReject(COOLDOWN_VALUE_MAX_LENGTH)),
        )

        TimeUnitDropdownField(
            selectedUnit = cooldown.unit,
            onUnitSelected = onCooldownUnitSelected,
            modifier = Modifier.weight(0.5f),
            units = cooldownTimeUnits,
            enabled = cooldown.isEnabled,
        )
    }
}

private const val COOLDOWN_VALUE_MAX_LENGTH = 9

@ScreenPreviews
@Composable
private fun EventStateCardPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            ProvideDialogSizeClass {
                Column(
                    modifier = Modifier.padding(SmartKlickerTheme.spacing.l),
                    verticalArrangement = Arrangement.spacedBy(SmartKlickerTheme.spacing.l),
                ) {
                    EventStateCard(
                        uiState = previewEventDialogUiState(),
                        onEnabledOnStartClicked = {},
                        onExecutionFlowSelected = {},
                        onCooldownClicked = {},
                        onCooldownValueChanged = {},
                        onCooldownUnitSelected = {},
                    )
                }
            }
        }
    }
}