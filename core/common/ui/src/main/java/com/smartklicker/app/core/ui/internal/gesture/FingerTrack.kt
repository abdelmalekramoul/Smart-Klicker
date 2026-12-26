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
package com.smartklicker.app.core.ui.internal.gesture

import android.graphics.PointF

import com.smartklicker.app.core.ui.model.RecordedGestureFingerMotion

import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * The position of a finger at a given time.
 *
 * @param timeMs in the uptime base.
 */
internal data class FingerSample(val timeMs: Long, val x: Float, val y: Float)

/** All the positions of a finger, from its press to its release, as reported by the touch screen. */
internal class FingerTrack(press: FingerSample) {

    constructor(samples: List<FingerSample>) : this(samples.first()) {
        samples.drop(1).forEach(::add)
    }

    private val _samples: MutableList<FingerSample> = mutableListOf(press)
    val samples: List<FingerSample> get() = _samples

    val press: FingerSample get() = _samples.first()
    val last: FingerSample get() = _samples.last()

    /**
     * Input resampling can deliver an event timestamped before the previous one: the time of a finger never goes back,
     * and only the last position of a millisecond is kept. The press is never replaced.
     *
     * A touch screen reports nothing while the finger is still: after a silence, the finger has only left its previous
     * position just before [sample]. Without it, a long press followed by a drag would be a slow move from its start.
     */
    fun add(sample: FingerSample) {
        when {
            sample.timeMs > last.timeMs -> {
                if (sample.timeMs - last.timeMs > STILL_MIN_DURATION_MS && sample.distanceTo(last) > 0f) {
                    _samples.add(last.copy(timeMs = sample.timeMs - REPORT_PERIOD_MS))
                }
                _samples.add(sample)
            }
            sample.timeMs == last.timeMs && _samples.size > 1 -> _samples[_samples.lastIndex] = sample
        }
    }

    /** @return true if the finger never went further than [distancePx] from its press position. */
    fun staysWithin(distancePx: Float): Boolean =
        _samples.all { sample -> sample.distanceTo(press) <= distancePx }

    /** @return the part of this track between [startMs] and [endMs], null if the finger wasn't on the screen. */
    fun between(startMs: Long, endMs: Long): FingerTrack? {
        val from = maxOf(startMs, press.timeMs)
        val to = minOf(endMs, last.timeMs)
        if (from > to || (from == to && press.timeMs != last.timeMs)) return null

        return FingerTrack(
            buildList {
                add(positionAt(from))
                addAll(_samples.filter { sample -> sample.timeMs in (from + 1) until to })
                if (to > from) add(positionAt(to))
            }
        )
    }

    private fun positionAt(timeMs: Long): FingerSample {
        val nextIndex = _samples.indexOfFirst { sample -> sample.timeMs >= timeMs }
        val next = if (nextIndex == -1) last else _samples[nextIndex]
        if (nextIndex <= 0 || next.timeMs == timeMs) return next.copy(timeMs = timeMs)

        return interpolate(_samples[nextIndex - 1], next, timeMs)
    }
}

/**
 * Describes the finger as a short list of motions following it: at any time, the finger replayed from them is within
 * [tolerancePx] of where the user had it, or twice that around the moments it was still. Being bound in time as well as
 * in space, this keeps the speed changes of the finger and not only its path: a scroll launched by a swipe goes as far
 * as the original one.
 *
 * @param isWaitSupported false when a finger can't be held still between two moves, before Android 8. The time spent
 *                        still is then given to the moves around it, to keep the duration of the gesture.
 */
