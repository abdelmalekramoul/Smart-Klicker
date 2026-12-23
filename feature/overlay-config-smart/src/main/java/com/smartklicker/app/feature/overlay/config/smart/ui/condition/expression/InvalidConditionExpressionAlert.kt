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
package com.smartklicker.app.feature.overlay.config.smart.ui.condition.expression

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.dropUnlessResumed

import com.smartklicker.app.core.common.designsystem.components.dialogs.AlertDialogContent
import com.smartklicker.app.core.common.designsystem.preview.ComponentPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.common.overlays.navigation.AlertDestination
import com.smartklicker.app.core.common.overlays.navigation.OverlayBackStack
import com.smartklicker.app.core.domain.model.OR
import com.smartklicker.app.feature.overlay.config.smart.R
import com.smartklicker.app.feature.overlay.config.smart.domain.model.condition.ConditionExpressionError
import com.smartklicker.app.feature.overlay.config.smart.domain.model.condition.ConditionExpressionUiState
import com.smartklicker.app.feature.overlay.config.smart.domain.model.condition.ConditionExpressionUiToken
import com.smartklicker.app.feature.overlay.config.smart.ui.condition.item.conditionAlias

/**
 * Tells the user that the conditions can't be saved with an invalid [expression], letting them keep editing the
 * conditions or discard their changes. Back keeps editing.
 *
 * The alert is popped before calling [onDiscardChanges]: it can navigate.
 * The overlay windows are not restored after a process death, holding the callback in the destination is safe.
 */
internal class InvalidConditionExpressionDestination(
    val expression: ConditionExpressionUiState,
    val onDiscardChanges: () -> Unit,
) : AlertDestination

@Composable
internal fun InvalidConditionExpressionScreen(
    backStack: OverlayBackStack,
    destination: InvalidConditionExpressionDestination,
) {
    val close: () -> Unit = { backStack.popUpTo(inclusive = true) { it === destination } }
    BackHandler(onBack = close)

    InvalidConditionExpressionAlert(
        expression = destination.expression,
        onKeepEditingClicked = dropUnlessResumed(block = close),
        onDiscardClicked = dropUnlessResumed {
            close()
            destination.onDiscardChanges()
        },
    )
}

@Composable
internal fun InvalidConditionExpressionAlert(
    expression: ConditionExpressionUiState,
    onKeepEditingClicked: () -> Unit,
    onDiscardClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialogContent(
        title = stringResource(R.string.dialog_title_invalid_condition_expression),
        modifier = modifier,
        confirmButton = {
            TextButton(onClick = onDiscardClicked) {
                Text(text = stringResource(R.string.button_discard_changes))
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditingClicked) {
                Text(text = stringResource(R.string.button_keep_editing))
            }
        },
    ) {
        Text(
            text = stringResource(R.string.message_invalid_condition_expression),
            style = MaterialTheme.typography.bodyMedium,
        )
        ConditionExpressionText(
            expression = expression,
            modifier = Modifier.padding(top = SmartKlickerTheme.spacing.m),
            conditionText = { index, _ -> conditionAlias(index) },
        )
    }
}

@ComponentPreviews
@Composable
private fun InvalidConditionExpressionAlertPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        Surface {
            InvalidConditionExpressionAlert(
                expression = ConditionExpressionUiState(
                    tokens = listOf(
                        ConditionExpressionUiToken.Operand(0, "Button"),
                        ConditionExpressionUiToken.ClosingParenthesis(isImplicit = false),
                        ConditionExpressionUiToken.Operator(OR),
                        ConditionExpressionUiToken.Operand(1, "Red pixel"),
                    ),
                    connectors = emptyList(),
                    error = ConditionExpressionError.UnopenedClosingParenthesis(0, "Button"),
                ),
                onKeepEditingClicked = {},
                onDiscardClicked = {},
            )
        }
    }
}
