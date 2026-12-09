/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.efimov_r.ultrabat.R
import io.github.efimov_r.ultrabat.battery.FormatUtil
import io.github.efimov_r.ultrabat.measure.MeasureState
import io.github.efimov_r.ultrabat.ui.compose.UbButton
import io.github.efimov_r.ultrabat.ui.compose.UbOutlinedButton
import io.github.efimov_r.ultrabat.ui.theme.UB_BUTTON_GAP
import io.github.efimov_r.ultrabat.ui.theme.UB_DIALOG_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UB_LINE_GAP
import java.util.Date

// Замер целиком — во всплывающем окне, основной экран не меняется. Пока замер идёт, окно не закрывается тапом мимо,
// «Назад» отменяет замер; итог и ошибка закрываются тапом мимо, «Назад» и «Закрыть»
@Composable
internal fun MeasureDialog(
    measure: MeasureState,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onClose: () -> Unit,
) {
    if (measure == MeasureState.Idle) return
    val isRunning = measure.isRunning

    Dialog(
        onDismissRequest = if (isRunning) onCancel else onClose,
        properties = DialogProperties(dismissOnClickOutside = !isRunning),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                modifier = Modifier.padding(UB_DIALOG_PADDING),
                verticalArrangement = Arrangement.spacedBy(UB_LINE_GAP),
            ) {
                Text(
                    text = stringResource(titleRes(measure)),
                    modifier = Modifier.padding(bottom = UB_LINE_GAP),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                when (measure) {
                    is MeasureState.WaitingScreenOff -> {
                        DialogMessage(stringResource(R.string.measure_waiting))
                        DialogNote(stringResource(R.string.measure_waiting_left, measure.secondsLeft))
                    }
                    is MeasureState.Measuring -> {
                        DialogMessage(stringResource(R.string.measure_running))
                        DialogNote(stringResource(R.string.measure_running_progress, measure.secondsDone, measure.secondsTotal))
                    }
                    is MeasureState.Done -> MeasureResult(measure)
                    is MeasureState.Failed -> DialogMessage(stringResource(measure.reason.t))
                    MeasureState.Idle -> Unit
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = UB_LINE_GAP * 2),
                    horizontalArrangement = Arrangement.spacedBy(UB_BUTTON_GAP, Alignment.End),
                ) {
                    if (isRunning) {
                        UbOutlinedButton(onClick = onCancel) { Text(stringResource(R.string.measure_cancel)) }
                    } else {
                        UbOutlinedButton(onClick = onClose) { Text(stringResource(R.string.measure_close)) }
                        UbButton(onClick = onStart) { Text(stringResource(R.string.measure_again)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeasureResult(result: MeasureState.Done) {
    val time = DateFormat.getTimeFormat(LocalContext.current).format(Date(result.finishedAtMillis))

    Text(
        text = w(result.averageW),
        style = MaterialTheme.typography.displaySmall,
        color = if (result.averageW > 0f) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
    DialogNote("${ma(result.averageMa)} · ${v(result.voltageMv)}")
    DialogNote(stringResource(R.string.measure_result_details, w(result.minW), w(result.maxW), result.seconds))
    DialogNote(
        stringResource(
            R.string.measure_result_conditions,
            stringResource(R.string.value_celsius, FormatUtil.decimal(result.temperatureC, 1)),
            time,
        ),
    )
}

@Composable
private fun DialogMessage(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun DialogNote(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun titleRes(measure: MeasureState): Int = when (measure) {
    is MeasureState.Done -> if (measure.isPlugged) R.string.measure_result_charging else R.string.measure_result_drain
    is MeasureState.Failed -> R.string.measure_failed
    else -> R.string.measure_title
}