internal fun FingerTrack.toMotions(tolerancePx: Float, isWaitSupported: Boolean): List<RecordedGestureFingerMotion> {
    val keyPoints = samples.withoutReleaseDelay().simplify(tolerancePx)
    val motions = mutableListOf<RecordedGestureFingerMotion>(
        RecordedGestureFingerMotion.Press(keyPoints.first().toPointF())
    )
    /** Where the finger is according to [motions]. */
    var current = keyPoints.first()
    var stillMs = 0L

    for (index in 1..keyPoints.lastIndex) {
        val target = keyPoints[index]
        val durationMs = target.timeMs - keyPoints[index - 1].timeMs

        if (isStill(current, target, durationMs, tolerancePx)) {
            stillMs += durationMs
            continue
        }

        if (stillMs > 0L && isWaitSupported) {
            motions.add(RecordedGestureFingerMotion.Wait(stillMs))
            stillMs = 0L
        }
        motions.add(RecordedGestureFingerMotion.Move(target.toPointF(), durationMs + stillMs))
        current = target
        stillMs = 0L
    }

    if (stillMs > 0L) {
        val lastMotion = motions.last()
        if (isWaitSupported) motions.add(RecordedGestureFingerMotion.Wait(stillMs))
        else if (lastMotion is RecordedGestureFingerMotion.Move)
            motions[motions.lastIndex] = lastMotion.copy(moveToDurationMs = lastMotion.moveToDurationMs + stillMs)
    }

    motions.add(RecordedGestureFingerMotion.Release)
    return motions
}

/**
 * A finger lifted while moving is reported as released a few milliseconds after its last move, at the same position.
 * Android ignores this delay when computing the speed of the finger: it isn't a pause before the release.
 */
private fun List<FingerSample>.withoutReleaseDelay(): List<FingerSample> {
    if (size < 3) return this

    val release = last()
    val lastMove = this[lastIndex - 1]
    val isReleasedInMove = release.distanceTo(lastMove) == 0f
            && release.timeMs - lastMove.timeMs <= RELEASE_DELAY_MAX_MS
            && lastMove.distanceTo(first()) > 0f

    return if (isReleasedInMove) dropLast(1) else this
}

/**
 * Keeps only the samples needed to go back to all the others, within [tolerancePx], when moving at a constant speed
 * between two of them (Douglas-Peucker algorithm, using the distance at the same time instead of the distance to the
 * path).
 */
private fun List<FingerSample>.simplify(tolerancePx: Float): List<FingerSample> {
    if (size <= 2) return this

    val isKept = BooleanArray(size)
    isKept[0] = true
    isKept[lastIndex] = true

    val pendingRanges = ArrayDeque(listOf(0..lastIndex))
    while (pendingRanges.isNotEmpty()) {
        val range = pendingRanges.removeLast()
        val from = this[range.first]
        val to = this[range.last]

        var farthestIndex = -1
        var farthestDistance = tolerancePx
        for (index in range.first + 1 until range.last) {
            val sample = this[index]
            val distance = sample.distanceTo(interpolate(from, to, sample.timeMs))
            if (distance > farthestDistance) {
                farthestIndex = index
                farthestDistance = distance
            }
        }
        if (farthestIndex == -1) continue

        isKept[farthestIndex] = true
        pendingRanges.add(range.first..farthestIndex)
        pendingRanges.add(farthestIndex..range.last)
    }

    return filterIndexed { index, _ -> isKept[index] }
}

/** A finger is never perfectly still: a slow drift is a wait too. */
private fun isStill(from: FingerSample, to: FingerSample, durationMs: Long, tolerancePx: Float): Boolean =
    (from.x.roundToInt() == to.x.roundToInt() && from.y.roundToInt() == to.y.roundToInt())
            || (durationMs >= DRIFT_MIN_DURATION_MS && from.distanceTo(to) <= tolerancePx)

private fun interpolate(from: FingerSample, to: FingerSample, timeMs: Long): FingerSample {
    val progress = (timeMs - from.timeMs).toFloat() / (to.timeMs - from.timeMs)
    return FingerSample(
        timeMs = timeMs,
        x = from.x + (to.x - from.x) * progress,
        y = from.y + (to.y - from.y) * progress,
    )
}

internal fun FingerSample.distanceTo(other: FingerSample): Float =
    hypot(x - other.x, y - other.y)

internal fun FingerSample.toPointF(): PointF =
    PointF(x, y)

/** Longest time between the last move of a finger and its release for the finger to be lifted while moving. */
private const val RELEASE_DELAY_MAX_MS = 20L
/** A short motion is part of a movement, even if the finger doesn't go far. */
private const val DRIFT_MIN_DURATION_MS = 100L
/** The slowest touch screens report a moving finger more often than this. */
private const val STILL_MIN_DURATION_MS = 50L
/** Time taken by the first reported move after a silence, a usual period for a touch screen. */
private const val REPORT_PERIOD_MS = 8L
