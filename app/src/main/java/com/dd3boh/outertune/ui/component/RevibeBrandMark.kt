/*
 * Copyright (C) 2026 REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dd3boh.outertune.constants.RevibeLogoStyle
import com.dd3boh.outertune.ui.theme.RevibeBrand
import com.dd3boh.outertune.ui.theme.RevibeTokens

/**
 * REVIBE's official marks, drawn rather than shipped as bitmaps so they stay sharp at every size
 * and follow the chosen accent.
 *
 * WORDMARK   the wave in a soft accent badge, the app's usual signature.
 * MINIMAL    the wave alone, for tight rows and the mini player.
 * MONOCHROME the wave in pure white, for artwork and dark seams.
 */
@Composable
fun RevibeMark(
    modifier: Modifier = Modifier,
    style: RevibeLogoStyle = RevibeBrand.effectiveLogo(),
    size: Dp = 44.dp,
) {
    val accent = RevibeTokens.Accent

    when (style) {
        RevibeLogoStyle.MINIMAL -> RevibeWaveArt(
            modifier = modifier.size(size),
            color = accent,
        )

        RevibeLogoStyle.MONOCHROME -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            ) {
                RevibeWaveArt(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.White,
                )
            }
        }

        RevibeLogoStyle.WORDMARK -> Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.30f), CircleShape),
        ) {
            RevibeWaveArt(Modifier.fillMaxSize(), accent)
        }
    }
}

@Composable
private fun RevibeWaveArt(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val barWidth = size.minDimension * 0.075f
        val gap = barWidth
        val barCount = 7
        val totalWidth = barCount * barWidth + (barCount - 1) * gap
        val startX = (size.width - totalWidth) / 2f
        val heights = floatArrayOf(0.38f, 0.66f, 0.92f, 0.56f, 1f, 0.72f, 0.46f)
        for (i in 0 until barCount) {
            val barHeight = size.height * heights[i] * 0.62f
            drawRoundRect(
                color = color,
                topLeft = Offset(startX + i * (barWidth + gap), (size.height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}
