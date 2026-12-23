/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.bluetooth.BluetoothSocketSettings
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.hiddenapibypass.HiddenApiBypass

private const val TAG = "UltraBat"
private const val PSM = 0x1001
private const val KEYS_TIMEOUT_MILLIS = 10_000L
private const val CHARGE_TIMEOUT_MILLIS = 1500L // обычно ответ приходит за 0,2–0,6 с
private const val CHARGE_ATTEMPTS = 6
private const val CHARGE_PAUSE_MILLIS = 500L
private const val BUFFER_SIZE = 2048

private const val KEYS_START = 7 // заголовок 4 байта, команда 2, число ключей 1
private const val COMMAND_KEYS: Byte = 0x31
private const val KEY_IDENTITY = 0x01
private const val KEY_ENCRYPTION = 0x04
private const val KEY_SIZE = 16

class AirPodsKeys(
    val identity: ByteArray,
    val encryption: ByteArray,
)

// Прямое соединение L2CAP с подключёнными AirPods: заряд с точностью 1 % и ключи. Нужен Android с исправлением
// Bluetooth: на Samsung — One UI 9 (Android 17). Порядок сообщений — по исходникам CAPod (GPL-3.0)
object AirPodsLinkUtil {

    private val START = listOf(
        "00000400010002000000000000000000", // начало сеанса
        "040004000f00ffffefff", // подписка на сообщения: заряд приходит сам
        "040004000f00ffffffff",
        "040004004d00d700000000000000", // расширенные возможности
    )
    private const val KEYS_REQUEST = "0400040030000500"

    suspend fun readKeys(context: Context, address: String): AirPodsKeys? =
        request(context, address, "ключи", KEYS_TIMEOUT_MILLIS, START + KEYS_REQUEST, ::parseKeys)

    // Сразу после подключения наушники могут не ответить, поэтому несколько коротких попыток
    suspend fun readCharge(context: Context, address: String): AirPodsCharge? {
        repeat(CHARGE_ATTEMPTS) { attempt ->
            if (attempt > 0) delay(CHARGE_PAUSE_MILLIS)
            request(context, address, "заряд", CHARGE_TIMEOUT_MILLIS, START, AirPodsCharge::parseMessage)?.let { return it }
        }
        return null
    }

    @SuppressLint("MissingPermission") // разрешение проверяют окно настройки и AirPodsWorker
    private suspend fun <T : Any> request(
        context: Context,
        address: String,
        name: String,
        timeoutMillis: Long,
        messages: List<String>,
        parse: (ByteArray) -> T?,
    ): T? = withContext(Dispatchers.IO) {
        val adapter = context.getSystemService(BluetoothManager::class.java).adapter?.takeIf { it.isEnabled }
            ?: return@withContext null
        val socket = runCatching { createSocket(adapter.getRemoteDevice(address)) }
            .onFailure { Log.w(TAG, "AirPods, $name: соединение не создано", it) }
            .getOrNull() ?: return@withContext null

        val watchdog = launch {
            try {
                delay(timeoutMillis)
            } finally {
                runCatching { socket.close() } // connect и read прерываются только закрытием
            }
        }

        try {
            socket.connect()
            messages.forEach {
                socket.outputStream.write(it.hexToByteArray())
                socket.outputStream.flush()
            }
            val answer = readAnswer(socket, parse)
            Log.i(TAG, "AirPods, $name по прямому соединению: ${if (answer != null) "получено" else "ответа нет"}")
            answer
        } catch (e: Exception) {
            Log.w(TAG, "AirPods, $name по прямому соединению: ошибка, ${e.message}") // без стека: попыток несколько
            null
        } finally {
            watchdog.cancel()
            runCatching { socket.close() }
        }
    }

    private fun <T : Any> readAnswer(socket: BluetoothSocket, parse: (ByteArray) -> T?): T? {
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val size = socket.inputStream.read(buffer) // одно чтение — одно сообщение
            if (size < 0) return null
            parse(buffer.copyOf(size))?.let { return it }
        }
    }

    private fun parseKeys(message: ByteArray): AirPodsKeys? {
        if (message.size < KEYS_START || message[0] != 0x04.toByte() || message[4] != COMMAND_KEYS) return null

        val keys = mutableMapOf<Int, ByteArray>()
        var offset = KEYS_START
        while (offset + 4 <= message.size) { // тип, 0, длина, 0, ключ
            val size = message[offset + 2].toInt() and 0xFF
            val start = offset + 4
            if (start + size > message.size) break
            if (size == KEY_SIZE) keys[message[offset].toInt()] = message.copyOfRange(start, start + size)
            offset = start + size
        }

        return AirPodsKeys(keys[KEY_IDENTITY] ?: return null, keys[KEY_ENCRYPTION] ?: return null)
    }

    private fun createSocket(device: BluetoothDevice): BluetoothSocket {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            runCatching { createPublicSocket(device) }.onSuccess { return it }
        }
        HiddenApiBypass.addHiddenApiExemptions("Landroid/bluetooth/")
        return BluetoothDevice::class.java
            .getDeclaredMethod("createInsecureL2capSocket", Int::class.javaPrimitiveType)
            .invoke(device, PSM) as BluetoothSocket
    }

    // По документации публичный способ — только для BLE, поэтому отказ здесь ожидаем
    @SuppressLint("MissingPermission", "WrongConstant", "Range")
    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    private fun createPublicSocket(device: BluetoothDevice): BluetoothSocket = device.createUsingSocketSettings(
        BluetoothSocketSettings.Builder()
            .setSocketType(BluetoothSocket.TYPE_L2CAP)
            .setL2capPsm(PSM)
            .build(),
    )
}