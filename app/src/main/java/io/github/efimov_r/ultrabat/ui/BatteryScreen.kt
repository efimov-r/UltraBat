/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.ui

import android.os.BatteryManager
import android.os.PowerManager
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import io.github.efimov_r.ultrabat.BatteryUiState
import io.github.efimov_r.ultrabat.R
import io.github.efimov_r.ultrabat.battery.BatterySnapshot
import io.github.efimov_r.ultrabat.battery.FormatUtil
import io.github.efimov_r.ultrabat.measure.MeasureFailure
import io.github.efimov_r.ultrabat.measure.MeasureState
import io.github.efimov_r.ultrabat.ui.compose.UbButton
import io.github.efimov_r.ultrabat.ui.compose.UbCard
import io.github.efimov_r.ultrabat.ui.theme.UB_CARD_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UB_CARD_VERTICAL_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UB_ROW_GAP
import io.github.efimov_r.ultrabat.ui.theme.UB_ROW_VERTICAL_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UB_SECTION_GAP
import io.github.efimov_r.ultrabat.ui.theme.UB_SIDE_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UbTheme

private const val FIT_SAFETY_PX = 8 // запас на округление отступов до пикселей

// Доля вертикальных отступов: 1 — обычные, меньше — экран не помещается по высоте (FitHeight)
private val LocalGapScale = compositionLocalOf { 1f }

// Единственный экран: «Аккумулятор» с мощностью крупно, «Зарядка», кнопка замера. Без прокрутки, высота не меняется;
// замер — во всплывающем окне
@Composable
fun BatteryScreen(
    state: BatteryUiState,
    measure: MeasureState,
    onStartMeasure: () -> Unit,
    onCancelMeasure: () -> Unit,
    onCloseMeasure: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = UB_SIDE_PADDING),
    ) {
        FitHeight(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = gap(UB_SECTION_GAP)),
                verticalArrangement = Arrangement.spacedBy(gap(UB_SECTION_GAP)),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                val snapshot = state.snapshot
                if (snapshot == null) {
                    Text(
                        text = stringResource(R.string.no_data),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    return@Column
                }

                InfoCard(R.string.section_battery, batteryRows(snapshot)) { PowerBlock(snapshot, state.averagePowerW) }
                InfoCard(R.string.section_charging, chargingRows(snapshot))
                UbButton(onClick = onStartMeasure, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.measure_title)) }
            }
        }
    }

    MeasureDialog(measure, onStart = onStartMeasure, onCancel = onCancelMeasure, onClose = onCloseMeasure)
}

// Без прокрутки: если с обычными отступами экран не помещается по высоте, вертикальные отступы (gap) сжимаются ровно
// настолько, насколько нужно; если места больше — оно остаётся внизу. content — один Column
@Composable
private fun FitHeight(modifier: Modifier, content: @Composable () -> Unit) {
    SubcomposeLayout(modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity)
        fun measureAt(slot: String, scale: Float) =
            subcompose(slot) { CompositionLocalProvider(LocalGapScale provides scale, content = content) }.map { it.measure(loose) }

        var placeables = measureAt("full", 1f)
        val fullHeight = placeables.sumOf { it.height }
        if (fullHeight > constraints.maxHeight) {
            val minHeight = measureAt("min", 0f).sumOf { it.height }
            val free = constraints.maxHeight - minHeight - FIT_SAFETY_PX
            val scale = if (fullHeight > minHeight) (free.toFloat() / (fullHeight - minHeight)).coerceIn(0f, 1f) else 0f
            placeables = measureAt("fit", scale)
        }

        layout(constraints.maxWidth, constraints.maxHeight) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height
            }
        }
    }
}

@Composable
private fun gap(value: Dp): Dp = value * LocalGapScale.current

