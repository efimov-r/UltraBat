/*
 * Copyright (c) 2026 UltraBat contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package io.github.efimov_r.ultrabat.airpods

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.efimov_r.ultrabat.R

// Тема виджета: те же, что у UltraPing; выбирается в окне настройки, от темы телефона не зависит. Цвета —
// values/airpods_widget.xml, фоны — drawable/airpods_widget_bg_*. id хранится в настройках: не менять
enum class AirPodsTheme(
    val id: String,
    @param:StringRes val t: Int,
    @param:DrawableRes val widgetBackground: Int, // фон со скруглением
    @param:ColorRes val background: Int, // для образца в окне настройки
    @param:ColorRes val text: Int,
    @param:ColorRes val textSecondary: Int, // подписи и строка состояния
    @param:ColorRes val old: Int, // старое значение
    @param:ColorRes val low: Int, // мало заряда
    @param:ColorRes val accent: Int, // молния
    @param:ColorRes val backgroundEnd: Int? = null, // есть — фон градиентом сверху вниз от background
) {
    LIGHT(
        id = "light",
        t = R.string.airpods_theme_light,
        widgetBackground = R.drawable.airpods_widget_bg_light,
        background = R.color.airpods_light_background,
        text = R.color.airpods_light_text,
        textSecondary = R.color.airpods_light_text_secondary,
        old = R.color.airpods_light_old,
        low = R.color.airpods_light_low,
        accent = R.color.airpods_light_accent,
    ),
    SKY(
        id = "sky",
        t = R.string.airpods_theme_sky,
        widgetBackground = R.drawable.airpods_widget_bg_sky,
        background = R.color.airpods_sky_background,
        text = R.color.airpods_sky_text,
        textSecondary = R.color.airpods_sky_text_secondary,
        old = R.color.airpods_sky_old,
        low = R.color.airpods_sky_low,
        accent = R.color.airpods_sky_accent,
        backgroundEnd = R.color.airpods_sky_background_end,
    ),
    SLATE(
        id = "slate",
        t = R.string.airpods_theme_slate,
        widgetBackground = R.drawable.airpods_widget_bg_slate,
        background = R.color.airpods_slate_background,
        text = R.color.airpods_slate_text,
        textSecondary = R.color.airpods_slate_text_secondary,
        old = R.color.airpods_slate_old,
        low = R.color.airpods_slate_low,
        accent = R.color.airpods_slate_accent,
    ),
    EMERALD(
        id = "emerald",
        t = R.string.airpods_theme_emerald,
        widgetBackground = R.drawable.airpods_widget_bg_emerald,
        background = R.color.airpods_emerald_background,
        text = R.color.airpods_emerald_text,
        textSecondary = R.color.airpods_emerald_text_secondary,
        old = R.color.airpods_emerald_old,
        low = R.color.airpods_emerald_low,
        accent = R.color.airpods_emerald_accent,
    ),
    DARK(
        id = "dark",
        t = R.string.airpods_theme_dark,
        widgetBackground = R.drawable.airpods_widget_bg_dark,
        background = R.color.airpods_dark_background,
        text = R.color.airpods_dark_text,
        textSecondary = R.color.airpods_dark_text_secondary,
        old = R.color.airpods_dark_old,
        low = R.color.airpods_dark_low,
        accent = R.color.airpods_dark_accent,
    );

    companion object {
        val DEFAULT = SLATE

        fun fromId(id: String?): AirPodsTheme = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}