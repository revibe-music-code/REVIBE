/*
 * Copyright (C) 2026 REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.dd3boh.outertune.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dd3boh.outertune.constants.RevibeLogoStyle
import com.dd3boh.outertune.ui.theme.LocalRevibeMotion
import com.dd3boh.outertune.ui.theme.RevibeBrand
import com.dd3boh.outertune.ui.theme.RevibeTokens
import kotlin.math.sin
import kotlin.random.Random

/**
 * REVIBE's official marks, drawn rather than shipped as bitmaps so they stay sharp at every size
 * and follow the chosen accent.
 *
 * WORDMARK  the wave in a soft accent badge, the app's usual signature.
 * MINIMAL   the wave alone, for tight rows and the mini player.
 * MONOCHROME the wave in pure white, for artwork and dark seams.
 * HOLIDAY   a small tree for the Christmas edition; it is chosen automatically while the season
 *           is on and the normal mark is requested, so turning the season off restores the wave.
 */
@Composable
fun RevibeMark(
    modifier: Modifier = Modifier,
    style: RevibeLogoStyle = RevibeBrand.effectiveLogo(),
    size: Dp = 44.dp,
) {
    val accent = RevibeTokens.Accent
    val bright = RevibeTokens.AccentBright
    val deep = RevibeTokens.AccentDeep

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

        RevibeLogoStyle.HOLIDAY -> Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(bright.copy(alpha = 0.30f), deep.copy(alpha = 0.35f))
                    )
                )
                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
        ) {
            HolidayTreeArt(Modifier.fillMaxSize(), accent, bright)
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

/** A three-tier tree with a small star: readable at 24dp, still clearly a tree at 64dp. */
@Composable
private fun HolidayTreeArt(modifier: Modifier, accent: Color, bright: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val top = h * 0.18f
        val bottom = h * 0.78f
        val trunkWidth = w * 0.09f

        // Trunk
        drawRoundRect(
            color = bright.copy(alpha = 0.85f),
            topLeft = Offset(cx - trunkWidth / 2f, bottom),
            size = Size(trunkWidth, h * 0.10f),
            cornerRadius = CornerRadius(trunkWidth / 2f),
        )

        // Three overlapping tiers, widest at the bottom.
        val tiers = listOf(0.14f to 0.34f, 0.28f to 0.50f, 0.44f to 0.62f)
        for ((topFraction, halfWidthFraction) in tiers) {
            val tierTop = top + (bottom - top) * topFraction
            val tierBottom = bottom - (bottom - top) * (0.42f - topFraction) * 0.35f
            val half = w * halfWidthFraction * 0.5f
            val path = Path().apply {
                moveTo(cx, tierTop)
                lineTo(cx + half, tierBottom)
                lineTo(cx - half, tierBottom)
                close()
            }
            drawPath(path, accent)
        }

        // Star
        val starY = top - h * 0.03f
        val starR = w * 0.055f
        val star = Path().apply {
            for (i in 0 until 10) {
                val angle = Math.toRadians((i * 36 - 90).toDouble())
                val r = if (i % 2 == 0) starR else starR * 0.45f
                val x = cx + (r * kotlin.math.cos(angle)).toFloat()
                val y = starY + (r * sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(star, bright)
    }
}

/**
 * A quiet snow layer for the Christmas edition.
 *
 * It is deliberately cheap: a handful of flakes drawn on one Canvas, moving with a single shared
 * clock, and nothing at all when animations are off or reduced, when the device is in Performance
 * mode, or when the season is off. Thirty flakes move; nothing else in the app knows they exist.
 */
@Composable
fun RevibeSnowfall(
    modifier: Modifier = Modifier,
    flakes: Int = 26,
) {
    val motion = LocalRevibeMotion.current
    if (!motion.allowed || motion.reduced || RevibeBrand.performanceMode) return

    val transition = rememberInfiniteTransition(label = "revibe-snow")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "revibe-snow-progress",
    )

    // Fixed seed: the same flakes, so they do not jump when the header recomposes.
    val seeds = remember(flakes) {
        val random = Random(20261225)
        List(flakes) {
            Snowflake(
                x = random.nextFloat(),
                speed = 0.55f + random.nextFloat() * 0.9f,
                drift = 0.01f + random.nextFloat() * 0.035f,
                radius = 0.8f + random.nextFloat() * 1.7f,
                phase = random.nextFloat(),
            )
        }
    }

    Canvas(modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val extent = size.height * 1.2f
        for (flake in seeds) {
            val travel = (progress * flake.speed + flake.phase) % 1f
            val y = travel * extent - size.height * 0.1f
            val sway = sin((travel * 6.28f) + flake.phase * 6.28f) * size.width * flake.drift
            val x = flake.x * size.width + sway
            drawCircle(
                color = Color.White.copy(alpha = 0.10f + 0.22f * (1f - travel)),
                radius = flake.radius.dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}

private data class Snowflake(
    val x: Float,
    val speed: Float,
    val drift: Float,
    val radius: Float,
    val phase: Float,
)
