/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.ui.theme

import com.dd3boh.outertune.constants.RevibeLogoStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The brand mark is the permanent identity: the effective logo is always the chosen one,
 * with no override of any other kind.
 */
class RevibeBrandTest {
    private fun withLogo(logo: RevibeLogoStyle, block: () -> Unit) {
        val oldLogo = RevibeBrand.logo
        try {
            RevibeBrand.applyLogo(logo)
            block()
        } finally {
            RevibeBrand.applyLogo(oldLogo)
        }
    }

    @Test
    fun `the chosen logo is the effective logo`() = withLogo(RevibeLogoStyle.WORDMARK) {
        assertEquals(RevibeLogoStyle.WORDMARK, RevibeBrand.effectiveLogo())
    }

    @Test
    fun `every permanent logo style survives unchanged`() {
        RevibeLogoStyle.entries.forEach { style ->
            withLogo(style) {
                assertEquals(style, RevibeBrand.effectiveLogo())
            }
        }
    }

    @Test
    fun `the only logo styles are the permanent ones`() {
        assertEquals(
            listOf(RevibeLogoStyle.WORDMARK, RevibeLogoStyle.MINIMAL, RevibeLogoStyle.MONOCHROME),
            RevibeLogoStyle.entries,
        )
    }
}
