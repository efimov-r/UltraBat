/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

private const val COMMAND_BATTERY = 0x04
private const val ENTRIES_START = 7 // заголовок 4 байта, команда 2, число записей 1
private const val ENTRY_SIZE = 5 // что, 1, процент, состояние, 1

private const val ENTRY_RIGHT = 0x02
private const val ENTRY_LEFT = 0x04
private const val ENTRY_CASE = 0x08

private const val STATE_CHARGING = 0x01
private const val STATE_DISCONNECTED = 0x04 // кейс без наушников внутри: процент — ноль, а не заряд
private const val STATE_CHARGING_OPTIMIZED = 0x05

data class AirPodsBattery(
    val percent: Int,
    val isCharging: Boolean,
)

data class AirPodsCharge(
    val left: AirPodsBattery?,
    val right: AirPodsBattery?,
    val case: AirPodsBattery?,
) {

    fun mergeWith(newer: AirPodsCharge) = AirPodsCharge(
        left = newer.left ?: left,
        right = newer.right ?: right,
        case = newer.case ?: case,
    )

    companion object {

        // Сообщение о заряде по прямому соединению; null — сообщение о другом или в нём нет наушников
        fun parseMessage(message: ByteArray): AirPodsCharge? {
            if (message.size < ENTRIES_START || message.unsigned(0) != 0x04 || message.unsigned(4) != COMMAND_BATTERY) return null

            val batteries = mutableMapOf<Int, AirPodsBattery>()
            for (start in ENTRIES_START..message.size - ENTRY_SIZE step ENTRY_SIZE) {
                val percent = message.unsigned(start + 2)
                val state = message.unsigned(start + 3)
                if (percent > 100 || state == STATE_DISCONNECTED) continue
                val isCharging = state == STATE_CHARGING || state == STATE_CHARGING_OPTIMIZED
                batteries[message.unsigned(start)] = AirPodsBattery(percent, isCharging)
            }

            return AirPodsCharge(batteries[ENTRY_LEFT], batteries[ENTRY_RIGHT], batteries[ENTRY_CASE])
                .takeIf { it.left != null || it.right != null }
        }
    }
}

internal fun ByteArray.unsigned(index: Int): Int = this[index].toInt() and 0xFF