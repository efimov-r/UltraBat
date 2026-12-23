/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

private const val FIT_SAFETY_PX = 8 // запас на округление отступов до пикселей

// Доля вертикальных отступов: 1 — обычные, меньше — экран не помещается по высоте (FitHeight)
private val LocalGapScale = compositionLocalOf { 1f }

// Без прокрутки: если с обычными отступами экран не помещается по высоте, вертикальные отступы (gap) сжимаются ровно
// настолько, насколько нужно; если места больше — оно остаётся внизу. content — один Column
@Composable
fun FitHeight(modifier: Modifier, content: @Composable () -> Unit) {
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
fun gap(value: Dp): Dp = value * LocalGapScale.current