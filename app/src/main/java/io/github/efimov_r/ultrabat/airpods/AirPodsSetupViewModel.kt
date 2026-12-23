/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.app.ActivityManager
import android.app.Application
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.efimov_r.ultrabat.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "UltraBat"

class AirPodsSetupViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AirPodsSetupUiState(theme = AirPodsStoreUtil.readTheme(application)))
    val uiState: StateFlow<AirPodsSetupUiState> = _uiState.asStateFlow()

    private var keys: AirPodsKeys? = null
    private var keysJob: Job? = null

    // При каждом показе окна: разрешение, сопряжение и ограничение фона могли поменять в настройках телефона
    fun refresh() {
        val context = getApplication<Application>()
        val isBackgroundRestricted = context.getSystemService(ActivityManager::class.java).isBackgroundRestricted
        _uiState.update { it.copy(isBackgroundRestricted = isBackgroundRestricted) }
        if (!AirPodsUtil.isPermitted(context)) {
            _uiState.update { it.copy(isPermitted = false) }
            return
        }

        val devices = AirPodsUtil.getPairedAirPods(context)
        _uiState.update { it.copy(isPermitted = true, devices = devices) }

        val selected = _uiState.value.selectedAddress
        if (selected != null && devices.any { it.address == selected }) return
        val saved = AirPodsStoreUtil.read(context)?.address
        val device = devices.find { it.address == saved } ?: devices.singleOrNull()
        if (device != null) {
            select(device.address)
        } else {
            keysJob?.cancel()
            keys = null
            _uiState.update { it.copy(selectedAddress = null, keyState = null) }
        }
    }

    fun select(address: String) {
        if (address == _uiState.value.selectedAddress) return
        val saved = AirPodsStoreUtil.read(getApplication())?.takeIf { it.address == address }?.keys

        keysJob?.cancel()
        keys = saved
        _uiState.update { it.copy(selectedAddress = address, keyState = if (saved != null) AirPodsKeyState.READY else null) }
        if (saved == null) loadKeys()
    }

    fun loadKeys() {
        val address = _uiState.value.selectedAddress ?: return
        val context = getApplication<Application>()

        keysJob?.cancel()
        _uiState.update { it.copy(keyState = AirPodsKeyState.LOADING) }
        keysJob = viewModelScope.launch {
            val isConnected = AirPodsUtil.isConnected(context, address)
            keys = if (isConnected) AirPodsLinkUtil.readKeys(context, address) else null
            val keyState = when {
                keys != null -> AirPodsKeyState.READY
                isConnected -> AirPodsKeyState.FAILED
                else -> AirPodsKeyState.NOT_CONNECTED
            }
            _uiState.update { it.copy(keyState = keyState) }
        }
    }

    fun selectTheme(theme: AirPodsTheme) = _uiState.update { it.copy(theme = theme) }

    fun save() {
        val address = _uiState.value.selectedAddress ?: return
        val context = getApplication<Application>()

        Log.i(TAG, "AirPods: виджет настроен, ключи: ${if (keys != null) "есть" else "нет"}")
        AirPodsStoreUtil.saveSetup(context, address, keys, _uiState.value.theme)
        AirPodsReceiver.setEnabled(context, true)
        AirPodsWidget.render(context, isRefreshing = true)
        AirPodsWorker.read(context)
    }
}

data class AirPodsSetupUiState(
    val isPermitted: Boolean = false,
    val devices: List<AirPodsDevice> = emptyList(),
    val selectedAddress: String? = null,
    val keyState: AirPodsKeyState? = null, // null — наушники не выбраны
    val theme: AirPodsTheme = AirPodsTheme.DEFAULT,
    val isBackgroundRestricted: Boolean = false, //телефон запретил приложению фон: расписание не сработает
)

enum class AirPodsKeyState(@StringRes val t: Int) {
    LOADING(R.string.airpods_keys_loading),
    READY(R.string.airpods_keys_ready),
    NOT_CONNECTED(R.string.airpods_keys_not_connected),
    FAILED(R.string.airpods_keys_failed),
}