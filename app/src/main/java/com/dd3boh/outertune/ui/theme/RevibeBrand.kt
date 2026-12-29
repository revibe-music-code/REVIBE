/*
 * Copyright (C) 2026 REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.dd3boh.outertune.constants.ChristmasMode
import com.dd3boh.outertune.constants.RevibeAccent
import com.dd3boh.outertune.constants.RevibeLogoStyle
import java.time.LocalDate

/**
 * The four shades an accent needs: the working colour, a lighter one for text on dark surfaces,
 * a deeper one for containers and gradients, and the ink that sits on top of the working colour.
 */
@Immutable
data class RevibeRamp(
    val accent: Color,
    val bright: Color,
    val deep: Color,
    val ink: Color,
)

/**
 * The live brand state.
 *
 * The tokens in [RevibeTokens] read these values through snapshot state, so changing the accent
 * here repaints every screen that uses them without a restart and without touching the hundred-odd
 * call sites that already ask for `RevibeTokens.Accent`.
 *
 * The values are mirrors of stored preferences, written once by MainActivity's settings observers.
 * Nothing here is persisted on its own.
 */
object RevibeBrand {
    var accent: RevibeAccent by mutableStateOf(RevibeAccent.ORANGE)
        private set
    var ramp: RevibeRamp by mutableStateOf(RevibeAccent.ORANGE.ramp())
        private set
    var logo: RevibeLogoStyle by mutableStateOf(RevibeLogoStyle.WORDMARK)
        private set
    var appName: String by mutableStateOf("REVIBE")
        private set
    var christmasMode: ChristmasMode by mutableStateOf(ChristmasMode.AUTO)
        private set

    /** Set while the Performance settings ask for the lighter interface. */
    var performanceMode: Boolean by mutableStateOf(false)
        private set

    fun applyAccent(value: RevibeAccent) {
        if (value == accent) return
        accent = value
        ramp = value.ramp()
    }

    fun applyLogo(value: RevibeLogoStyle) {
        logo = value
    }

    fun applyAppName(value: String) {
        appName = value.ifBlank { "REVIBE" }.take(24)
    }

    fun applyChristmasMode(value: ChristmasMode) {
        christmasMode = value
    }

    fun applyPerformanceMode(value: Boolean) {
        performanceMode = value
    }

    /**
     * Whether the Christmas layer is on today. AUTO is a date window, not a timer: nothing has to
     * run in the background for the app to return to its normal identity on 7 January.
     */
    fun seasonActive(today: LocalDate = LocalDate.now()): Boolean = when {
        performanceMode -> false
        christmasMode == ChristmasMode.ON -> true
        christmasMode == ChristmasMode.OFF -> false
        // AUTO: the whole of December and the first days of January.
        else -> today.monthValue == 12 || (today.monthValue == 1 && today.dayOfMonth <= 6)
    }

    /** The mark the interface should draw, honouring the seasonal override. */
    fun effectiveLogo(): RevibeLogoStyle =
        if (seasonActive() && (logo == RevibeLogoStyle.WORDMARK || logo == RevibeLogoStyle.HOLIDAY)) {
            RevibeLogoStyle.HOLIDAY
        } else {
            logo
        }
}

/**
 * The official accents. Each ramp keeps the same relationships (a bright readable tint, a deep
 * container, a dark ink) so every screen, gradient and button keeps its contrast whatever is
 * chosen. Orange is REVIBE's own; the rest are alternates, not themes borrowed from elsewhere.
 */
fun RevibeAccent.ramp(): RevibeRamp = when (this) {
    RevibeAccent.ORANGE -> RevibeRamp(
        accent = Color(0xFFFF8A3D),
        bright = Color(0xFFFFB37A),
        deep = Color(0xFFC75B12),
        ink = Color(0xFF1F0D02),
    )
    RevibeAccent.BLUE -> RevibeRamp(
        accent = Color(0xFF5B9CFF),
        bright = Color(0xFF9CC2FF),
        deep = Color(0xFF2F6BD6),
        ink = Color(0xFF061428),
    )
    RevibeAccent.GREEN -> RevibeRamp(
        accent = Color(0xFF57D48A),
        bright = Color(0xFF96EDB8),
        deep = Color(0xFF218F52),
        ink = Color(0xFF04180C),
    )
    RevibeAccent.RED -> RevibeRamp(
        accent = Color(0xFFFF6B6B),
        bright = Color(0xFFFFA3A3),
        deep = Color(0xFFC33A3A),
        ink = Color(0xFF200707),
    )
    RevibeAccent.PINK -> RevibeRamp(
        accent = Color(0xFFFF7AB8),
        bright = Color(0xFFFFB3D5),
        deep = Color(0xFFC2417F),
        ink = Color(0xFF22071A),
    )
    RevibeAccent.CYAN -> RevibeRamp(
        accent = Color(0xFF4FD6D6),
        bright = Color(0xFF9AEEEE),
        deep = Color(0xFF178F8F),
        ink = Color(0xFF03191A),
    )
    RevibeAccent.YELLOW -> RevibeRamp(
        accent = Color(0xFFF5C542),
        bright = Color(0xFFFFE08A),
        deep = Color(0xFFB98E10),
        ink = Color(0xFF1D1502),
    )
    RevibeAccent.MONO -> RevibeRamp(
        accent = Color(0xFFD8D8DE),
        bright = Color(0xFFF4F4F7),
        deep = Color(0xFF8A8A93),
        ink = Color(0xFF101014),
    )
}
