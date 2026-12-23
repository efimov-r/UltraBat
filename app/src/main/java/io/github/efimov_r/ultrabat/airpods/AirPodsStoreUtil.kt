/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

private const val FILE = "airpods"
private const val ADDRESS = "address"
private const val KEY_IDENTITY = "key_identity"
private const val KEY_ENCRYPTION = "key_encryption"
private const val THEME = "theme"
private const val MODEL = "model"
private const val IS_CONNECTED = "is_connected"
private const val IS_FRESH = "is_fresh"
private const val LEFT = "left"
private const val RIGHT = "right"
private const val PODS_AT = "pods_at"
private const val CASE = "case"
private const val CASE_AT = "case_at"

private const val NONE = -1
private const val CHARGING_FLAG = 0x80

data class AirPodsState(
    val address: String,
    val keys: AirPodsKeys?,
    val model: Int?,
    val isConnected: Boolean,
    val isFresh: Boolean, // последнее чтение удалось
    val left: AirPodsBattery?,
    val right: AirPodsBattery?,
    val podsAtMillis: Long,
    val case: AirPodsBattery?,
    val caseAtMillis: Long,
) {
    val isPodsOld: Boolean get() = !isConnected || !isFresh // у отключённых заряд сам не обновляется
    val isCaseOld: Boolean get() = isPodsOld || caseAtMillis != podsAtMillis
}

// Выбранные наушники, их ключи и последний заряд. Только в памяти приложения: резервная копия выключена в манифесте
object AirPodsStoreUtil {

    // null — виджет не настроен
    fun read(context: Context): AirPodsState? {
        val prefs = prefs(context)
        val address = prefs.getString(ADDRESS, null) ?: return null
        val identity = prefs.getString(KEY_IDENTITY, null)?.hexToByteArray()
        val encryption = prefs.getString(KEY_ENCRYPTION, null)?.hexToByteArray()

        return AirPodsState(
            address = address,
            keys = if (identity != null && encryption != null) AirPodsKeys(identity, encryption) else null,
            model = prefs.getInt(MODEL, NONE).takeIf { it != NONE },
            isConnected = prefs.getBoolean(IS_CONNECTED, false),
            isFresh = prefs.getBoolean(IS_FRESH, false),
            left = prefs.getBattery(LEFT),
            right = prefs.getBattery(RIGHT),
            podsAtMillis = prefs.getLong(PODS_AT, 0),
            case = prefs.getBattery(CASE),
            caseAtMillis = prefs.getLong(CASE_AT, 0),
        )
    }

    fun readTheme(context: Context): AirPodsTheme = AirPodsTheme.fromId(prefs(context).getString(THEME, null))

    // Выбрали другие наушники — старый заряд и модель сбрасываются, те же — остаются
    fun saveSetup(context: Context, address: String, keys: AirPodsKeys?, theme: AirPodsTheme) {
        val isSame = prefs(context).getString(ADDRESS, null) == address
        prefs(context).edit(commit = true) {
            if (!isSame) clear()
            putString(THEME, theme.id)
            putBoolean(IS_FRESH, false)
            putString(ADDRESS, address)
            putString(KEY_IDENTITY, keys?.identity?.toHexString()) // null убирает ключ
            putString(KEY_ENCRYPTION, keys?.encryption?.toHexString())
        }
    }

    // Заряд кейса приходит, только когда в нём наушник, — до тех пор остаётся прошлый со своим временем
    fun saveCharge(context: Context, charge: AirPodsCharge) = prefs(context).edit(commit = true) {
        val now = System.currentTimeMillis()
        putInt(LEFT, encode(charge.left))
        putInt(RIGHT, encode(charge.right))
        putLong(PODS_AT, now)
        putBoolean(IS_FRESH, true)
        charge.case?.let {
            putInt(CASE, encode(it))
            putLong(CASE_AT, now)
        }
    }

    fun saveModel(context: Context, model: Int) = prefs(context).edit(commit = true) { putInt(MODEL, model) }

    // Вызывается перед каждым чтением: до нового ответа сохранённый заряд считается старым
    fun saveConnected(context: Context, isConnected: Boolean) = prefs(context).edit(commit = true) {
        putBoolean(IS_CONNECTED, isConnected)
        putBoolean(IS_FRESH, false)
    }

    fun clear(context: Context) = prefs(context).edit(commit = true) { clear() }

    private fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun encode(battery: AirPodsBattery?): Int =
        battery?.let { it.percent or if (it.isCharging) CHARGING_FLAG else 0 } ?: NONE

    private fun SharedPreferences.getBattery(key: String): AirPodsBattery? =
        getInt(key, NONE).takeIf { it != NONE }?.let { AirPodsBattery(it and 0x7F, it and CHARGING_FLAG != 0) }
}