/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.battery

import android.os.BatteryManager

private const val MIN_LEVEL_FOR_CAPACITY = 10 // ниже оценка ёмкости по уровню слишком грубая

// Состояние аккумулятора в один момент. null — телефон значение не отдаёт
data class BatterySnapshot(
    val levelPercent: Int,
    val status: Int, // BatteryManager.BATTERY_STATUS_*
    val plugged: Int, // BatteryManager.BATTERY_PLUGGED_*, 0 — не подключено
    val health: Int, // BatteryManager.BATTERY_HEALTH_*
    val voltageMv: Int,
    val temperatureC: Float,
    val currentMa: Int?, // плюс — в аккумулятор, минус — из него
    val chargeCounterMah: Int?, // оставшийся заряд
    val chargeTimeRemainingMs: Long?,
    val isFastCharging: Boolean?, // только Samsung
    val thermalStatus: Int, // PowerManager.THERMAL_STATUS_*
) {

    val isPlugged: Boolean get() = plugged != 0

    val isCharging: Boolean get() = status == BatteryManager.BATTERY_STATUS_CHARGING

    val powerW: Float? get() = currentMa?.let { voltageMv * it / 1_000_000f }

    // Реальная ёмкость: оставшийся заряд ÷ уровень
    val capacityMah: Int?
        get() = chargeCounterMah?.takeIf { levelPercent >= MIN_LEVEL_FOR_CAPACITY }?.let { it * 100 / levelPercent }

    // Скорость зарядки или разрядки по текущему току: процентов ёмкости в час
    val chargeRatePercentPerHour: Float?
        get() {
            val current = currentMa ?: return null
            val capacity = capacityMah ?: return null
            return current * 100f / capacity
        }
}