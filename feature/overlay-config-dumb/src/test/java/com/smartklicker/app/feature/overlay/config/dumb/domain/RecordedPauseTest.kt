/*
 * Copyright (C) 2026 Smart Klicker contributors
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
package com.smartklicker.app.feature.overlay.config.dumb.domain

import android.graphics.PointF
import android.os.Build

import com.smartklicker.app.core.ui.model.RecordedGesture
import com.smartklicker.app.core.ui.model.RecordedTouch

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class RecordedPauseTest {

    @Test
    fun sameDurations_isTheUntouchedTime() {
        assertEquals(1_234L, getPauseDurationMsBetween(touch(0L, 50L), touch(1_284L, 50L)))
    }

    @Test
    fun afterALongTouch_removesTheTimeSpentWaitingForItsReplay() {
        // 2s for the application to receive the long press, then 1s
        assertEquals(1_050L, getPauseDurationMsBetween(touch(0L, 2_000L), touch(5_000L, 50L)))
    }

    @Test
    fun afterALongTouch_userNotWaitingForItsReplay_isTheUntouchedTime() {
        assertEquals(500L, getPauseDurationMsBetween(touch(0L, 2_000L), touch(2_500L, 50L)))
    }

    @Test
    fun beforeALongTouch_isTheUntouchedTime() {
        assertEquals(1_000L, getPauseDurationMsBetween(touch(0L, 50L), touch(1_050L, 2_000L)))
    }

    @Test
    fun betweenTaps_isTheUntouchedTime_evenIfTheyAreNotPerformedInTheSameWay() {
        assertEquals(120L, getPauseDurationMsBetween(touch(0L, 80L), touch(200L, 50L)))
        assertEquals(120L, getPauseDurationMsBetween(touch(0L, 80L), touch(200L, 50L, isAlreadyPerformed = true)))
    }

    @Test
    fun afterASystemGesture_isTheUntouchedTime() {
        assertEquals(
            750L,
            getPauseDurationMsBetween(touch(0L, 250L, isAlreadyPerformed = true), touch(1_000L, 50L)),
        )
    }

    @Test
    fun noTimeBetweenTouches_isZero() {
        assertEquals(0L, getPauseDurationMsBetween(touch(0L, 1_000L), touch(1_000L, 50L)))
        assertEquals(0L, getPauseDurationMsBetween(touch(0L, 1_000L), touch(900L, 50L)))
    }

    private fun touch(startTimeMs: Long, durationMs: Long, isAlreadyPerformed: Boolean = false): RecordedTouch =
        RecordedTouch(startTimeMs, RecordedGesture.Click(PointF(1f, 2f), durationMs), isAlreadyPerformed)
}
