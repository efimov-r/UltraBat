/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.efimov_r.ultrabat.ui.AirPodsSetupScreen
import io.github.efimov_r.ultrabat.ui.theme.UbTheme

// Окно настройки виджета: лаунчер открывает его при добавлении виджета и по долгому нажатию на него
class AirPodsSetupActivity : ComponentActivity() {

    private val viewModel: AirPodsSetupViewModel by viewModels()

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val isDenied = !AirPodsUtil.isPermitted(this)
        if (isDenied && AirPodsUtil.PERMISSIONS.none { shouldShowRequestPermissionRationale(it) }) openAppSettings() // Android больше не спрашивает
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED, resultIntent()) // закрыли без «Готово» — виджет не добавится

        setContent {
            UbTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                AirPodsSetupScreen(
                    state = state,
                    onRequestPermission = { permissions.launch(AirPodsUtil.PERMISSIONS) },
                    onSelect = viewModel::select,
                    onRetry = viewModel::loadKeys,
                    onSelectTheme = viewModel::selectTheme,
                    onOpenSettings = ::openAppSettings,
                    onDone = ::done,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun done() {
        viewModel.save()
        setResult(Activity.RESULT_OK, resultIntent())
        finish()
    }

    private fun resultIntent(): Intent {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        return Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
    }

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }
}