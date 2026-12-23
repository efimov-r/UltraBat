/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.efimov_r.ultrabat.R
import io.github.efimov_r.ultrabat.airpods.AirPodsDevice
import io.github.efimov_r.ultrabat.airpods.AirPodsKeyState
import io.github.efimov_r.ultrabat.airpods.AirPodsSetupUiState
import io.github.efimov_r.ultrabat.airpods.AirPodsTheme
import io.github.efimov_r.ultrabat.ui.compose.FitHeight
import io.github.efimov_r.ultrabat.ui.compose.UbButton
import io.github.efimov_r.ultrabat.ui.compose.UbCard
import io.github.efimov_r.ultrabat.ui.compose.UbOutlinedButton
import io.github.efimov_r.ultrabat.ui.compose.gap
import io.github.efimov_r.ultrabat.ui.theme.UB_CARD_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UB_CARD_VERTICAL_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UB_LINE_GAP
import io.github.efimov_r.ultrabat.ui.theme.UB_ROW_GAP
import io.github.efimov_r.ultrabat.ui.theme.UB_ROW_VERTICAL_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UB_SECTION_GAP
import io.github.efimov_r.ultrabat.ui.theme.UB_SIDE_PADDING
import io.github.efimov_r.ultrabat.ui.theme.UB_SWATCH_BORDER
import io.github.efimov_r.ultrabat.ui.theme.UB_SWATCH_GAP
import io.github.efimov_r.ultrabat.ui.theme.UB_SWATCH_HEIGHT
import io.github.efimov_r.ultrabat.ui.theme.UB_SWATCH_RING_GAP
import io.github.efimov_r.ultrabat.ui.theme.UB_SWATCH_RING_WIDTH
import io.github.efimov_r.ultrabat.ui.theme.UbTheme

private const val KEY_STATE_LINES = 3 // самый длинный текст — высота не скачет

