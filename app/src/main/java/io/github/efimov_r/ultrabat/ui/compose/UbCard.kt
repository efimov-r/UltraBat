/*
 * Copyright (c) 2026 mftlrs contributors
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.ui.compose

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Карточка в рамке — только эта обёртка, не Card M3 напрямую: вид меняется в одном месте. Вид M3 по умолчанию
// (shapes.medium, фон surface, рамка 1 dp outlineVariant), без тени, не нажимается
@Composable
fun UbCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    OutlinedCard(
        modifier = modifier,
        colors = CardDefaults.outlinedCardColors(),
        border = CardDefaults.outlinedCardBorder(),
        content = content,
    )
}