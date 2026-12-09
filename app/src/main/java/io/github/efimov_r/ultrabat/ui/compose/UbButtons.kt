/*
 * Copyright (c) 2026 mftlrs contributors
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.ui.compose

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

// Кнопки M3 с откликом UbPress.kt: фон темнеет. В приложении — только они: у кнопок M3 напрямую отклика нет (волну
// выключает UbTheme). Главное действие — UbButton, отмена — UbOutlinedButton

@Composable
fun UbButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = pressedColors(ButtonDefaults.buttonColors(), interactionSource),
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
fun UbOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = pressedColors(ButtonDefaults.outlinedButtonColors(), interactionSource),
        interactionSource = interactionSource,
        content = content,
    )
}

@Composable
private fun pressedColors(colors: ButtonColors, interactionSource: MutableInteractionSource): ButtonColors =
    colors.copy(containerColor = ubPressedColor(colors.containerColor, interactionSource))