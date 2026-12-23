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
package com.smartklicker.app.feature.overlay.config.smart.domain.usecase.condition

import android.graphics.Bitmap

import com.smartklicker.app.core.base.di.Dispatcher
import com.smartklicker.app.core.base.di.HiltCoroutineDispatchers.IO
import com.smartklicker.app.core.bitmaps.BitmapRepository
import com.smartklicker.app.core.domain.extensions.getConditionBitmap
import com.smartklicker.app.core.domain.model.condition.ScreenCondition

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Loads the bitmap of an image condition, from the caller coroutine. */
class GetImageConditionBitmapUseCase @Inject constructor(
    @param:Dispatcher(IO) private val ioDispatcher: CoroutineDispatcher,
    private val bitmapRepository: BitmapRepository,
) {

    /** @return the bitmap of the condition, or null if it can't be loaded. */
    suspend operator fun invoke(condition: ScreenCondition.Image): Bitmap? =
        withContext(ioDispatcher) {
            bitmapRepository.getConditionBitmap(condition)
        }
}
