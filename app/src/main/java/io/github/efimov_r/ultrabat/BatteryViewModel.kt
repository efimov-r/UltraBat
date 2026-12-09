/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.efimov_r.ultrabat.battery.BatterySnapshot
import io.github.efimov_r.ultrabat.battery.BatteryUtil
import io.github.efimov_r.ultrabat.measure.MeasureHolder
import io.github.efimov_r.ultrabat.measure.MeasureService
import io.github.efimov_r.ultrabat.measure.MeasureState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

private const val TAG = "UltraBat"
private const val UPDATE_MILLIS = 1000L
private const val AVERAGE_SAMPLES = 10 // среднее за 10 с

class BatteryViewModel(application: Application) : AndroidViewModel(application) {

    // Опрос раз в секунду идёт, только пока экран виден: WhileSubscribed останавливает его, когда приложение свёрнуто
    val uiState: StateFlow<BatteryUiState> = flow {
        val recent = ArrayDeque<Float>()
        var lastPlugged: Int? = null

        while (true) {
            val snapshot = BatteryUtil.read(application)
            if (snapshot?.plugged != lastPlugged) recent.clear() // подключили или отключили — старое среднее не годится
            lastPlugged = snapshot?.plugged
            snapshot?.powerW?.let {
                recent.addLast(it)
                if (recent.size > AVERAGE_SAMPLES) recent.removeFirst()
            }

            emit(BatteryUiState(snapshot, recent.takeIf { it.size > 1 }?.average()?.toFloat()))
            delay(UPDATE_MILLIS)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), BatteryUiState(BatteryUtil.read(application), null))

    val measure: StateFlow<MeasureState> = MeasureHolder.state

    fun startMeasure() {
        if (measure.value.isRunning) return
        Log.i(TAG, "Замер запущен")
        MeasureService.start(getApplication())
    }

    fun cancelMeasure() {
        MeasureService.cancel(getApplication())
    }

    // Окно с итогом или ошибкой закрыли — итог больше не нужен ни на экране, ни в уведомлении
    fun closeMeasure() {
        if (measure.value.isRunning) return
        MeasureHolder.set(MeasureState.Idle)
        MeasureService.cancelResultNotification(getApplication())
    }

    fun onScreenShown() {
        if (!measure.value.isRunning) MeasureService.cancelResultNotification(getApplication())
    }
}

data class BatteryUiState(
    val snapshot: BatterySnapshot?,
    val averagePowerW: Float?,
)