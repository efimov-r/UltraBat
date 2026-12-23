/*
 * Copyright (c) 2026 mftlrs contributors
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import io.github.efimov_r.ultrabat.R
import io.github.efimov_r.ultrabat.ui.compose.ubPressHighlight

// Вертикальные отступы экрана — наибольшие: на низком экране они сжимаются (FitHeight.kt)
val UB_SIDE_PADDING = 24.dp // отступ содержимого экрана от краёв, как у окон mftlrs
val UB_SECTION_GAP = 24.dp // сверху экрана, между заголовком, карточками и кнопкой
val UB_CARD_PADDING = 16.dp // внутри карточки, как у «О программе» в mftlrs
val UB_CARD_VERTICAL_PADDING = 8.dp // сверху и снизу у карточки со строками
val UB_ROW_VERTICAL_PADDING = 12.dp // строка «подпись — значение»: 24 dp текста + 2 × 12 = 48 dp
val UB_ROW_GAP = 16.dp // от подписи до значения

// Окно замера
val UB_DIALOG_PADDING = 24.dp // как у AlertDialog M3
val UB_LINE_GAP = 8.dp // между строками текста
val UB_BUTTON_GAP = 8.dp // между кнопками в ряду

// Образцы тем виджета, как в настройках UltraPing
val UB_SWATCH_GAP = 8.dp
val UB_SWATCH_HEIGHT = 64.dp
val UB_SWATCH_RING_WIDTH = 2.dp // рамка выбранной темы
val UB_SWATCH_RING_GAP = 4.dp // между рамкой и образцом
val UB_SWATCH_BORDER = 1.dp

private val SHAPES =Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp), // карточки
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// Тема mftlrs: палитра colors_ultrabat.xml, светлая и тёмная по системе, без волны — отклик даёт UbPress.kt
@Composable
fun UbTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = if (darkTheme) darkScheme() else lightScheme(), shapes = SHAPES) {
        CompositionLocalProvider(
            LocalIndication provides ubPressHighlight(),
            LocalRippleConfiguration provides null,
            content = content,
        )
    }
}

@Composable
private fun lightScheme(): ColorScheme = lightColorScheme(
    primary = colorResource(R.color.ub_light_primary),
    onPrimary = colorResource(R.color.ub_light_on_primary),
    primaryContainer = colorResource(R.color.ub_light_primary_container),
    onPrimaryContainer = colorResource(R.color.ub_light_on_primary_container),
    inversePrimary = colorResource(R.color.ub_light_primary_inverse),
    secondary = colorResource(R.color.ub_light_secondary),
    onSecondary = colorResource(R.color.ub_light_on_secondary),
    secondaryContainer = colorResource(R.color.ub_light_secondary_container),
    onSecondaryContainer = colorResource(R.color.ub_light_on_secondary_container),
    tertiary = colorResource(R.color.ub_light_tertiary),
    onTertiary = colorResource(R.color.ub_light_on_tertiary),
    tertiaryContainer = colorResource(R.color.ub_light_tertiary_container),
    onTertiaryContainer = colorResource(R.color.ub_light_on_tertiary_container),
    background = colorResource(R.color.ub_light_background),
    onBackground = colorResource(R.color.ub_light_on_background),
    surface = colorResource(R.color.ub_light_surface),
    onSurface = colorResource(R.color.ub_light_on_surface),
    surfaceVariant = colorResource(R.color.ub_light_surface_variant),
    onSurfaceVariant = colorResource(R.color.ub_light_on_surface_variant),
    surfaceTint = colorResource(R.color.ub_light_primary),
    inverseSurface = colorResource(R.color.ub_light_surface_inverse),
    inverseOnSurface = colorResource(R.color.ub_light_on_surface_inverse),
    error = colorResource(R.color.ub_light_error),
    onError = colorResource(R.color.ub_light_on_error),
    errorContainer = colorResource(R.color.ub_light_error_container),
    onErrorContainer = colorResource(R.color.ub_light_on_error_container),
    outline = colorResource(R.color.ub_light_outline),
    outlineVariant = colorResource(R.color.ub_light_outline_variant),
    surfaceBright = colorResource(R.color.ub_light_surface_bright),
    surfaceDim = colorResource(R.color.ub_light_surface_dim),
    surfaceContainerLowest = colorResource(R.color.ub_light_surface_container_lowest),
    surfaceContainerLow = colorResource(R.color.ub_light_surface_container_low),
    surfaceContainer = colorResource(R.color.ub_light_surface_container),
    surfaceContainerHigh = colorResource(R.color.ub_light_surface_container_high),
    surfaceContainerHighest = colorResource(R.color.ub_light_surface_container_highest),
)

@Composable
private fun darkScheme(): ColorScheme = darkColorScheme(
    primary = colorResource(R.color.ub_dark_primary),
    onPrimary = colorResource(R.color.ub_dark_on_primary),
    primaryContainer = colorResource(R.color.ub_dark_primary_container),
    onPrimaryContainer = colorResource(R.color.ub_dark_on_primary_container),
    inversePrimary = colorResource(R.color.ub_dark_primary_inverse),
    secondary = colorResource(R.color.ub_dark_secondary),
    onSecondary = colorResource(R.color.ub_dark_on_secondary),
    secondaryContainer = colorResource(R.color.ub_dark_secondary_container),
    onSecondaryContainer = colorResource(R.color.ub_dark_on_secondary_container),
    tertiary = colorResource(R.color.ub_dark_tertiary),
    onTertiary = colorResource(R.color.ub_dark_on_tertiary),
    tertiaryContainer = colorResource(R.color.ub_dark_tertiary_container),
    onTertiaryContainer = colorResource(R.color.ub_dark_on_tertiary_container),
    background = colorResource(R.color.ub_dark_background),
    onBackground = colorResource(R.color.ub_dark_on_background),
    surface = colorResource(R.color.ub_dark_surface),
    onSurface = colorResource(R.color.ub_dark_on_surface),
    surfaceVariant = colorResource(R.color.ub_dark_surface_variant),
    onSurfaceVariant = colorResource(R.color.ub_dark_on_surface_variant),
    surfaceTint = colorResource(R.color.ub_dark_primary),
    inverseSurface = colorResource(R.color.ub_dark_surface_inverse),
    inverseOnSurface = colorResource(R.color.ub_dark_on_surface_inverse),
    error = colorResource(R.color.ub_dark_error),
    onError = colorResource(R.color.ub_dark_on_error),
    errorContainer = colorResource(R.color.ub_dark_error_container),
    onErrorContainer = colorResource(R.color.ub_dark_on_error_container),
    outline = colorResource(R.color.ub_dark_outline),
    outlineVariant = colorResource(R.color.ub_dark_outline_variant),
    surfaceBright = colorResource(R.color.ub_dark_surface_bright),
    surfaceDim = colorResource(R.color.ub_dark_surface_dim),
    surfaceContainerLowest = colorResource(R.color.ub_dark_surface_container_lowest),
    surfaceContainerLow = colorResource(R.color.ub_dark_surface_container_low),
    surfaceContainer = colorResource(R.color.ub_dark_surface_container),
    surfaceContainerHigh = colorResource(R.color.ub_dark_surface_container_high),
    surfaceContainerHighest = colorResource(R.color.ub_dark_surface_container_highest),
)