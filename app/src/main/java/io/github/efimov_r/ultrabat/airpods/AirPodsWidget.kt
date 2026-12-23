/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import io.github.efimov_r.ultrabat.R
import java.text.DateFormat

private const val TAG = "UltraBat"

// Наименьшие размеры раскладок, dp: лаунчер берёт самую большую из поместившихся
private val SMALL_SIZE = SizeF(40f, 40f)
private val TALL_SIZE = SizeF(40f, 180f)
private val WIDE_SIZE = SizeF(170f, 60f)

private const val LOW_PERCENT = 20

private val SECONDARY_IDS =
    listOf(R.id.airpods_left_label, R.id.airpods_right_label, R.id.airpods_case_label, R.id.airpods_status)

// Виджет заряда AirPods. onUpdate только рисует, работу не запускает: WorkManager сам вызывает его, когда включает
// и выключает свои компоненты, — получился бы бесконечный круг
class AirPodsWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REFRESH) return super.onReceive(context, intent)

        Log.i(TAG, "AirPods: обновление по нажатию")
        render(context, isRefreshing = true)
        AirPodsWorker.read(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = render(context)

    override fun onDisabled(context: Context) {
        Log.i(TAG, "AirPods: последний виджет убран")
        AirPodsWorker.cancelAll(context)
        AirPodsReceiver.setEnabled(context, false)
        AirPodsStoreUtil.clear(context)
    }

    companion object {

        private const val ACTION_REFRESH = "io.github.efimov_r.ultrabat.action.REFRESH_AIRPODS"

        fun render(context: Context, isRefreshing: Boolean = false) {
            val state = AirPodsStoreUtil.read(context)?.takeIf { AirPodsUtil.isPermitted(context) }
            val theme = AirPodsStoreUtil.readTheme(context)
            val views = RemoteViews(
                mapOf(
                    SMALL_SIZE to smallViews(context, theme, state, isRefreshing),
                    TALL_SIZE to fullViews(context, R.layout.airpods_widget_tall, theme, state, isRefreshing, ::numberOf) {
                        timeStatusOf(context, it)
                    },
                    WIDE_SIZE to fullViews(context, R.layout.airpods_widget, theme, state, isRefreshing, ::percentOf) {
                        statusOf(context, it)
                    },
                ),
            )
            AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, AirPodsWidget::class.java), views)
        }

        // Строки состояния здесь нет, поэтому на время обновления значения серые
        private fun smallViews(context: Context, theme: AirPodsTheme, state: AirPodsState?, isRefreshing: Boolean) =
            RemoteViews(context.packageName, R.layout.airpods_widget_small).apply {
                val left = numberOf(context, state?.left)
                val right = numberOf(context, state?.right)
                val isOld = isRefreshing || state?.isPodsOld == true

                setTextViewText(R.id.airpods_pods, context.getString(R.string.airpods_widget_pods, left, right))
                setColor(R.id.airpods_pods, "setTextColor", colorOf(theme, isOld, state?.left, state?.right))
                setBackground(theme)
                setClick(context, state)
            }

        private fun fullViews(
            context: Context,
            @LayoutRes layout: Int,
            theme: AirPodsTheme,
            state: AirPodsState?,
            isRefreshing: Boolean,
            textOf: (Context, AirPodsBattery?) -> String,
            statusOf: (AirPodsState) -> CharSequence,
        ) = RemoteViews(context.packageName, layout).apply {
            val status = when {
                state == null -> context.getString(R.string.airpods_widget_setup)
                isRefreshing -> context.getString(R.string.airpods_widget_refreshing)
                else -> statusOf(state)
            }

            setTextViewText(R.id.airpods_left, textOf(context, state?.left))
            setTextViewText(R.id.airpods_right, textOf(context, state?.right))
            setTextViewText(R.id.airpods_case, textOf(context, state?.case))
            setBattery(theme, R.id.airpods_left, R.id.airpods_left_charging, state?.left, state?.isPodsOld == true)
            setBattery(theme, R.id.airpods_right, R.id.airpods_right_charging, state?.right, state?.isPodsOld == true)
            setBattery(theme, R.id.airpods_case, R.id.airpods_case_charging, state?.case, state?.isCaseOld == true)
            setTextViewText(R.id.airpods_status, status)
            SECONDARY_IDS.forEach { setColor(it, "setTextColor", theme.textSecondary) }
            setBackground(theme)
            setClick(context, state)
        }

        // Цвет значения и молния у подписи; у старого значения молнии нет: заряжается ли сейчас, неизвестно
        private fun RemoteViews.setBattery(
            theme: AirPodsTheme,
            @IdRes valueId: Int,
            @IdRes chargingId: Int,
            battery: AirPodsBattery?,
            isOld: Boolean,
        ) {
            setColor(valueId, "setTextColor", colorOf(theme, isOld, battery))
            setColor(chargingId, "setTextColor", theme.accent)
            setViewVisibility(chargingId, if (battery?.isCharging == true && !isOld) View.VISIBLE else View.GONE)
        }

        @ColorRes
        private fun colorOf(theme: AirPodsTheme, isOld: Boolean, vararg batteries: AirPodsBattery?): Int = when {
            isOld -> theme.old
            batteries.any { it != null && it.percent <= LOW_PERCENT } -> theme.low
            else -> theme.text
        }

        private fun RemoteViews.setBackground(theme: AirPodsTheme) =
            setInt(android.R.id.background, "setBackgroundResource", theme.widgetBackground)

        private fun RemoteViews.setClick(context: Context, state: AirPodsState?) =
            setOnClickPendingIntent(android.R.id.background, if (state != null) refreshIntent(context) else setupIntent(context))

        // Узкий виджет: только время, об отключении говорит серый цвет
        private fun timeStatusOf(context: Context, state: AirPodsState): CharSequence =
            if (state.podsAtMillis == 0L) context.getString(R.string.airpods_widget_no_data) else timeOf(state.podsAtMillis)

        // «Не подключены · 14:05 · кейс 09:30»; время кейса — только если оно другое
        private fun statusOf(context: Context, state: AirPodsState): String = listOfNotNull(
            context.getString(R.string.airpods_widget_disconnected).takeIf { !state.isConnected },
            timeStatusOf(context, state),
            state.caseAtMillis
                .takeIf { it != 0L && it != state.podsAtMillis }
                ?.let { context.getString(R.string.airpods_widget_case_time, timeOf(it)) },
        ).joinToString(" · ")

        private fun timeOf(millis: Long): CharSequence = // сегодня — время, раньше — дата
            DateUtils.formatSameDayTime(millis, System.currentTimeMillis(), DateFormat.SHORT, DateFormat.SHORT)

        private fun numberOf(context: Context, battery: AirPodsBattery?): String =
            battery?.percent?.toString() ?: context.getString(R.string.value_unknown)

        private fun percentOf(context: Context, battery: AirPodsBattery?): String =
            battery?.let { context.getString(R.string.value_percent, it.percent) } ?: context.getString(R.string.value_unknown)

        private fun refreshIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, AirPodsWidget::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun setupIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, AirPodsSetupActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}