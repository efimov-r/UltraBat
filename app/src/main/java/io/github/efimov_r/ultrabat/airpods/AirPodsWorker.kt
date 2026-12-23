/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

private const val TAG = "UltraBat"
private const val WORK_READ = "airpods_read"
private const val WORK_PERIODIC = "airpods_periodic"
private const val WORK_RETRY = "airpods_retry"
private const val IS_SCHEDULED = "is_scheduled"
private const val IS_EVENT = "is_event"
private const val PERIOD_MINUTES = 15L // чаще WorkManager не умеет
private const val RETRY_MINUTES = 1L

// Одно чтение заряда: несколько секунд, потом процесс снова не нужен. Поводы — подключение и отключение (IS_EVENT),
// нажатие на виджет, окно настройки; пока наушники подключены (IS_SCHEDULED) — расписание и один повтор через минуту,
// если сразу после подключения прочитать не удалось
class AirPodsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val state = AirPodsStoreUtil.read(context) ?: return Result.success()
        if (!AirPodsUtil.isPermitted(context)) {
            Log.w(TAG, "AirPods: нет разрешения")
            AirPodsWidget.render(context)
            return Result.success()
        }

        val isScheduled = inputData.getBoolean(IS_SCHEDULED, false)
        val isEvent = inputData.getBoolean(IS_EVENT, false)
        val isConnected = if (isEvent) state.isConnected else AirPodsUtil.isConnected(context, state.address)
        AirPodsStoreUtil.saveConnected(context, isConnected)

        val charge = if (isConnected || !isScheduled) readCharge(context, state, isConnected) else null
        charge?.let { AirPodsStoreUtil.saveCharge(context, it) }
        AirPodsWidget.render(context)

        if (charge != null && !isScheduled) cancelRetry(context)
        if (charge == null && isEvent && isConnected) scheduleRetry(context)
        if (!isEvent) { // событие отключения могло потеряться; отмена — последней: она прерывает и саму эту работу
            if (isConnected) schedule(context, ExistingPeriodicWorkPolicy.KEEP) else cancelSchedule(context)
        }
        return Result.success()
    }

    // Подключены — по прямому соединению: маячков в это время может не быть. Маячок — если телефон прямого соединения
    // не умеет или наушники отключены
    private suspend fun readCharge(context: Context, state: AirPodsState, isConnected: Boolean): AirPodsCharge? {
        if (isConnected) AirPodsLinkUtil.readCharge(context, state.address)?.let { return it }

        val beacon = AirPodsUtil.readBeacon(context, state.keys, state.model) ?: return null
        if (isConnected && state.keys == null) AirPodsStoreUtil.saveModel(context, beacon.model)
        return beacon.charge
    }

    companion object {

        fun read(context: Context) = enqueueRead(context, isEvent = false)

        fun onConnected(context: Context) {
            schedule(context, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)
            enqueueRead(context, isEvent = true)
        }

        fun onDisconnected(context: Context) {
            cancelSchedule(context)
            enqueueRead(context, isEvent = true)
        }

        fun cancelAll(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_READ)
            cancelSchedule(context)
        }

        private fun enqueueRead(context: Context, isEvent: Boolean) {
            val request = OneTimeWorkRequestBuilder<AirPodsWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setInputData(workDataOf(IS_EVENT to isEvent))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_READ, ExistingWorkPolicy.REPLACE, request)
        }

        private fun schedule(context: Context, policy: ExistingPeriodicWorkPolicy) {
            val request = PeriodicWorkRequestBuilder<AirPodsWorker>(PERIOD_MINUTES, TimeUnit.MINUTES)
                .setInitialDelay(PERIOD_MINUTES, TimeUnit.MINUTES)
                .setInputData(workDataOf(IS_SCHEDULED to true))
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_PERIODIC, policy, request)
        }

        private fun scheduleRetry(context: Context) {
            Log.i(TAG, "AirPods: повтор через минуту")
            val request = OneTimeWorkRequestBuilder<AirPodsWorker>()
                .setInitialDelay(RETRY_MINUTES, TimeUnit.MINUTES)
                .setInputData(workDataOf(IS_SCHEDULED to true))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_RETRY, ExistingWorkPolicy.REPLACE, request)
        }

        private fun cancelRetry(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_RETRY)
        }

        private fun cancelSchedule(context: Context) {
            cancelRetry(context)
            WorkManager.getInstance(context).cancelUniqueWork(WORK_PERIODIC)
        }
    }
}