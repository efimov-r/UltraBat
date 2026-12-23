/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.annotation.SuppressLint
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

private const val BLOCK_SIZE = 16
private const val HASH_SIZE = 3

object AirPodsCryptoUtil {

    fun decrypt(block: ByteArray, key: ByteArray): ByteArray = aes(Cipher.DECRYPT_MODE, key, block)

    // Случайный адрес маячка: три байта случайные, три — их хеш по identity key. Сошлось — наушники свои.
    // Обратный порядок байтов адреса встречается на части телефонов (по исходникам CAPod)
    fun isOwnAddress(address: String, identityKey: ByteArray): Boolean {
        val octets = address.split(":").map { it.toInt(16).toByte() }.toByteArray()
        return isResolved(octets, identityKey) || isResolved(octets.reversedArray(), identityKey)
    }

    private fun isResolved(octets: ByteArray, identityKey: ByteArray): Boolean {
        if (octets[0].toInt() and 0xC0 != 0x40) return false // не адрес, который проверяется ключом
        val block = ByteArray(BLOCK_SIZE)
        octets.copyInto(block, BLOCK_SIZE - HASH_SIZE, 0, HASH_SIZE)

        val hash = aes(Cipher.ENCRYPT_MODE, identityKey.reversedArray(), block)
        return hash.copyOfRange(BLOCK_SIZE - HASH_SIZE, BLOCK_SIZE).contentEquals(octets.copyOfRange(HASH_SIZE, octets.size))
    }

    @SuppressLint("GetInstance") // ECB задан протоколом, блок всегда один
    private fun aes(mode: Int, key: ByteArray, block: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(mode, SecretKeySpec(key, "AES"))
        return cipher.doFinal(block)
    }
}