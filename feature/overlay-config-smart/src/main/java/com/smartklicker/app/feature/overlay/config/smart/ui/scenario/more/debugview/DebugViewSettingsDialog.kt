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
package com.smartklicker.app.feature.overlay.config.smart.ui.scenario.more.debugview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel

import com.smartklicker.app.core.common.designsystem.components.cards.ContentCard
import com.smartklicker.app.core.common.designsystem.components.dialogs.DialogDismissIcon
import com.smartklicker.app.core.common.designsystem.components.dialogs.DialogScaffold
import com.smartklicker.app.core.common.designsystem.components.dividers.HorizontalFieldDivider
import com.smartklicker.app.core.common.designsystem.components.fields.SwitchField
import com.smartklicker.app.core.common.designsystem.preview.ScreenPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.common.overlays.navigation.DialogDestination
import com.smartklicker.app.core.common.overlays.navigation.OverlayBackStack
import com.smartklicker.app.feature.overlay.config.smart.R

/** The visibility of each part of the live debug view. Changes are saved immediately. */
internal data object DebugViewSettingsDestination : DialogDestination

@Composable
internal fun DebugViewSettingsScreen(
    backStack: OverlayBackStack,
    viewModel: DebugViewSettingsViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val onBack: () -> Unit = { backStack.popUpTo(inclusive = true) { it === DebugViewSettingsDestination } }
    BackHandler(onBack = onBack)

    DebugViewSettingsDialog(
        uiState = uiState,
        onDismissClicked = dropUnlessResumed(block = onBack),
        onShowEventStatsClicked = viewModel::toggleShowEventStats,
        onShowActionsClicked = viewModel::toggleShowActions,
        onShowHeldFingerClicked = viewModel::toggleShowHeldFinger,
    )
}

/** @param uiState the state of the dialog, null while it is loading. */
@Composable
internal fun DebugViewSettingsDialog(
    uiState: DebugViewSettingsUiState?,
    onDismissClicked: () -> Unit,
    onShowEventStatsClicked: () -> Unit,
    onShowActionsClicked: () -> Unit,
    onShowHeldFingerClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DialogScaffold(
        title = stringResource(R.string.dialog_title_debug_view_settings),
        dismissIcon = DialogDismissIcon.Back,
        onDismissClick = onDismissClicked,
        modifier = modifier,
    ) {
        if (uiState == null) {
            Box(modifier = Modifier.fillMaxWidth().padding(SmartKlickerTheme.spacing.xxl)) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            return@DialogScaffold
        }

        ContentCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SmartKlickerTheme.spacing.l, vertical = SmartKlickerTheme.spacing.xl),
        ) {
            SwitchField(
                title = stringResource(R.string.field_debug_view_show_event_stats_title),
                checked = uiState.showEventStats,
                onCheckedChange = { onShowEventStatsClicked() },
            )

            HorizontalFieldDivider()

            SwitchField(
                title = stringResource(R.string.field_debug_view_show_actions_title),
                checked = uiState.showActions,
                onCheckedChange = { onShowActionsClicked() },
            )

            HorizontalFieldDivider()

            SwitchField(
                title = stringResource(R.string.field_debug_view_show_held_finger_title),
                checked = uiState.showHeldFinger,
                onCheckedChange = { onShowHeldFingerClicked() },
            )
        }
    }
}

@ScreenPreviews
@Composable
private fun DebugViewSettingsDialogPreview() {
    SmartKlickerTheme(dynamicColor = false) {
        DebugViewSettingsDialog(
            uiState = DebugViewSettingsUiState(
                showEventStats = true,
                showActions = false,
                showHeldFinger = true,
            ),
            onDismissClicked = {},
            onShowEventStatsClicked = {},
            onShowActionsClicked = {},
            onShowHeldFingerClicked = {},
        )
    }
}
