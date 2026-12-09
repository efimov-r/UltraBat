/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.measure

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Состояние замера на весь процесс: его пишет MeasureService, читает экран. Итог живёт, пока жив процесс
object MeasureHolder {

    private val _state = MutableStateFlow<MeasureState>(MeasureState.Idle)
    val state: StateFlow<MeasureState> = _state.asStateFlow()

    fun set(state: MeasureState) {
        _state.value = state
    }
}