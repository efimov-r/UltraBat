/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.battery

import java.util.Locale

// Числа без единиц, по языку телефона: «1 850», «+1 850», «4,12». Единицы — в строках ресурсов
object FormatUtil {

    fun int(value: Int, isSigned: Boolean = false): String =
        String.format(Locale.getDefault(), if (isSigned && value != 0) "%+,d" else "%,d", value)

    fun decimal(value: Float, digits: Int, isSigned: Boolean = false): String {
        val sign = if (isSigned && value != 0f) "+" else ""
        return String.format(Locale.getDefault(), "%$sign,.${digits}f", value)
    }
}