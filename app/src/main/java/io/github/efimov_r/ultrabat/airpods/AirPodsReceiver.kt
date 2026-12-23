/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log

private const val TAG = "UltraBat"

// Подключение и отключение Bluetooth-устройств: Android будит приложение сам. Включён, только пока есть виджет
class AirPodsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val isConnected = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
            else -> return
        }
        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        if (device.address != AirPodsStoreUtil.read(context)?.address) return
        val transport = intent.getIntExtra(BluetoothDevice.EXTRA_TRANSPORT, BluetoothDevice.TRANSPORT_AUTO)
        if (transport == BluetoothDevice.TRANSPORT_LE) return // звук идёт по обычному Bluetooth

        Log.i(TAG, "AirPods ${if (isConnected) "подключены" else "отключены"}")
        AirPodsStoreUtil.saveConnected(context, isConnected)
        AirPodsWidget.render(context)
        if (isConnected) AirPodsWorker.onConnected(context) else AirPodsWorker.onDisconnected(context)
    }

    companion object {

        fun setEnabled(context: Context, isEnabled: Boolean) {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, AirPodsReceiver::class.java),
                if (isEnabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}