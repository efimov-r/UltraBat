/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.efimov_r.ultrabat.ui.BatteryScreen
import io.github.efimov_r.ultrabat.ui.theme.UbTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BatteryViewModel by viewModels()

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.startMeasure() // без разрешения замер тоже идёт, только итога в уведомлении не будет
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            UbTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val measure by viewModel.measure.collectAsStateWithLifecycle()

                BatteryScreen(
                    state = state,
                    measure = measure,
                    onStartMeasure = ::startMeasure,
                    onCancelMeasure = viewModel::cancelMeasure,
                    onCloseMeasure = viewModel::closeMeasure,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onScreenShown()
    }

    private fun startMeasure() {
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            viewModel.startMeasure()
        } else {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) // после двух отказов Android не спрашивает
        }
    }
}