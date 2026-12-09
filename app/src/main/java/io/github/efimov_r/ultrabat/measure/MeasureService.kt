/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.measure

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import io.github.efimov_r.ultrabat.MainActivity
import io.github.efimov_r.ultrabat.R
import io.github.efimov_r.ultrabat.battery.BatterySnapshot
import io.github.efimov_r.ultrabat.battery.BatteryUtil
import io.github.efimov_r.ultrabat.battery.FormatUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private const val TAG = "UltraBat"
private const val CHANNEL_ID = "measure"
private const val NOTIFICATION_ID = 1
private const val SETTLE_SECONDS = 5 // ток выходит на режим после выключения экрана
private const val SAMPLE_SECONDS = 20
private const val MIN_SAMPLES = 5
private const val WAKE_LOCK_MILLIS = 60_000L
private const val VIBRATE_MILLIS = 400L

// Короткая служба (shortService, до 3 минут) только на время замера: ждёт выключения экрана, держит процессор,
// раз в секунду читает ток, в конце вибрирует и показывает итог в уведомлении. Потом останавливается.
// На зарядке меряет ток зарядки, без неё — расход; режим фиксируется при старте
class MeasureService : Service() {

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val isScreenOff = MutableStateFlow(false)
    private var job: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var isReceiverRegistered = false
    private var isFinished = false
    private var isPlugged = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            isScreenOff.value = intent.action == Intent.ACTION_SCREEN_OFF
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            Log.i(TAG, "Замер отменён")
            job?.cancel()
            finish(MeasureState.Idle)
            return START_NOT_STICKY
        }
        if (job?.isActive == true) return START_NOT_STICKY

        isFinished = false
        isPlugged = BatteryUtil.read(this)?.isPlugged == true
        createChannel()
        startForeground(
            NOTIFICATION_ID,
            notification(
                getString(if (isPlugged) R.string.measure_notification_waiting else R.string.measure_notification_waiting_drain),
                null,
                isOngoing = true,
            ),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE,
        )

        isScreenOff.value = !getSystemService(PowerManager::class.java).isInteractive
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        isReceiverRegistered = true

        Log.i(TAG, "Замер ${if (isPlugged) "зарядки" else "расхода"}: ждём выключения экрана")
        job = scope.launch { finish(measure()) }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) {
        Log.w(TAG, "Система прервала замер")
        job?.cancel()
        finish(MeasureState.Failed(MeasureFailure.TIMEOUT))
    }

    override fun onTimeout(startId: Int, fgsType: Int) = onTimeout(startId)

    override fun onDestroy() {
        releaseResources()
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun measure(): MeasureState {
        for (left in WAIT_SECONDS downTo 1) {
            if (isScreenOff.value) break
            MeasureHolder.set(MeasureState.WaitingScreenOff(left))
            withTimeoutOrNull(1000) { isScreenOff.first { it } }
        }
        if (!isScreenOff.value) return MeasureState.Failed(MeasureFailure.SCREEN_NOT_OFF)

        Log.i(TAG, "Экран выключен, замер")
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "UltraBat:measure")
            .apply { acquire(WAKE_LOCK_MILLIS) }
        val running = getString(if (isPlugged) R.string.measure_notification_running else R.string.measure_notification_running_drain)
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(running, null, isOngoing = true))
        val result = sample()
        if (result !is MeasureState.Failed || result.reason != MeasureFailure.SCREEN_ON_EARLY) vibrate() // экран выключен — даём знать
        return result
    }

    private suspend fun sample(): MeasureState {
        val total = SETTLE_SECONDS + SAMPLE_SECONDS
        val currents = mutableListOf<Int>()
        val powers = mutableListOf<Float>()
        var last: BatterySnapshot? = null

        for (second in 1..total) {
            MeasureHolder.set(MeasureState.Measuring(second - 1, total))
            delay(1000)
            if (!isScreenOff.value) break
            val snapshot = BatteryUtil.read(this) ?: continue
            if (snapshot.isPlugged != isPlugged) {
                return MeasureState.Failed(if (isPlugged) MeasureFailure.UNPLUGGED else MeasureFailure.PLUGGED) // режим сменился — замер не годится
            }
            if (second <= SETTLE_SECONDS) continue
            val current = snapshot.currentMa ?: continue
            currents += current
            powers += snapshot.voltageMv * current / 1_000_000f
            last = snapshot
        }
        Log.i(TAG, "Замер: ${currents.size} значений")

        if (currents.size < MIN_SAMPLES || last == null) {
            return MeasureState.Failed(if (isScreenOff.value) MeasureFailure.NO_CURRENT else MeasureFailure.SCREEN_ON_EARLY)
        }
        return MeasureState.Done(
            isPlugged = isPlugged,
            averageW = powers.average().toFloat(),
            minW = powers.min(),
            maxW = powers.max(),
            averageMa = currents.average().roundToInt(),
            seconds = currents.size,
            voltageMv = last.voltageMv,
            temperatureC = last.temperatureC,
            finishedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun finish(state: MeasureState) {
        if (isFinished) return // onTimeout на Android 15+ может прийти дважды
        isFinished = true
        MeasureHolder.set(state)
        releaseResources()

        if (state is MeasureState.Done) {
            val titleRes = if (state.isPlugged) R.string.measure_notification_result else R.string.measure_notification_result_drain
            val title = getString(titleRes, w(state.averageW))
            val text = getString(R.string.measure_result_details, w(state.minW), w(state.maxW), state.seconds)
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(title, text, isOngoing = false))
            stopForeground(STOP_FOREGROUND_DETACH) // итог остаётся в уведомлении и на экране блокировки
        } else {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        Log.i(TAG, "Замер окончен: $state")
        stopSelf()
    }

    private fun w(value: Float): String = getString(R.string.value_w, FormatUtil.decimal(value, 2, isSigned = true))

    private fun releaseResources() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        if (isReceiverRegistered) {
            unregisterReceiver(screenReceiver)
            isReceiverRegistered = false
        }
    }

    private fun vibrate() {
        val vibrator = getSystemService(VibratorManager::class.java).defaultVibrator
        vibrator.vibrate(
            VibrationEffect.createOneShot(VIBRATE_MILLIS, VibrationEffect.DEFAULT_AMPLITUDE),
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
        )
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.measure_channel), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun notification(title: String, text: String?, isOngoing: Boolean): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.notification_icon)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(isOngoing)
            .setAutoCancel(!isOngoing)
            .build()
    }

    companion object {

        const val ACTION_CANCEL = "io.github.efimov_r.ultrabat.action.CANCEL_MEASURE"
        const val WAIT_SECONDS = 30

        fun start(context: Context) {
            MeasureHolder.set(MeasureState.WaitingScreenOff(WAIT_SECONDS))
            context.startForegroundService(Intent(context, MeasureService::class.java))
        }

        fun cancel(context: Context) {
            context.startService(Intent(context, MeasureService::class.java).setAction(ACTION_CANCEL))
        }

        // Итог прочитан на экране — уведомление больше не нужно
        fun cancelResultNotification(context: Context) {
            context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        }
    }
}