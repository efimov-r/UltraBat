/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.measure

import androidx.annotation.StringRes
import io.github.efimov_r.ultrabat.R

// Замер тока с выключенным экраном: ждём, пока экран выключат кнопкой питания, затем усредняем ток
sealed interface MeasureState {

    data object Idle : MeasureState

    data class WaitingScreenOff(val secondsLeft: Int) : MeasureState

    data class Measuring(val secondsDone: Int, val secondsTotal: Int) : MeasureState

    data class Done(
        val isPlugged: Boolean, // true — зарядка, false — расход
        val averageW: Float,
        val minW: Float,
        val maxW: Float,
        val averageMa: Int,
        val seconds: Int,
        val voltageMv: Int,
        val temperatureC: Float,
        val finishedAtMillis: Long,
    ) : MeasureState

    data class Failed(val reason: MeasureFailure) : MeasureState

    val isRunning: Boolean get() = this is WaitingScreenOff || this is Measuring
}

enum class MeasureFailure(@StringRes val t: Int) {
    SCREEN_NOT_OFF(R.string.measure_fail_screen_not_off),
    SCREEN_ON_EARLY(R.string.measure_fail_screen_on),
    UNPLUGGED(R.string.measure_fail_unplugged),
    PLUGGED(R.string.measure_fail_plugged),
    NO_CURRENT(R.string.measure_fail_no_current),
    TIMEOUT(R.string.measure_fail_timeout),
}