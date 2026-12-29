/*
 * Copyright (C) 2026 REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.ui.screens.settings.fragments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dd3boh.outertune.R
import com.dd3boh.outertune.constants.ChristmasMode
import com.dd3boh.outertune.constants.ChristmasModeKey
import com.dd3boh.outertune.constants.PerformanceMode
import com.dd3boh.outertune.constants.PerformanceModeKey
import com.dd3boh.outertune.constants.RevibeAccent
import com.dd3boh.outertune.constants.RevibeAccentKey
import com.dd3boh.outertune.constants.RevibeAppNameKey
import com.dd3boh.outertune.constants.RevibeLogoKey
import com.dd3boh.outertune.constants.RevibeLogoStyle
import com.dd3boh.outertune.ui.component.EditTextPreference
import com.dd3boh.outertune.ui.component.EnumListPreference
import com.dd3boh.outertune.ui.screens.settings.settingRow
import com.dd3boh.outertune.ui.theme.ramp
import com.dd3boh.outertune.utils.rememberEnumPreference
import com.dd3boh.outertune.utils.rememberPreference

/**
 * The REVIBE identity: the colour every screen is painted with, the mark the app signs itself with,
 * the name it uses internally, the Christmas edition and how much the interface may cost.
 *
 * Every row here writes a DataStore key that MainActivity observes. Applying the choice is
 * therefore instant: the brand state changes on the same frame as the preference, with no restart
 * and no activity recreation. Nothing in this file touches the package id, the signing key or the
 * launcher label.
 */
@Composable
fun RevibeIdentityFrag() {
    val (accent, onAccentChange) = rememberEnumPreference(RevibeAccentKey, RevibeAccent.ORANGE)
    val (logo, onLogoChange) = rememberEnumPreference(RevibeLogoKey, RevibeLogoStyle.WORDMARK)
    val (appName, onAppNameChange) = rememberPreference(RevibeAppNameKey, defaultValue = "REVIBE")
    val (christmas, onChristmasChange) = rememberEnumPreference(ChristmasModeKey, ChristmasMode.AUTO)

    EnumListPreference(
        modifier = Modifier.settingRow(R.string.revibe_accent_title),
        title = { Text(stringResource(R.string.revibe_accent_title)) },
        icon = { Icon(Icons.Rounded.Palette, null) },
        trailingContent = {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(accent.ramp().accent)
            )
        },
        selectedValue = accent,
        onValueSelected = onAccentChange,
        valueText = {
            stringResource(
                when (it) {
                    RevibeAccent.ORANGE -> R.string.revibe_accent_orange
                    RevibeAccent.BLUE -> R.string.revibe_accent_blue
                    RevibeAccent.GREEN -> R.string.revibe_accent_green
                    RevibeAccent.RED -> R.string.revibe_accent_red
                    RevibeAccent.PINK -> R.string.revibe_accent_pink
                    RevibeAccent.CYAN -> R.string.revibe_accent_cyan
                    RevibeAccent.YELLOW -> R.string.revibe_accent_yellow
                    RevibeAccent.MONO -> R.string.revibe_accent_mono
                }
            )
        },
    )

    EnumListPreference(
        modifier = Modifier.settingRow(R.string.revibe_logo_title),
        title = { Text(stringResource(R.string.revibe_logo_title)) },
        icon = { Icon(Icons.Rounded.AutoAwesome, null) },
        selectedValue = logo,
        onValueSelected = onLogoChange,
        valueText = {
            stringResource(
                when (it) {
                    RevibeLogoStyle.WORDMARK -> R.string.revibe_logo_wordmark
                    RevibeLogoStyle.MINIMAL -> R.string.revibe_logo_minimal
                    RevibeLogoStyle.MONOCHROME -> R.string.revibe_logo_monochrome
                    RevibeLogoStyle.HOLIDAY -> R.string.revibe_logo_holiday
                }
            )
        },
    )

    EditTextPreference(
        modifier = Modifier.settingRow(R.string.revibe_app_name_title),
        title = { Text(stringResource(R.string.revibe_app_name_title)) },
        icon = { Icon(Icons.Rounded.Edit, null) },
        value = appName,
        onValueChange = { onAppNameChange(it.trim().take(24).ifBlank { "REVIBE" }) },
        singleLine = true,
        isInputValid = { it.isNotBlank() },
    )

    EnumListPreference(
        modifier = Modifier.settingRow(R.string.revibe_christmas_title),
        title = { Text(stringResource(R.string.revibe_christmas_title)) },
        icon = { Icon(Icons.Rounded.Star, null) },
        selectedValue = christmas,
        onValueSelected = onChristmasChange,
        valueText = {
            stringResource(
                when (it) {
                    ChristmasMode.OFF -> R.string.revibe_christmas_off
                    ChristmasMode.ON -> R.string.revibe_christmas_on
                    ChristmasMode.AUTO -> R.string.revibe_christmas_auto
                }
            )
        },
    )
}

/**
 * The performance choice, kept on its own so Settings can show it under Desempenho.
 *
 * This is a real switch of behaviour, not a cosmetic toggle: MainActivity stops extracting cover
 * palettes, App shrinks both image caches and RevibeBrand drops the seasonal layer while Saver is
 * on. Low-RAM devices get the same budget even before the user asks for it.
 */
@Composable
fun RevibePerformanceFrag() {
    val (performance, onPerformanceChange) = rememberEnumPreference(
        PerformanceModeKey, PerformanceMode.BALANCED
    )

    EnumListPreference(
        modifier = Modifier.settingRow(R.string.revibe_performance_title),
        title = { Text(stringResource(R.string.revibe_performance_title)) },
        icon = { Icon(Icons.Rounded.Tune, null) },
        selectedValue = performance,
        onValueSelected = onPerformanceChange,
        valueText = {
            stringResource(
                when (it) {
                    PerformanceMode.BALANCED -> R.string.revibe_performance_balanced
                    PerformanceMode.SAVER -> R.string.revibe_performance_saver
                }
            )
        },
    )
}
