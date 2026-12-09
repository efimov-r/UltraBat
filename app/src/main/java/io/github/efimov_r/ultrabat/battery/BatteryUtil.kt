/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager

object BatteryUtil {

    private const val SAMSUNG_FAST_CHARGER_EXTRA = "hv_charger"

    private val isCurrentInMilliAmps = Build.MANUFACTURER.equals("samsung", ignoreCase = true) // Samsung отдаёт CURRENT_NOW в мА, а не в мкА

    // Без разрешений: sticky intent ACTION_BATTERY_CHANGED и BatteryManager. null — системы нет ответа
    fun read(context: Context): BatterySnapshot? {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val batteryManager = context.getSystemService(BatteryManager::class.java)
        val powerManager = context.getSystemService(PowerManager::class.java)

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val currentRaw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val counterRaw = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) // мкА·ч
        val timeToFull = batteryManager.computeChargeTimeRemaining() // -1 — неизвестно

        return BatterySnapshot(
            levelPercent = if (level < 0 || scale <= 0) 0 else level * 100 / scale,
            status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN),
            plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
            health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN),
            voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0),
            temperatureC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
            currentMa = currentRaw.takeIf { it != Int.MIN_VALUE }?.let { if (isCurrentInMilliAmps) it else it / 1000 },
            chargeCounterMah = counterRaw.takeIf { it > 0 }?.let { it / 1000 },
            chargeTimeRemainingMs = timeToFull.takeIf { it > 0 },
            isFastCharging = intent.extras?.let { fastChargerOf(it) },
            thermalStatus = powerManager.currentThermalStatus,
        )
    }

    // Тип значения Samsung не документирован: принимаем и Boolean, и число
    @Suppress("DEPRECATION")
    private fun fastChargerOf(extras: Bundle): Boolean? = when (val value = extras.get(SAMSUNG_FAST_CHARGER_EXTRA)) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        else -> null
    }
}