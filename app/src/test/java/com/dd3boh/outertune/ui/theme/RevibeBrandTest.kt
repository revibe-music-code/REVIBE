/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.ui.theme

import com.dd3boh.outertune.constants.ChristmasMode
import com.dd3boh.outertune.constants.RevibeLogoStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The seasonal identity must be predictable, testable and subordinate to the performance setting. */
class RevibeBrandTest {
    private fun withState(
        christmas: ChristmasMode = ChristmasMode.AUTO,
        logo: RevibeLogoStyle = RevibeLogoStyle.WORDMARK,
        saver: Boolean = false,
        block: () -> Unit,
    ) {
        val oldChristmas = RevibeBrand.christmasMode
        val oldLogo = RevibeBrand.logo
        val oldSaver = RevibeBrand.performanceMode
        try {
            RevibeBrand.applyChristmasMode(christmas)
            RevibeBrand.applyLogo(logo)
            RevibeBrand.applyPerformanceMode(saver)
            block()
        } finally {
            RevibeBrand.applyChristmasMode(oldChristmas)
            RevibeBrand.applyLogo(oldLogo)
            RevibeBrand.applyPerformanceMode(oldSaver)
        }
    }

    @Test
    fun `automatic season covers december and the first six days of january`() = withState {
        assertTrue(RevibeBrand.seasonActive(LocalDate.of(2026, 12, 1)))
        assertTrue(RevibeBrand.seasonActive(LocalDate.of(2026, 12, 25)))
        assertTrue(RevibeBrand.seasonActive(LocalDate.of(2027, 1, 6)))
        assertFalse(RevibeBrand.seasonActive(LocalDate.of(2027, 1, 7)))
        assertFalse(RevibeBrand.seasonActive(LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun `explicit on and off override the date`() = withState(christmas = ChristmasMode.ON) {
        assertTrue(RevibeBrand.seasonActive(LocalDate.of(2026, 11, 19)))
    }.let {
        withState(christmas = ChristmasMode.OFF) {
            assertFalse(RevibeBrand.seasonActive(LocalDate.of(2026, 12, 25)))
        }
    }

    @Test
    fun `battery saver wins over an explicit christmas on`() =
        withState(christmas = ChristmasMode.ON, saver = true) {
            assertFalse(RevibeBrand.seasonActive(LocalDate.of(2026, 12, 25)))
        }

    @Test
    fun `holiday logo is chosen only when the season is active`() {
        withState(christmas = ChristmasMode.OFF) {
            assertEquals(RevibeLogoStyle.WORDMARK, RevibeBrand.effectiveLogo())
        }
        withState(christmas = ChristmasMode.ON) {
            assertEquals(RevibeLogoStyle.HOLIDAY, RevibeBrand.effectiveLogo())
        }
    }

    @Test
    fun `an explicitly chosen holiday logo survives the season being off`() =
        withState(christmas = ChristmasMode.OFF, logo = RevibeLogoStyle.HOLIDAY) {
            assertEquals(RevibeLogoStyle.HOLIDAY, RevibeBrand.effectiveLogo())
        }
}
