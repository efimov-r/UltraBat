/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

private const val MESSAGE_SIZE = 27 // тип, длина и 25 байт содержимого
private const val ENCRYPTED_START = 11 // последние 16 байт зашифрованы
private const val NIBBLE_UNKNOWN = 15

private const val STATUS_LEFT_IS_PRIMARY = 0x20
private const val STATUS_IN_CASE = 0x54 // биты 2, 4 и 6: хотя бы один наушник в кейсе

// Заряд из одного BLE-маячка AirPods. Формат сообщения — по исходникам CAPod (GPL-3.0)
data class AirPodsBeacon(
    val model: Int,
    val charge: AirPodsCharge,
) {

    companion object {

        const val APPLE_ID = 0x004C
        const val TYPE_PROXIMITY: Byte = 0x07
        const val PAYLOAD_LENGTH: Byte = 25
        private const val PREFIX_STATUS: Byte = 0x01 // с другим префиксом заряд в открытой части не передаётся

        // encryptionKey — только для своих наушников: чужой маячок расшифруется в мусор
        fun parse(data: ByteArray, encryptionKey: ByteArray?): AirPodsBeacon? {
            if (data.size < MESSAGE_SIZE) return null
            if (data[0] != TYPE_PROXIMITY || data[1] != PAYLOAD_LENGTH || data[2] != PREFIX_STATUS) return null

            val status = data.unsigned(5)
            val pods = data.unsigned(6)
            val flags = data.unsigned(7) shr 4
            val exact = encryptionKey?.let { AirPodsCryptoUtil.decrypt(data.copyOfRange(ENCRYPTED_START, MESSAGE_SIZE), it) }

            val primary = batteryOf(exact?.unsigned(1), pods and 0x0F, flags and 1 != 0)
            val secondary = batteryOf(exact?.unsigned(2), pods shr 4, flags and 2 != 0)
            val case = batteryOf(exact?.unsigned(3), data.unsigned(7) and 0x0F, flags and 4 != 0)
            val isLeftPrimary = status and STATUS_LEFT_IS_PRIMARY != 0

            return AirPodsBeacon(
                model = (data.unsigned(3) shl 8) or data.unsigned(4),
                charge = AirPodsCharge(
                    left = if (isLeftPrimary) primary else secondary,
                    right = if (isLeftPrimary) secondary else primary,
                    case = case.takeIf { status and STATUS_IN_CASE != 0 }, // без наушника внутри заряд кейса — старый
                ),
            )
        }

        private fun batteryOf(exact: Int?, nibble: Int, isCharging: Boolean): AirPodsBattery? {
            val percent = exact?.and(0x7F)
            if (percent != null && percent <= 100) return AirPodsBattery(percent, exact and 0x80 != 0)
            if (nibble == NIBBLE_UNKNOWN) return null
            return AirPodsBattery((nibble * 10).coerceAtMost(100), isCharging)
        }
    }
}