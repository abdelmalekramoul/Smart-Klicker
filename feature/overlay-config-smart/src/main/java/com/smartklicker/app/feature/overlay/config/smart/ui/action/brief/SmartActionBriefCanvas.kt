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
package com.smartklicker.app.feature.overlay.config.smart.ui.action.brief

import android.graphics.Bitmap
import android.graphics.PointF

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import com.smartklicker.app.core.common.designsystem.preview.ScreenPreviews
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.domain.model.condition.ScreenCondition
import com.smartklicker.app.core.ui.composable.brief.ClickBriefVisualization
import com.smartklicker.app.core.ui.composable.brief.GestureBriefVisualization
import com.smartklicker.app.core.ui.composable.brief.IconBriefVisualization
import com.smartklicker.app.core.ui.composable.brief.PauseBriefVisualization
import com.smartklicker.app.core.ui.model.GestureAnimationSegment
import com.smartklicker.app.core.ui.model.GestureDescription
import com.smartklicker.app.core.ui.model.GestureFingerPath
import com.smartklicker.app.core.ui.model.GestureWaypoint
import com.smartklicker.app.core.ui.model.GestureWaypointCondition
import com.smartklicker.app.feature.overlay.config.smart.domain.model.action.ActionBriefVisualization
import com.smartklicker.app.feature.overlay.config.smart.ui.condition.item.ScreenConditionThumbnail

@Composable
internal fun SmartActionBriefCanvas(
    visualization: ActionBriefVisualization,
    animate: Boolean,
    bitmapProvider: suspend (ScreenCondition.Image) -> Bitmap?,
    modifier: Modifier = Modifier,
) {
    when (visualization) {
        is ActionBriefVisualization.Click -> ClickBriefVisualization(
            position = visualization.position,
            pressDurationMs = visualization.pressDurationMs,
            animate = animate,
            modifier = modifier,
            clickedContent = visualization.condition?.let { condition ->
                {
                    ScreenConditionThumbnail(
                        visualization = condition,
                        bitmapProvider = bitmapProvider,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(ClickedConditionSize)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                }
            },
        )

        is ActionBriefVisualization.Gesture ->
            GestureBriefVisualization(visualization.description, animate, modifier)
        is ActionBriefVisualization.Pause ->
            PauseBriefVisualization(visualization.durationMs, animate, modifier)
        is ActionBriefVisualization.Icon ->
            IconBriefVisualization(visualization.icon, modifier)
    }
}

private val ClickedConditionSize = 96.dp

@ScreenPreviews
@Composable
private fun SmartActionBriefCanvasGesturePreview() {
    SmartKlickerTheme(dynamicColor = false) {
        SmartActionBriefCanvas(
            visualization = ActionBriefVisualization.Gesture(
                GestureDescription(
                    fingers = listOf(
                        GestureFingerPath(
                            waypoints = listOf(
                                GestureWaypoint(PointF(200f, 400f)),
                                GestureWaypoint(
                                    position = PointF(700f, 900f),
                                    condition = GestureWaypointCondition(label = "Victory"),
                                ),
                            ),
                            durationMs = 500,
                            animationSegments = listOf(GestureAnimationSegment.Move(0, 1, 500)),
                        ),
                        GestureFingerPath(
                            waypoints = listOf(GestureWaypoint(PointF(300f, 1400f))),
                            isHeld = true,
                        ),
                    ),
                    totalDurationMs = 500,
                ),
            ),
            animate = false,
            bitmapProvider = { null },
            modifier = Modifier.background(Color.DarkGray),
        )
    }
}