// Настройка виджета AirPods: разрешение, выбор наушников, состояние ключей, тема виджета и запрет фона, если он есть
@Composable
fun AirPodsSetupScreen(
    state: AirPodsSetupUiState,
    onRequestPermission: () -> Unit,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
    onSelectTheme: (AirPodsTheme) -> Unit,
    onOpenSettings: () -> Unit,
    onDone: () -> Unit,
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
                    text = stringResource(R.string.airpods_setup_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                when {
                    !state.isPermitted -> {
                        Message(stringResource(R.string.airpods_setup_permission))
                        UbButton(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.airpods_setup_allow))
                        }
                    }
                    state.devices.isEmpty() -> Message(stringResource(R.string.airpods_setup_not_found))
                    else -> {
                        DevicesCard(state.devices, state.selectedAddress, onSelect)
                        state.keyState?.let { KeysCard(it, onRetry) }
                        ThemeCard(state.theme, onSelectTheme)
                        if (state.isBackgroundRestricted) BackgroundCard(onOpenSettings)
                        UbButton(
                            onClick = onDone,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = state.keyState != null && state.keyState != AirPodsKeyState.LOADING,
                        ) { Text(stringResource(R.string.airpods_setup_done)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DevicesCard(devices: List<AirPodsDevice>, selectedAddress: String?, onSelect: (String) -> Unit) {
    UbCard(modifier = Modifier.fillMaxWidth()) {
        CardTitle(stringResource(R.string.airpods_setup_devices))
        devices.forEach { device ->
            val isSelected = device.address == selectedAddress
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(device.address) }
                    .padding(horizontal = UB_CARD_PADDING, vertical = gap(UB_ROW_VERTICAL_PADDING)),
                horizontalArrangement = Arrangement.spacedBy(UB_ROW_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = isSelected, onClick = null)
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun KeysCard(keyState: AirPodsKeyState, onRetry: () -> Unit) {
    val isFailed = keyState == AirPodsKeyState.FAILED || keyState == AirPodsKeyState.NOT_CONNECTED

    ActionCard(R.string.airpods_setup_accuracy) {
        Text(
            text = stringResource(keyState.t),
            style = MaterialTheme.typography.bodyLarge,
            color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            minLines = KEY_STATE_LINES,
        )
        UbOutlinedButton(onClick = onRetry, enabled = isFailed) { Text(stringResource(R.string.airpods_setup_retry)) }
    }
}

// Образцы в ряд, выбранный — в рамке цвета primary, как в настройках UltraPing
@Composable
private fun ThemeCard(selected: AirPodsTheme, onSelect: (AirPodsTheme) -> Unit) {
    ActionCard(R.string.airpods_setup_theme) {
        Row(horizontalArrangement = Arrangement.spacedBy(UB_SWATCH_GAP)) {
            AirPodsTheme.entries.forEach { theme ->
                ThemeSwatch(theme, isSelected = theme == selected, modifier = Modifier.weight(1f)) { onSelect(theme) }
            }
        }
    }
}

// Маленький виджет: фон темы, молния и число её цветами
@Composable
private fun ThemeSwatch(theme: AirPodsTheme, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val outerShape = MaterialTheme.shapes.large
    val innerShape = MaterialTheme.shapes.medium
    val top = colorResource(theme.background)
    val bottom = theme.backgroundEnd?.let { colorResource(it) } ?: top
    val title = stringResource(theme.t)

    Column(
        modifier = modifier
            .height(UB_SWATCH_HEIGHT)
            .clip(outerShape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = title
                role = Role.RadioButton
                this.selected = isSelected
                onClick { onClick(); true }
            }
            .border(UB_SWATCH_RING_WIDTH, if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent, outerShape)
            .padding(UB_SWATCH_RING_GAP)
            .clip(innerShape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .border(UB_SWATCH_BORDER, MaterialTheme.colorScheme.outlineVariant, innerShape),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.airpods_widget_charging),
            style = MaterialTheme.typography.labelSmall,
            color = colorResource(theme.accent),
        )
        Text(
            text = stringResource(R.string.airpods_theme_sample),
            style = MaterialTheme.typography.titleMedium,
            color = colorResource(theme.text),
        )
    }
}

@Composable
private fun BackgroundCard(onOpenSettings: () -> Unit) {
    ActionCard(R.string.airpods_setup_background) {
        Text(
            text = stringResource(R.string.airpods_setup_background_restricted),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        UbOutlinedButton(onClick = onOpenSettings) { Text(stringResource(R.string.airpods_setup_open_settings)) }
    }
}

@Composable
private fun ActionCard(@StringRes titleRes: Int, content: @Composable ColumnScope.() -> Unit) {
    UbCard(modifier = Modifier.fillMaxWidth()) {
        CardTitle(stringResource(titleRes))
        Column(
            modifier = Modifier.padding(
                start = UB_CARD_PADDING,
                end = UB_CARD_PADDING,
                bottom = gap(UB_CARD_PADDING),
            ),
            verticalArrangement = Arrangement.spacedBy(gap(UB_LINE_GAP)),
            content = content,
        )
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = UB_CARD_PADDING, vertical = gap(UB_CARD_VERTICAL_PADDING * 2)),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Message(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val PREVIEW_STATE = AirPodsSetupUiState(
    isPermitted = true,
    devices = listOf(AirPodsDevice("1", "AirPods"), AirPodsDevice("2", "AirPods Pro")),
    selectedAddress = "1",
    keyState = AirPodsKeyState.READY,
)

@Composable
private fun SetupPreview(state: AirPodsSetupUiState) {
    UbTheme {
        AirPodsSetupScreen(
            state = state,
            onRequestPermission = {},
            onSelect = {},
            onRetry = {},
            onSelectTheme = {},
            onOpenSettings = {},
            onDone = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AirPodsSetupReadyPreview() = SetupPreview(PREVIEW_STATE)

@PreviewLightDark
@Composable
private fun AirPodsSetupFailedPreview() = SetupPreview(PREVIEW_STATE.copy(keyState = AirPodsKeyState.FAILED))

@PreviewLightDark
@Composable
private fun AirPodsSetupBackgroundPreview() = SetupPreview(PREVIEW_STATE.copy(isBackgroundRestricted = true))

@PreviewLightDark
@Composable
private fun AirPodsSetupPermissionPreview() = SetupPreview(AirPodsSetupUiState())