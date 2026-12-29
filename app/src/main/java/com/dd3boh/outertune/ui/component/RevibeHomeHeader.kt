/*
 * Copyright (C) 2024 z-huang/InnerTune
 * Copyright (C) 2025 OuterTune Project
 * Copyright (C) 2026 REVIBE contributors
 *
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.dd3boh.outertune.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dd3boh.outertune.R
import com.dd3boh.outertune.ui.theme.RevibeBrand
import com.dd3boh.outertune.ui.theme.RevibeTokens
import com.dd3boh.outertune.ui.theme.RevibeTypography
import java.time.LocalTime

/**
 * REVIBE's home hero. The Home rows and their playback callbacks are untouched; this is only the
 * first card in the list.
 *
 * It signs the app with the name and mark chosen in Aparência, greets the listener by the hour, and
 * carries the Christmas layer when the season is on: snow inside the card's own bounds, a seasonal
 * badge, and the holiday mark. All of it is optional and disappears the moment the season is off or
 * the device is in Performance mode.
 */
@Composable
fun RevibeHomeHeader(modifier: Modifier = Modifier) {
    val shape = RevibeTokens.Shapes.Panel
    val seasonal = RevibeBrand.seasonActive()
    val brandName = RevibeBrand.appName
    val hour = LocalTime.now().hour
    val greeting = when {
        hour < 5 -> stringResource(R.string.revibe_greeting_night)
        hour < 12 -> stringResource(R.string.revibe_greeting_morning)
        hour < 18 -> stringResource(R.string.revibe_greeting_afternoon)
        else -> stringResource(R.string.revibe_greeting_evening)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        RevibeTokens.AccentDeep.copy(alpha = if (seasonal) 0.34f else 0.42f),
                        RevibeTokens.SurfaceRaised,
                        RevibeTokens.Surface,
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (seasonal) RevibeTokens.AccentBright.copy(alpha = 0.22f)
                else Color.White.copy(alpha = 0.09f),
                shape = shape,
            )
    ) {
        if (seasonal) {
            RevibeSnowfall(Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RevibeMark(size = 46.dp)
                Spacer(Modifier.size(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = brandName,
                        style = RevibeTypography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.4.sp,
                        color = RevibeTokens.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.revibe_tagline),
                        style = RevibeTypography.labelSmall,
                        letterSpacing = 1.4.sp,
                        color = RevibeTokens.AccentBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = greeting,
                    style = RevibeTypography.headlineMedium,
                    color = RevibeTokens.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.revibe_home_line),
                    style = RevibeTypography.bodyMedium,
                    color = RevibeTokens.TextSecondary,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderBadge(
                    text = if (seasonal) {
                        stringResource(R.string.revibe_season_badge)
                    } else {
                        stringResource(R.string.revibe_edition_badge)
                    },
                    highlighted = seasonal,
                )
                HeaderBadge(
                    text = stringResource(R.string.revibe_catalog_original),
                    highlighted = false,
                )
            }
            if (seasonal) {
                Text(
                    text = stringResource(R.string.revibe_christmas_summary),
                    style = RevibeTypography.labelSmall,
                    color = RevibeTokens.AccentBright,
                )
            }
        }
    }
}

@Composable
private fun HeaderBadge(text: String, highlighted: Boolean) {
    Box(
        modifier = Modifier
            .clip(RevibeTokens.Shapes.Chip)
            .background(RevibeTokens.Accent.copy(alpha = if (highlighted) 0.20f else 0.12f))
            .border(
                1.dp,
                RevibeTokens.Accent.copy(alpha = if (highlighted) 0.40f else 0.24f),
                RevibeTokens.Shapes.Chip,
            )
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = RevibeTypography.labelSmall,
            letterSpacing = 1.1.sp,
            color = RevibeTokens.AccentBright,
        )
    }
}
