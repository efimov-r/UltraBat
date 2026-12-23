/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val TAG = "UltraBat"
private const val READ_MILLIS = 8000L
private const val COLLECT_MILLIS = 2000L // после первого маячка: дождаться второго наушника и кейса
private const val MIN_RSSI = -80 // без ключей: дальше — скорее всего, чужие
private const val PROFILE_MILLIS = 3000L

private val SERVICE_UUIDS = setOf("74ec2172-0bad-4d01-8f77-997b2be0722a", "2a72e02b-7b99-778f-014d-ad0b7221ec74")

// AirPods 1–5 и Pro; у Max нет левого, правого и кейса
private val EARBUD_MODELS =
    setOf(0x0220, 0x0F20, 0x1320, 0x1920, 0x1B20, 0x3620, 0x3020, 0x0E20, 0x1420, 0x2420, 0x2720)

private class Found(val address: String, val rssi: Int, val beacon: AirPodsBeacon)

data class AirPodsDevice(
    val address: String,
    val name: String,
)

@SuppressLint("MissingPermission") // разрешения проверяет isPermitted
object AirPodsUtil {

    val PERMISSIONS = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)

    fun isPermitted(context: Context): Boolean =
        PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    fun getPairedAirPods(context: Context): List<AirPodsDevice> {
        val adapter = context.getSystemService(BluetoothManager::class.java).adapter ?: return emptyList()
        return adapter.bondedDevices.orEmpty()
            .filter { it.isAirPods() }
            .map { AirPodsDevice(it.address, it.alias ?: it.name ?: it.address) }
    }

    private fun BluetoothDevice.isAirPods(): Boolean =
        uuids.orEmpty().any { it.toString() in SERVICE_UUIDS } || name.orEmpty().contains("AirPods", ignoreCase = true)

    suspend fun isConnected(context: Context, address: String): Boolean =
        isProfileConnected(context, address, BluetoothProfile.A2DP) || isProfileConnected(context, address, BluetoothProfile.HEADSET)

    private suspend fun isProfileConnected(context: Context, address: String, profile: Int): Boolean {
        val adapter = context.getSystemService(BluetoothManager::class.java).adapter?.takeIf { it.isEnabled } ?: return false

        return withTimeoutOrNull(PROFILE_MILLIS) {
            suspendCancellableCoroutine { continuation ->
                val listener = object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(id: Int, proxy: BluetoothProfile) {
                        val isConnected = proxy.connectedDevices.any { it.address == address }
                        adapter.closeProfileProxy(id, proxy)
                        if (continuation.isActive) continuation.resume(isConnected)
                    }

                    override fun onServiceDisconnected(id: Int) = Unit
                }
                if (!adapter.getProfileProxy(context, listener, profile)) continuation.resume(false)
            }
        } == true
    }

    // Слушает маячки несколько секунд. С ключами — только свои наушники, без ключей — самый сильный сигнал
    suspend fun readBeacon(context: Context, keys: AirPodsKeys?, model: Int?): AirPodsBeacon? {
        val adapter = context.getSystemService(BluetoothManager::class.java).adapter?.takeIf { it.isEnabled } ?: return null
        val scanner = adapter.bluetoothLeScanner ?: return null
        val found = mutableListOf<Found>()
        var firstAt = 0L

        withTimeoutOrNull(READ_MILLIS) {
            scan(scanner).mapNotNull { accept(it, keys, model) }.firstOrNull {
                if (found.isEmpty()) firstAt = SystemClock.elapsedRealtime()
                found += it
                SystemClock.elapsedRealtime() - firstAt >= COLLECT_MILLIS
            }
        }
        Log.i(TAG, "AirPods: маячков ${found.size}")

        val own = if (keys != null) found else found.groupBy { it.address }.values.maxByOrNull { list -> list.map { it.rssi }.average() }
        return own?.map { it.beacon }?.reduceOrNull { old, new -> AirPodsBeacon(new.model, old.charge.mergeWith(new.charge)) }
    }

    private fun accept(result: ScanResult, keys: AirPodsKeys?, model: Int?): Found? {
        val data = result.scanRecord?.getManufacturerSpecificData(AirPodsBeacon.APPLE_ID) ?: return null
        val address = result.device.address
        if (keys != null && !AirPodsCryptoUtil.isOwnAddress(address, keys.identity)) return null
        val beacon = AirPodsBeacon.parse(data, keys?.encryption) ?: return null

        if (keys == null) {
            if (result.rssi < MIN_RSSI || beacon.model !in EARBUD_MODELS) return null
            if (model != null && beacon.model != model) return null
        }
        return Found(address, result.rssi, beacon)
    }

    private fun scan(scanner: BluetoothLeScanner): Flow<ScanResult> = callbackFlow {
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                trySend(result)
            }

            override fun onScanFailed(errorCode: Int) {
                Log.w(TAG, "AirPods: приём не запустился, код $errorCode")
                close()
            }
        }
        val filter = ScanFilter.Builder() // без фильтра Android не ищет при выключенном экране
            .setManufacturerData(
                AirPodsBeacon.APPLE_ID,
                byteArrayOf(AirPodsBeacon.TYPE_PROXIMITY, AirPodsBeacon.PAYLOAD_LENGTH),
                byteArrayOf(-1, -1),
            )
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_BALANCED) // LOW_LATENCY может мешать звуку в наушниках
            .build()

        scanner.startScan(listOf(filter), settings, callback)
        awaitClose { runCatching { scanner.stopScan(callback) } } // Bluetooth могли выключить
    }
}