// Мощность аккумулятора крупно: ток × напряжение аккумулятора, не зависит от напряжения зарядки и уровня заряда.
// Все строки есть всегда — высота не скачет
@Composable
private fun PowerBlock(snapshot: BatterySnapshot, averageW: Float?) {
    val powerW = snapshot.powerW
    val unknown = stringResource(R.string.value_unknown)

    Column(modifier = Modifier.padding(horizontal = UB_CARD_PADDING, vertical = gap(UB_CARD_VERTICAL_PADDING))) {
        Text(
            text = stringResource(R.string.power_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = powerW?.let { w(it) } ?: unknown,
            style = MaterialTheme.typography.displayMedium,
            color = if ((powerW ?: 0f) > 0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "${snapshot.currentMa?.let { ma(it) } ?: unknown} · ${v(snapshot.voltageMv)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.power_average, averageW?.let { w(it) } ?: unknown),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoCard(
    @StringRes titleRes: Int,
    rows: List<Pair<String, String>>,
    header: @Composable () -> Unit = {},
) {
    UbCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = gap(UB_CARD_VERTICAL_PADDING))) {
            Text(
                text = stringResource(titleRes),
                modifier = Modifier.padding(horizontal = UB_CARD_PADDING, vertical = gap(UB_CARD_VERTICAL_PADDING)),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            header()
            rows.forEach { (label, value) -> InfoRow(label, value) }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = UB_CARD_PADDING, vertical = gap(UB_ROW_VERTICAL_PADDING)),
        horizontalArrangement = Arrangement.spacedBy(UB_ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// Напряжение — под мощностью; уровень вместе с оценкой ёмкости, температура — с ограничением по нагреву
@Composable
private fun batteryRows(s: BatterySnapshot): List<Pair<String, String>> {
    val level = s.capacityMah?.let { stringResource(R.string.value_level_capacity, s.levelPercent, FormatUtil.int(it)) }
        ?: stringResource(R.string.value_percent, s.levelPercent)
    val temperature = stringResource(R.string.value_celsius, FormatUtil.decimal(s.temperatureC, 1))

    return listOf(
        stringResource(R.string.label_level) to level,
        stringResource(R.string.label_temperature) to "$temperature · ${stringResource(thermalRes(s.thermalStatus))}",
        stringResource(R.string.label_health) to stringResource(healthRes(s.health)),
    )
}

// Первая строка — состояние и источник вместе: «Заряжается — Зарядное устройство»
@Composable
private fun chargingRows(s: BatterySnapshot): List<Pair<String, String>> {
    val unknown = stringResource(R.string.value_unknown)

    return listOf(
        stringResource(statusRes(s.status)) to stringResource(sourceRes(s.plugged)),
        stringResource(R.string.label_fast_charging) to (
            s.isFastCharging?.let { stringResource(if (it) R.string.yes else R.string.no) } ?: unknown
            ),
        stringResource(R.string.label_charge_rate) to (
            s.chargeRatePercentPerHour?.let { stringResource(R.string.value_percent_per_hour, FormatUtil.decimal(it, 1, isSigned = true)) }
                ?: unknown
            ),
        stringResource(R.string.label_time_to_full) to (s.chargeTimeRemainingMs?.let { duration(it) } ?: unknown),
    )
}

@Composable
private fun duration(millis: Long): String {
    val minutes = (millis / 60_000).toInt()
    return if (minutes >= 60) {
        stringResource(R.string.duration_h_min, minutes / 60, minutes % 60)
    } else {
        stringResource(R.string.duration_min, minutes)
    }
}

private fun statusRes(status: Int): Int = when (status) {
    BatteryManager.BATTERY_STATUS_CHARGING -> R.string.status_charging
    BatteryManager.BATTERY_STATUS_DISCHARGING -> R.string.status_discharging
    BatteryManager.BATTERY_STATUS_FULL -> R.string.status_full
    BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.status_not_charging
    else -> R.string.status_unknown
}

private fun sourceRes(plugged: Int): Int = when (plugged) {
    BatteryManager.BATTERY_PLUGGED_AC -> R.string.source_ac
    BatteryManager.BATTERY_PLUGGED_USB -> R.string.source_usb
    BatteryManager.BATTERY_PLUGGED_WIRELESS -> R.string.source_wireless
    BatteryManager.BATTERY_PLUGGED_DOCK -> R.string.source_dock
    else -> R.string.source_none
}

private fun healthRes(health: Int): Int = when (health) {
    BatteryManager.BATTERY_HEALTH_GOOD -> R.string.health_good
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> R.string.health_overheat
    BatteryManager.BATTERY_HEALTH_DEAD -> R.string.health_dead
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> R.string.health_over_voltage
    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> R.string.health_failure
    BatteryManager.BATTERY_HEALTH_COLD -> R.string.health_cold
    else -> R.string.health_unknown
}

private fun thermalRes(status: Int): Int = when (status) {
    PowerManager.THERMAL_STATUS_NONE -> R.string.thermal_none
    PowerManager.THERMAL_STATUS_LIGHT -> R.string.thermal_light
    PowerManager.THERMAL_STATUS_MODERATE -> R.string.thermal_moderate
    PowerManager.THERMAL_STATUS_SEVERE -> R.string.thermal_severe
    else -> R.string.thermal_critical
}

private val PREVIEW_SNAPSHOT = BatterySnapshot(
    levelPercent = 46,
    status = BatteryManager.BATTERY_STATUS_CHARGING,
    plugged = BatteryManager.BATTERY_PLUGGED_AC,
    health = BatteryManager.BATTERY_HEALTH_GOOD,
    voltageMv = 4120,
    temperatureC = 32.5f,
    currentMa = 1850,
    chargeCounterMah = 2300,
    chargeTimeRemainingMs = 65 * 60_000L,
    isFastCharging = true,
    thermalStatus = PowerManager.THERMAL_STATUS_NONE,
)

@PreviewLightDark
@Composable
private fun BatteryScreenPreview() {
    UbTheme {
        BatteryScreen(
            state = BatteryUiState(PREVIEW_SNAPSHOT, 7.58f),
            measure = MeasureState.Idle,
            onStartMeasure = {},
            onCancelMeasure = {},
            onCloseMeasure = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun BatteryScreenWaitingPreview() {
    UbTheme {
        BatteryScreen(
            state = BatteryUiState(PREVIEW_SNAPSHOT, 7.58f),
            measure = MeasureState.WaitingScreenOff(24),
            onStartMeasure = {},
            onCancelMeasure = {},
            onCloseMeasure = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun BatteryScreenDonePreview() {
    UbTheme {
        BatteryScreen(
            state = BatteryUiState(PREVIEW_SNAPSHOT.copy(plugged = 0, status = BatteryManager.BATTERY_STATUS_DISCHARGING, currentMa = -420), null),
            measure = MeasureState.Done(false, -0.76f, -0.99f, -0.66f, -185, 20, 4150, 33.1f, 0L),
            onStartMeasure = {},
            onCancelMeasure = {},
            onCloseMeasure = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun BatteryScreenFailedPreview() {
    UbTheme {
        BatteryScreen(
            state = BatteryUiState(PREVIEW_SNAPSHOT, null),
            measure = MeasureState.Failed(MeasureFailure.PLUGGED),
            onStartMeasure = {},
            onCancelMeasure = {},
            onCloseMeasure = {},
        )
    }
}