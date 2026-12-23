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
package com.smartklicker.app.localservice.projection

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

import com.smartklicker.app.R
import com.smartklicker.app.core.common.designsystem.theme.SmartKlickerTheme
import com.smartklicker.app.core.display.recorder.ScreenCaptureRequest
import com.smartklicker.app.core.settings.domain.SettingsRepository
import com.smartklicker.app.core.ui.errors.NoMediaProjectionDialog

import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Shows the MediaProjection consent for a scenario switch started from the overlay, and gives its result to the
 * [MediaProjectionConsentRequester]. Not exported, it is started with its class: safe with the obfuscated builds.
 */
@AndroidEntryPoint
class MediaProjectionConsentActivity : AppCompatActivity() {

    companion object {
        fun getStartIntent(context: Context): Intent =
            Intent(context, MediaProjectionConsentActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    @Inject lateinit var consentRequester: MediaProjectionConsentRequester
    @Inject lateinit var settingsRepository: SettingsRepository

    // Registered on each creation, unlike MediaProjectionRequest listeners: the result reaches a recreated activity.
    private val screenCaptureRequest: ScreenCaptureRequest = ScreenCaptureRequest(this, ::onProjectionResult)

    private var isUnsupportedDeviceDialogVisible by mutableStateOf(false)
    private var isResultSent: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            SmartKlickerTheme {
                if (isUnsupportedDeviceDialogVisible) NoMediaProjectionDialog(onDismissed = { finishWithResult(null) })
            }
        }

        if (savedInstanceState == null) requestProjection()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) sendResult(null)
    }

    private fun requestProjection() {
        if (!screenCaptureRequest.launch(settingsRepository.isEntireScreenCaptureForced())) {
            isUnsupportedDeviceDialogVisible = true
        }
    }

    private fun onProjectionResult(resultCode: Int, data: Intent?) {
        if (resultCode == Activity.RESULT_OK && data != null) {
            finishWithResult(MediaProjectionConsent(resultCode, data))
        } else {
            Toast.makeText(this, R.string.toast_denied_screen_sharing_permission, Toast.LENGTH_SHORT).show()
            finishWithResult(null)
        }
    }

    private fun finishWithResult(consent: MediaProjectionConsent?) {
        sendResult(consent)
        finish()
    }

    private fun sendResult(consent: MediaProjectionConsent?) {
        if (isResultSent) return
        isResultSent = true
        consentRequester.onConsentResult(consent)
    }
}
