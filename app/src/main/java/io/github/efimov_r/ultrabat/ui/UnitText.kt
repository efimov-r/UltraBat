/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.efimov_r.ultrabat.R
import io.github.efimov_r.ultrabat.battery.FormatUtil

// Значения с единицами для экрана и окна замера: «+7,62 Вт», «+1 850 мА», «4,12 В»

@Composable
internal fun w(value: Float): String = stringResource(R.string.value_w, FormatUtil.decimal(value, 2, isSigned = true))

@Composable
internal fun ma(value: Int): String = stringResource(R.string.value_ma, FormatUtil.int(value, isSigned = true))

@Composable
internal fun v(millivolts: Int): String = stringResource(R.string.value_v, FormatUtil.decimal(millivolts / 1000f, 2))